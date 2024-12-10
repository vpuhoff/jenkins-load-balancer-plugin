package io.jenkins.plugins.loadbalancer;

import hudson.Extension;
import hudson.init.InitMilestone;
import hudson.init.Initializer;
import io.jenkins.plugins.loadbalancer.config.ConfigurationLoader;
import io.jenkins.plugins.loadbalancer.config.LoadBalancerConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import hudson.model.Queue;
import hudson.model.queue.QueueTaskDispatcher;
import hudson.model.queue.CauseOfBlockage;
import hudson.model.Node;
import jenkins.model.Jenkins;

@Extension
public class LoadBalancerPlugin extends QueueTaskDispatcher {
    private static final Logger logger = LoggerFactory.getLogger(LoadBalancerPlugin.class);
    private LoadBalancerConfig config;

    @Initializer(after = InitMilestone.PLUGINS_STARTED)
    public void init() {
        logger.info("Initializing Load Balancer Plugin");
        config = ConfigurationLoader.loadConfiguration();
        logger.info("Load Balancer Plugin initialized successfully");
    }

    // Your existing methods here, but use config instead of hardcoded values
    @Override
    public CauseOfBlockage canTake(Node node, Queue.BuildableItem item) {
        if (!config.isEnableAutoBalance()) {
            return null;
        }

        // Rest of your existing implementation...
        return null;
    }

    private boolean shouldRedirectTask(Queue.Task task) {
        return Jenkins.get().getQueue().getBuildableItems().size() > config.getLoadThreshold();
    }
}
