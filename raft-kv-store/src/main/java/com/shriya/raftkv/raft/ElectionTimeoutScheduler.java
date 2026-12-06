
package com.shriya.raftkv.raft;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.shriya.raftkv.controller.RaftStatusController;

@Component
public class ElectionTimeoutScheduler {

    private final RaftNode raftNode;
    private final RaftStatusController raftController;

    public ElectionTimeoutScheduler(
            RaftNode raftNode,
            RaftStatusController raftController) {

        this.raftNode = raftNode;
        this.raftController = raftController;
    }

    @Scheduled(fixedRate = 500)
    public void checkElectionTimeout() {

        String role = String.valueOf(
                raftNode.getStatus().get("role"));

        if (!"FOLLOWER".equals(role)
                && !"CANDIDATE".equals(role)) {
            return;
        }

        if (raftNode.getTimeSinceLastHeartbeat()
                >= raftNode.getElectionTimeout()) {

            System.out.println(
                    "Election timeout! Starting election on "
                            + raftNode.getNodeId());

            raftController.startElection();
        }
    }
}
