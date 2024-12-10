package io.jenkins.plugins.loadbalancer;

import hudson.model.Queue;
import hudson.model.Result;

public class RemoteExecution {
    private final Queue.Task task;
    private final JenkinsMaster master;
    private Result result;

    public RemoteExecution(Queue.Task task, JenkinsMaster master) {
        this.task = task;
        this.master = master;
    }

    public void updateResult(Result result) {
        this.result = result;
    }

    public Result getResult() {
        return result;
    }

    public Queue.Task getTask() {
        return task;
    }

    public JenkinsMaster getMaster() {
        return master;
    }
}

