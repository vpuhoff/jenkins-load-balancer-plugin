package io.jenkins.plugins.loadbalancer;

import hudson.Extension;
import jenkins.model.GlobalConfiguration;
import org.kohsuke.stapler.DataBoundSetter;
import java.util.ArrayList;
import java.util.List;

@Extension
public class LoadBalancerConfiguration extends GlobalConfiguration {
    private List<JenkinsMaster> configuredMasters;
    
    public LoadBalancerConfiguration() {
        load();
        if (configuredMasters == null) {
            configuredMasters = new ArrayList<>();
        }
    }

    public List<JenkinsMaster> getConfiguredMasters() {
        return configuredMasters;
    }

    @DataBoundSetter
    public void setConfiguredMasters(List<JenkinsMaster> masters) {
        this.configuredMasters = masters;
        save();
    }
}