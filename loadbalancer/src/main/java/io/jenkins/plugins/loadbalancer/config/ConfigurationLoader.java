package io.jenkins.plugins.loadbalancer.config;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.ArrayList;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.Constructor;

import jenkins.model.Jenkins;

public class ConfigurationLoader {
    private static final Logger logger = LoggerFactory.getLogger(ConfigurationLoader.class);
    private static LoadBalancerConfig config;

    public static LoadBalancerConfig loadConfiguration() {
        if (config != null) {
            return config;
        }

        String jenkinsHome = Jenkins.get().getRootDir().getAbsolutePath();
        File configFile = new File(jenkinsHome, "loadbalancer.yml");
        
        logger.info("Loading configuration from: {}", configFile.getAbsolutePath());
        
        try (FileInputStream input = new FileInputStream(configFile)) {
            LoaderOptions options = new LoaderOptions();
            Constructor constructor = new Constructor(LoadBalancerConfig.class, options);
            Yaml yaml = new Yaml(constructor);
            config = yaml.load(input);
            validateConfiguration(config);
            logConfiguration(config);
            return config;
        } catch (IOException e) {
            logger.error("Failed to load configuration: {}", e.getMessage());
            return createDefaultConfig();
        }
    }

    private static void validateConfiguration(LoadBalancerConfig config) {
        if (config == null) {
            config = createDefaultConfig();
            return;
        }

        if (config.getMasterServers() == null) {
            config.setMasterServers(new ArrayList<>());
        }

        config.getMasterServers().forEach(server -> {
            validateServerConfig(server);
        });
    }

    private static void validateServerConfig(LoadBalancerConfig.MasterServerConfig server) {
        if (server.getMaxJobs() < 1) {
            logger.warn("Invalid maxJobs value for server {}, setting to default (10)", 
                server.getName());
            server.setMaxJobs(10);
        }

        // Проверка настроек аутентификации
        boolean hasApiToken = server.getUsername() != null && server.getApiToken() != null;
        boolean hasLegacyCredentials = server.getCredentials() != null;

        if (!hasApiToken && !hasLegacyCredentials) {
            logger.error("Server {} has no authentication configured", server.getName());
            throw new IllegalStateException(
                "Server " + server.getName() + " requires either API token or credentials configuration");
        }

        if (hasLegacyCredentials && !hasApiToken) {
            logger.warn("Server {} is using legacy credentials format. Consider switching to API token.", 
                server.getName());
        }
    }

    private static LoadBalancerConfig createDefaultConfig() {
        logger.info("Creating default configuration");
        LoadBalancerConfig defaultConfig = new LoadBalancerConfig();
        defaultConfig.setEnableAutoBalance(true);
        defaultConfig.setLoadThreshold(5);
        defaultConfig.setMasterServers(new ArrayList<>());
        return defaultConfig;
    }

    private static void logConfiguration(LoadBalancerConfig config) {
        logger.info("Configuration loaded successfully:");
        logger.info("Auto Balance Enabled: {}", config.isEnableAutoBalance());
        logger.info("Load Threshold: {}", config.getLoadThreshold());
        logger.info("Configured Master Servers: {}", config.getMasterServers().size());
        
        config.getMasterServers().forEach(server -> 
            logger.info("Master Server configured: name={}, url={}, maxJobs={}, authType={}", 
                server.getName(), 
                server.getUrl(), 
                server.getMaxJobs(),
                getAuthType(server))
        );
    }

    private static String getAuthType(LoadBalancerConfig.MasterServerConfig server) {
        if (server.getUsername() != null && server.getApiToken() != null) {
            return "API Token";
        } else if (server.getCredentials() != null) {
            return "Legacy Credentials";
        }
        return "None";
    }
}
