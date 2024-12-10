package io.jenkins.plugins.loadbalancer;

import hudson.model.Queue;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class RemoteExecutionTracker {
    private static RemoteExecutionTracker instance;
    private final Map<String, RemoteExecution> executions = new ConcurrentHashMap<>();

    private RemoteExecutionTracker() {}

    public static synchronized RemoteExecutionTracker getInstance() {
        if (instance == null) {
            instance = new RemoteExecutionTracker();
        }
        return instance;
    }

    public void trackExecution(Queue.Task task, JenkinsMaster master) {
        String executionId = task.getName() + "_" + System.currentTimeMillis();
        executions.put(executionId, new RemoteExecution(task, master));
    }

    public RemoteExecution getExecution(String executionId) {
        return executions.get(executionId);
    }

    public void removeExecution(String executionId) {
        executions.remove(executionId);
    }
}
