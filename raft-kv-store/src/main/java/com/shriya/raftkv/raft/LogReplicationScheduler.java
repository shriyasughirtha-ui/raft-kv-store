
package com.shriya.raftkv.raft;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.shriya.raftkv.model.AppendEntriesRequest;
import com.shriya.raftkv.model.LogEntry;

@Component
public class LogReplicationScheduler {

    private final RaftNode raftNode;
    private final RestClient restClient;

    @Value("${raft.peers}")
    private String peers;

    public LogReplicationScheduler(RaftNode raftNode) {
        this.raftNode = raftNode;
        this.restClient = RestClient.create();
    }

    @Scheduled(fixedRate = 3000)
    public void synchronizeLogs() {

        if (!"LEADER".equals(
                String.valueOf(raftNode.getStatus().get("role")))) {
            return;
        }

        String[] peerList = peers.split(",");

        List<String> followerIds = new ArrayList<>();

        for (String peer : peerList) {

            String[] details = peer.split("=", 2);

            if (details.length == 2) {

                String peerId = details[0].trim();

                if (!peerId.equals(raftNode.getNodeId())) {
                    followerIds.add(peerId);
                }
            }
        }

        raftNode.initializeReplication(followerIds);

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

            replicateToFollower(peerId, peerUrl);
        }
    }

    private void replicateToFollower(String followerId, String peerUrl) {

        for (int attempt = 0; attempt < 100; attempt++) {

            if (!"LEADER".equals(
                    String.valueOf(raftNode.getStatus().get("role")))) {
                return;
            }

            List<LogEntry> currentLog = raftNode.getLog();

            int next = raftNode.getNextIndex(followerId);

            if (next > currentLog.size()) {
                next = currentLog.size();
            }

            int prevLogIndex = next - 1;
            int prevLogTerm = 0;

            if (prevLogIndex >= 0) {
                prevLogTerm = currentLog.get(prevLogIndex).getTerm();
            }

            List<LogEntry> entries = new ArrayList<>();

            if (next < currentLog.size()) {
                entries.addAll(currentLog.subList(next, currentLog.size()));
            }

            int term = (Integer) raftNode.getStatus().get("currentTerm");

            AppendEntriesRequest request = new AppendEntriesRequest(
                    raftNode.getNodeId(),
                    term,
                    prevLogIndex,
                    prevLogTerm,
                    entries
            );
            request.setLeaderCommit(raftNode.getCommitIndex());

            try {

                Map response = restClient.post()
                        .uri(peerUrl + "/raft/append-entries")
                        .body(request)
                        .retrieve()
                        .body(Map.class);

                if (response == null) {
                    return;
                }

                Object responseTerm = response.get("term");

                if (responseTerm instanceof Number
        && ((Number) responseTerm).intValue() > term) {

    int higherTerm = ((Number) responseTerm).intValue();

    raftNode.stepDownToTerm(higherTerm);

    System.out.println(
            "Stepping down because follower has higher term: "
                    + higherTerm);

    return;
}

                if (Boolean.TRUE.equals(response.get("success"))) {

                    raftNode.updateMatchIndex(
                            followerId,
                            currentLog.size() - 1
                    );

                    System.out.println(
                            "Log synchronized with " + followerId);

                    return;
                }

                raftNode.decreaseNextIndex(followerId);

                System.out.println(
                        "Retrying log replication with " + followerId);

            } catch (RestClientException exception) {

                System.out.println(
                        "Could not synchronize logs with " + followerId);

                return;
            }
        }

        System.out.println(
                "Replication retry limit reached for " + followerId);
    }
}
