package io.jenkins.plugins.loadbalancer;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import hudson.Extension;
import hudson.model.Node;
import hudson.model.Queue;
import hudson.model.queue.CauseOfBlockage;
import hudson.model.queue.QueueTaskDispatcher;
import io.jenkins.plugins.loadbalancer.config.ConfigurationLoader;
import io.jenkins.plugins.loadbalancer.config.LoadBalancerConfig;

@Extension
public class LoadBalancerPlugin extends QueueTaskDispatcher {
    private static final Logger logger = LoggerFactory.getLogger(LoadBalancerPlugin.class);
    private static final int MAX_RETRY_ATTEMPTS = 3;
    private static final Duration HTTP_TIMEOUT = Duration.ofSeconds(30);
    
    private final LoadBalancerConfig config;
    private final HttpClient httpClient;
    private final Map<String, Integer> serverJobCounts;
    private final ObjectMapper objectMapper;
    private boolean isInitialized = false;

    private void initializePlugin() {
        logger.info("Configured master servers: {}", config.getMasterServers().size());
        boolean allServersAvailable = true;
        
        for (LoadBalancerConfig.MasterServerConfig server : config.getMasterServers()) {
            logger.info("Testing connection to server: {} ({})", server.getName(), server.getUrl());
            if (!testConnection(server)) {
                allServersAvailable = false;
            }
        }
        
        isInitialized = allServersAvailable;
        logger.info("Load Balancer Plugin initialization completed. Status: {}", 
            isInitialized ? "SUCCESS" : "PARTIAL FAILURE");
    }

