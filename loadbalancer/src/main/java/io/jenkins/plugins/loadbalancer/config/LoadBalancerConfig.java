package io.jenkins.plugins.loadbalancer.config;

import java.util.List;
import java.util.ArrayList;

public class LoadBalancerConfig {
    private List<MasterServerConfig> masterServers = new ArrayList<>();
    private int loadThreshold = 5;
    private boolean enableAutoBalance = true;

    public List<MasterServerConfig> getMasterServers() {
        return masterServers;
    }

    public void setMasterServers(List<MasterServerConfig> masterServers) {
        this.masterServers = masterServers;
    }

    public int getLoadThreshold() {
        return loadThreshold;
    }

    public void setLoadThreshold(int loadThreshold) {
        this.loadThreshold = loadThreshold;
    }

    public boolean isEnableAutoBalance() {
        return enableAutoBalance;
    }

    public void setEnableAutoBalance(boolean enableAutoBalance) {
        this.enableAutoBalance = enableAutoBalance;
    }

    public static class MasterServerConfig {
        private String name;
        private String url;
        private String credentials;
        private int maxJobs = 10;

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getUrl() { return url; }
        public void setUrl(String url) { this.url = url; }
        public String getCredentials() { return credentials; }
        public void setCredentials(String credentials) { this.credentials = credentials; }
        public int getMaxJobs() { return maxJobs; }
        public void setMaxJobs(int maxJobs) { this.maxJobs = maxJobs; }
    }
}
