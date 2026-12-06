
package com.shriya.raftkv.raft;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.shriya.raftkv.model.HeartbeatRequest;

@Component
public class HeartbeatScheduler {

    private final RaftNode raftNode;
    private final RestClient restClient;

    @Value("${raft.peers}")
    private String peers;

    public HeartbeatScheduler(RaftNode raftNode) {
        this.raftNode = raftNode;
        this.restClient = RestClient.create();
    }

    @Scheduled(fixedRate = 2000)
    public void sendHeartbeats() {

        if (!"LEADER".equals(raftNode.getStatus().get("role").toString())) {
            return;
        }

        HeartbeatRequest request = new HeartbeatRequest(
                raftNode.getNodeId(),
                (int) raftNode.getStatus().get("currentTerm")
        );

        String[] peerList = peers.split(",");

        for (String peer : peerList) {

            String[] details = peer.split("=", 2);

            if (details.length != 2) {
                continue;
            }

            String peerId = details[0].trim();
            String peerUrl = details[1].trim();

            if (peerId.equals(raftNode.getNodeId())) {
                continue;
            }

            try {

                restClient.post()
                        .uri(peerUrl + "/raft/heartbeat")
                        .body(request)
                        .retrieve()
                        .toBodilessEntity();

                System.out.println("Heartbeat sent to " + peerId);

            } catch (RestClientException exception) {
                System.out.println("Could not send heartbeat to " + peerId);
            }
        }
    }
}

