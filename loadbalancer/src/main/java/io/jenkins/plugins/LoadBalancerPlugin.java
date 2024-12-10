package io.jenkins.plugins.loadbalancer;

import hudson.Extension;
import hudson.model.Queue;
import hudson.model.Queue.Task;
import hudson.model.queue.QueueTaskDispatcher;
import hudson.model.queue.CauseOfBlockage;
import jenkins.model.Jenkins;
import hudson.model.Node;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Extension
public class LoadBalancerPlugin extends QueueTaskDispatcher {
    private final Map<String, JenkinsMaster> masterServers = new ConcurrentHashMap<>();
    private final HttpClient httpClient = HttpClient.newHttpClient();

    @Override
    public CauseOfBlockage canTake(Node node, Queue.BuildableItem item) {
        if (shouldRedirectTask(item.task)) {
            JenkinsMaster targetMaster = selectTargetMaster();
            if (targetMaster != null) {
                redirectTaskToMaster(item.task, targetMaster);
                return new CauseOfBlockage() {
                    @Override
                    public String getShortDescription() {
                        return "Task redirected to " + targetMaster.getUrl();
                    }
                };
            }
        }
        return null;
    }

    private boolean shouldRedirectTask(Queue.Task task) {
        return Jenkins.get().getQueue().getBuildableItems().size() > getLoadThreshold();
    }

    private JenkinsMaster selectTargetMaster() {
        return masterServers.values().stream()
            .filter(JenkinsMaster::isAvailable)
            .min((m1, m2) -> Integer.compare(m1.getCurrentLoad(), m2.getCurrentLoad()))
            .orElse(null);
    }

    private void redirectTaskToMaster(Queue.Task task, JenkinsMaster targetMaster) {
        try {
            String jobName = task.getName();
            String buildUrl = String.format("%s/job/%s/build", targetMaster.getUrl(), jobName);
            
            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(buildUrl))
                .header("Authorization", "Basic " + targetMaster.getEncodedCredentials())
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            
            if (response.statusCode() != 201) {
                throw new IOException("Failed to redirect job: " + response.statusCode());
            }
            
            RemoteExecutionTracker.getInstance().trackExecution(task, targetMaster);
            
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private int getLoadThreshold() {
        return 5;
    }
}