package io.jenkins.plugins.loadbalancer;

import hudson.model.Action;

public class RedirectedAction implements Action {
    private final long timestamp = System.currentTimeMillis();
    
    @Override
    public String getIconFileName() {
        return null; // Делает action невидимым в UI
    }

    @Override
    public String getDisplayName() {
        return null; // Делает action невидимым в UI
    }

    @Override
    public String getUrlName() {
        return null; // Делает action невидимым в UI
    }
    
    public long getTimestamp() {
        return timestamp;
    }
}