    private boolean testConnection(LoadBalancerConfig.MasterServerConfig master) {
        try {
            String apiUrl = master.getUrl() + "/api/json";
            
            String authValue = "Basic " + Base64.getEncoder()
                .encodeToString((master.getUsername() + ":" + master.getApiToken()).getBytes(StandardCharsets.UTF_8));

            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(apiUrl))
                .header("Authorization", authValue)
                .GET()
                .build();

            logger.info("Attempting to connect to: {}", apiUrl);
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            boolean success = response.statusCode() == 200;
            if (success) {
                logger.info("Successfully connected to {}", master.getName());
            } else {
                logger.error("Connection to {} failed with status: {}", 
                    master.getName(), response.statusCode());
            }
            return success;
        } catch (Exception e) {
            logger.error("Connection test to {} failed: {}", master.getName(), e.getMessage());
            return false;
        }
    }


    private HttpRequest createAuthorizedRequest(URI uri, LoadBalancerConfig.MasterServerConfig master, 
                                          String method) {
        String authValue = "Basic " + Base64.getEncoder()
            .encodeToString((master.getUsername() + ":" + master.getApiToken()).getBytes(StandardCharsets.UTF_8));

        HttpRequest.Builder builder = HttpRequest.newBuilder()
            .uri(uri)
            .header("Authorization", authValue);

        return switch (method.toUpperCase()) {
            case "POST" -> builder.POST(HttpRequest.BodyPublishers.noBody()).build();
            case "GET" -> builder.GET().build();
            default -> throw new IllegalArgumentException("Unsupported HTTP method: " + method);
        };
    }


    private boolean verifyBuildPermissions(LoadBalancerConfig.MasterServerConfig master) {
        try {
            String whoamiUrl = String.format("%s/whoAmI/api/json", master.getUrl());
            HttpRequest request = createAuthorizedRequest(URI.create(whoamiUrl), master, "GET");
            
            logger.debug("Checking permissions using URL: {}", whoamiUrl);
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            
            if (response.statusCode() == 200) {
                JsonNode whoamiData = objectMapper.readTree(response.body());
                logger.debug("Received whoAmI response: {}", whoamiData.toPrettyString());
                
                // Получаем и логируем все права пользователя
                if (whoamiData.has("authorities")) {
                    JsonNode authorities = whoamiData.get("authorities");
                    logger.info("User permissions on {}: {}", master.getName(), authorities.toPrettyString());
                } else {
                    logger.warn("No authorities found in whoAmI response for {}", master.getName());
                }
                
                // Получаем имя пользователя для более информативных сообщений
                String username = whoamiData.path("name").asText("unknown");
                
                // Проверяем необходимые права
                boolean hasOverallRead = whoamiData.get("authorities").toString().contains("hudson.model.Hudson.Read");
                boolean hasBuildPerm = whoamiData.get("authorities").toString().contains("hudson.model.Item.Build");
                boolean hasReadPerm = whoamiData.get("authorities").toString().contains("hudson.model.Item.Read");
                
                logger.info("Permission check for user '{}' on {}: Overall/Read={}, Job/Build={}, Job/Read={}", 
                    username, master.getName(), hasOverallRead, hasBuildPerm, hasReadPerm);

                if (!hasOverallRead) {
                    logger.error("User '{}' lacks Overall/Read permission on {}", username, master.getName());
                }
                if (!hasBuildPerm) {
                    logger.error("User '{}' lacks Job/Build permission on {}", username, master.getName());
                }
                if (!hasReadPerm) {
                    logger.error("User '{}' lacks Job/Read permission on {}", username, master.getName());
                }

                boolean hasAllPermissions = hasOverallRead && hasBuildPerm && hasReadPerm;
                if (hasAllPermissions) {
                    logger.info("User '{}' has all required permissions on {}", username, master.getName());
                } else {
                    logger.error("User '{}' is missing required permissions on {}", username, master.getName());
                }
                
                return hasAllPermissions;

            } else {
                logger.error("Failed to verify permissions on {} - status: {} - response: {}", 
                    master.getName(), response.statusCode(), response.body());
                return false;
            }
        } catch (Exception e) {
            logger.error("Failed to verify permissions on {}: {} - {}", 
                master.getName(), 
                e.getClass().getSimpleName(), 
                e.getMessage(), 
                e);
            return false;
        }
    }


    
    private String getAuthErrorDescription(int statusCode) {
        switch (statusCode) {
            case 401:
                return "Authentication failed - verify API token or credentials";
            case 403:
                return "Authorization failed - verify user permissions";
            case 404:
                return "API endpoint not found - verify Jenkins URL";
            default:
                return "Unknown error";
        }
    }

    public LoadBalancerPlugin() {
        this.config = ConfigurationLoader.loadConfiguration();
        this.httpClient = HttpClient.newBuilder()
            .connectTimeout(HTTP_TIMEOUT)
            .build();
        this.serverJobCounts = new ConcurrentHashMap<>();
        this.objectMapper = new ObjectMapper();
        
        logger.info("Load Balancer Plugin initialization started");
        initializePlugin();
    }

    @Override
    public CauseOfBlockage canTake(Node node, Queue.BuildableItem item) {
        if (!isInitialized || !config.isEnableAutoBalance()) {
            logger.debug("Load balancing is disabled or not initialized");
            return null;
        }

        // Правильное использование дженериков
        List<RedirectedAction> redirectedActions = item.getActions(RedirectedAction.class);
        if (!redirectedActions.isEmpty()) {
            logger.debug("Task {} is already redirected, skipping", item.task.getName());
            return null;
        }

        logger.info("Evaluating job {} for load balancing", item.task.getName());
        LoadBalancerConfig.MasterServerConfig targetServer = selectLeastLoadedMaster();

        if (targetServer != null) {
            try {
                logger.info("Attempting to redirect job {} to server {}", 
                    item.task.getName(), targetServer.getName());
                redirectTaskToMaster(item.task, targetServer);
                incrementServerJobCount(targetServer.getName());
                
                // Помечаем задачу как перенаправленную
                item.addAction(new RedirectedAction());
                
                return new CauseOfBlockage() {
                    @Override
                    public String getShortDescription() {
                        return "Task redirected to " + targetServer.getName();
                    }
                };
            } catch (Exception e) {
                logger.error("Failed to redirect task: {}", e.getMessage());
            }
        } else {
            logger.warn("No available target servers found for job {}", item.task.getName());
        }

        return null;
    }


    private LoadBalancerConfig.MasterServerConfig selectLeastLoadedMaster() {
        return config.getMasterServers().stream()
            .filter(this::isMasterAvailable)
            .min((s1, s2) -> {
                int load1 = serverJobCounts.getOrDefault(s1.getName(), 0);
                int load2 = serverJobCounts.getOrDefault(s2.getName(), 0);
                return Integer.compare(load1, load2);
            })
            .orElse(null);
    }

    private void incrementServerJobCount(String serverName) {
        serverJobCounts.compute(serverName, (key, value) -> value == null ? 1 : value + 1);
        logger.info("Updated job count for server {}: {}", 
            serverName, serverJobCounts.get(serverName));
    }

    private boolean isMasterAvailable(LoadBalancerConfig.MasterServerConfig master) {
        try {
            String checkUrl = master.getUrl() + "/api/json";
            
            String authValue = "Basic " + Base64.getEncoder()
                .encodeToString((master.getUsername() + ":" + master.getApiToken()).getBytes(StandardCharsets.UTF_8));

            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(checkUrl))
                .header("Authorization", authValue)
                .GET()
                .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            
            boolean isAvailable = response.statusCode() == 200 && 
                serverJobCounts.getOrDefault(master.getName(), 0) < master.getMaxJobs();
            
            logger.debug("Master server {} status - Available: {}, Jobs: {}, Max Jobs: {}", 
                master.getName(),
                isAvailable,
                serverJobCounts.getOrDefault(master.getName(), 0),
                master.getMaxJobs());
            
            return isAvailable;
        } catch (Exception e) {
            logger.error("Availability check failed for {}: {}", master.getName(), e.getMessage());
            return false;
        }
    }


    private void redirectTaskToMaster(Queue.Task task, LoadBalancerConfig.MasterServerConfig master) 
            throws IOException, InterruptedException {
        Objects.requireNonNull(task, "Task cannot be null");
        Objects.requireNonNull(master, "Master config cannot be null");
        
        String jobName = task.getName();
        validateJobName(jobName);

        // Construct the build request URL with proper encoding
        String buildUrl = String.format("%s/job/%s/build", 
            master.getUrl().replaceAll("/+$", ""),
            URLEncoder.encode(jobName, StandardCharsets.UTF_8));

        sendBuildRequestWithRetry(buildUrl, master, jobName);
    }

    private void validateJobName(String jobName) {
        if (jobName == null || jobName.trim().isEmpty()) {
            throw new IllegalArgumentException("Job name cannot be null or empty");
        }
        if (!jobName.matches("^[a-zA-Z0-9_.\\-]+$")) {
            throw new IllegalArgumentException("Invalid job name format");
        }
    }

    private void sendBuildRequestWithRetry(String buildUrl, LoadBalancerConfig.MasterServerConfig master,
                                     String jobName) 
        throws IOException, InterruptedException {
        IOException lastException = null;

        for (int attempt = 0; attempt < MAX_RETRY_ATTEMPTS; attempt++) {
            try {
                // Создаем и отправляем запрос
                String authValue = "Basic " + Base64.getEncoder()
                    .encodeToString((master.getUsername() + ":" + master.getApiToken()).getBytes(StandardCharsets.UTF_8));

                HttpRequest buildRequest = HttpRequest.newBuilder()
                    .uri(URI.create(buildUrl))
                    .header("Authorization", authValue)
                    .timeout(HTTP_TIMEOUT)
                    .POST(HttpRequest.BodyPublishers.noBody())
                    .build();

                logger.info("Sending build request to {} (attempt {})", buildUrl, attempt + 1);
                HttpResponse<String> response = httpClient.send(buildRequest, HttpResponse.BodyHandlers.ofString());

                // Обрабатываем ответ
                if (response.statusCode() == 201) {
                    logger.info("Successfully redirected job {} to master {}", jobName, master.getName());
                    return;
                } else {
                    String error = String.format("Failed to redirect job. Status: %d, Response: %s", 
                        response.statusCode(), response.body());
                    logger.error(error);
                    throw new IOException(error);
                }

            } catch (IOException e) {
                lastException = e;
                if (isRetryableError(e) && attempt < MAX_RETRY_ATTEMPTS - 1) {
                    logger.warn("Attempt {} failed, retrying... Error: {}", 
                        attempt + 1, e.getMessage());
                    Thread.sleep(calculateBackoff(attempt));
                } else {
                    throw e;
                }
            }
        }

        throw new IOException("Failed to redirect job after " + MAX_RETRY_ATTEMPTS + " attempts",
            lastException);
    }


    private void handleBuildResponse(HttpResponse<String> response, String jobName, String masterName) 
        throws IOException {
        switch (response.statusCode()) {
            case 201:
                logger.info("Successfully redirected job {} to master {}", jobName, masterName);
                break;
            case 401:
                logger.error("Authentication failed for job {} on {}. Response: {}", 
                    jobName, masterName, response.body());
                throw new IOException("Authentication failed - verify credentials");
            case 403:
                logger.error("Permission denied for job {} on {}. Response: {}", 
                    jobName, masterName, response.body());
                throw new IOException("Insufficient permissions - verify user has required permissions: " +
                    "Overall/Read, Job/Build, Job/Read");
            case 404:
                logger.error("Job not found: {} on {}. Response: {}", 
                    jobName, masterName, response.body());
                throw new IOException("Job not found: " + jobName);
            default:
                logger.error("Failed to redirect job {} to {} - Status: {} Response: {}", 
                    jobName, masterName, response.statusCode(), response.body());
                throw new IOException(String.format(
                    "Failed to redirect job. Status: %d, Response: %s", 
                    response.statusCode(), response.body()));
        }
    }

    private HttpResponse<String> sendRequestWithTimeout(HttpRequest request) 
            throws IOException, InterruptedException {
        try {
            return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (HttpTimeoutException e) {
            throw new IOException("Request timed out while connecting to Jenkins", e);
        }
    }

    private void logHeadersSecurely(HttpRequest request) {
        request.headers().map().forEach((key, value) -> {
            if (key.equalsIgnoreCase("Authorization")) {
                logger.debug("Header: {} Value: {}", key, "[REDACTED]");
            } else {
                logger.debug("Header: {} Value: {}", key, value);
            }
        });
    }

    private boolean isRetryableError(IOException e) {
        if (e instanceof HttpTimeoutException) return true;
        if (e.getMessage() != null) {
            String msg = e.getMessage().toLowerCase();
            return msg.contains("timeout") || 
                   msg.contains("connection refused") ||
                   msg.contains("403") || // Retry on forbidden (possibly expired crumb)
                   msg.contains("socket exception");
        }
        return false;
    }

    private long calculateBackoff(int attempt) {
        return Math.min(1000 * (long) Math.pow(2, attempt), 5000);
    }

}