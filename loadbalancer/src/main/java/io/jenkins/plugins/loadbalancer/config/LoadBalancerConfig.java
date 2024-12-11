package io.jenkins.plugins.loadbalancer.config;

import java.util.ArrayList;
import java.util.List;

public class LoadBalancerConfig {
    private List<MasterServerConfig> masterServers = new ArrayList<>();
    private boolean enableAutoBalance = true;
    private int loadThreshold = 5;

    public List<MasterServerConfig> getMasterServers() {
        return masterServers;
    }

    public void setMasterServers(List<MasterServerConfig> masterServers) {
        this.masterServers = masterServers;
    }

    public boolean isEnableAutoBalance() {
        return enableAutoBalance;
    }

    public void setEnableAutoBalance(boolean enableAutoBalance) {
        this.enableAutoBalance = enableAutoBalance;
    }

    public int getLoadThreshold() {
        return loadThreshold;
    }

    public void setLoadThreshold(int loadThreshold) {
        this.loadThreshold = loadThreshold;
    }

    public static class MasterServerConfig {
        private String name;
        private String url;
        private String username;
        private String apiToken;
        private String credentials; // Оставлено для обратной совместимости
        private int maxJobs = 10;

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        
        public String getUrl() { return url; }
        public void setUrl(String url) { this.url = url; }
        
        public String getUsername() { return username; }
        public void setUsername(String username) { this.username = username; }
        
        public String getApiToken() { return apiToken; }
        public void setApiToken(String apiToken) { this.apiToken = apiToken; }
        
        public String getCredentials() {
            // Если настроен API токен, используем его
            if (username != null && apiToken != null) {
                return username + ":" + apiToken;
            }
            // Иначе используем старый формат для обратной совместимости
            return credentials;
        }
        
        public void setCredentials(String credentials) {
            this.credentials = credentials;
            // Пытаемся извлечь username и apiToken из старого формата
            if (credentials != null && credentials.contains(":")) {
                String[] parts = credentials.split(":", 2);
                this.username = parts[0];
                this.apiToken = parts[1];
            }
        }
        
        public int getMaxJobs() { return maxJobs; }
        public void setMaxJobs(int maxJobs) { this.maxJobs = maxJobs; }
    }
}
