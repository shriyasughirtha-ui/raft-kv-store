
package com.shriya.raftkv.controller;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.shriya.raftkv.model.AppendEntriesRequest;
import com.shriya.raftkv.model.HeartbeatRequest;
import com.shriya.raftkv.model.LogEntry;
import com.shriya.raftkv.model.VoteRequest;
import com.shriya.raftkv.model.VoteResponse;
import com.shriya.raftkv.raft.RaftNode;
@CrossOrigin(origins = {
        "http://localhost:5173",
        "https://raft-kv-store.onrender.com"
})
@RestController
@RequestMapping("/raft")
public class RaftStatusController {

    private final RaftNode raftNode;
    private final RestClient restClient;
    private int lastLogIndex;
private int lastLogTerm;
    
    @Value("${raft.peers}")
    private String peers;

    public RaftStatusController(RaftNode raftNode) {
        this.raftNode = raftNode;
        this.restClient = RestClient.create();
    }

    @GetMapping("/status")
    public Map<String, Object> getStatus() {
        return raftNode.getStatus();
    }

    @PostMapping("/request-vote")
    public VoteResponse requestVote(@RequestBody VoteRequest request) {
        return raftNode.requestVote(request);
    }

    @PostMapping("/heartbeat")
    public Map<String, Object> receiveHeartbeat(
            @RequestBody HeartbeatRequest request) {

        boolean accepted = raftNode.receiveHeartbeat(request);

        Map<String, Object> result = new LinkedHashMap<>();

        result.put("nodeId", raftNode.getNodeId());
        result.put("heartbeatAccepted", accepted);
        result.put("role", raftNode.getStatus().get("role"));
        result.put("currentTerm", raftNode.getStatus().get("currentTerm"));
        result.put("leaderId", raftNode.getStatus().get("leaderId"));

        return result;
    }

@PostMapping("/start-election")
public Map<String, Object> startElection() {

    int term = raftNode.startElection();
    int votes = 1;

    List<LogEntry> candidateLog = raftNode.getLog();

    int lastLogIndex = candidateLog.size() - 1;
    int lastLogTerm = lastLogIndex >= 0
            ? candidateLog.get(lastLogIndex).getTerm()
            : 0;

    VoteRequest request = new VoteRequest();
    request.setCandidateId(raftNode.getNodeId());
    request.setTerm(term);
    request.setLastLogIndex(lastLogIndex);
    request.setLastLogTerm(lastLogTerm);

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

            VoteResponse response = restClient.post()
                    .uri(peerUrl + "/raft/request-vote")
                    .body(request)
                    .retrieve()
                    .body(VoteResponse.class);

            if (response != null) {

                if (response.getTerm() > term) {
                    raftNode.stepDownToTerm(response.getTerm());
                    break;
                }

                if (response.isVoteGranted()) {
                    votes++;
                }
            }

        } catch (RestClientException exception) {
            System.out.println("Could not contact " + peerId);
        }
    }

    int majority = 3 / 2 + 1;

    boolean elected = votes >= majority
            && raftNode.becomeLeader(term);

    Map<String, Object> result = new LinkedHashMap<>();

    result.put("nodeId", raftNode.getNodeId());
    result.put("term", term);
    result.put("votesReceived", votes);
    result.put("majorityRequired", majority);
    result.put("elected", elected);
    result.put("role", raftNode.getStatus().get("role"));

    return result;
}

    @PostMapping("/append-entries")
    public Map<String, Object> appendEntries(
            @RequestBody AppendEntriesRequest request) {

        boolean success = raftNode.receiveAppendEntries(request);

        Map<String, Object> response = new HashMap<>();
        response.put("success", success);
        response.put("nodeId", raftNode.getNodeId());
        response.put("term", raftNode.getStatus().get("currentTerm"));

        return response;
    }

@PostMapping("/replicate")
public Map<String, Object> replicate(
        @RequestBody LogEntry entry) {

    Map<String, Object> result = new LinkedHashMap<>();
    Map<String, Object> status = raftNode.getStatus();

    if (!"LEADER".equals(String.valueOf(status.get("role")))) {
        result.put("success", false);
        result.put("message", "Only the leader can replicate entries");
        return result;
    }

    int term = (Integer) status.get("currentTerm");

  LogEntry newEntry = new LogEntry(
        term,
        entry.getKey(),
        entry.getValue(),
        entry.getOperation()
);
    raftNode.addLogEntry(newEntry);

    List<LogEntry> currentLog = raftNode.getLog();

    int newEntryIndex = currentLog.size() - 1;
    int prevLogIndex = newEntryIndex - 1;
    int prevLogTerm = 0;

    if (prevLogIndex >= 0) {
        prevLogTerm = currentLog.get(prevLogIndex).getTerm();
    }

    AppendEntriesRequest request = new AppendEntriesRequest(
            raftNode.getNodeId(),
            term,
            prevLogIndex,
            prevLogTerm,
            List.of(newEntry)
    );

    request.setLeaderCommit(raftNode.getCommitIndex());

    int followersAcknowledged = 0;
    List<String> acknowledgedPeerUrls = new java.util.ArrayList<>();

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
            Map response = restClient.post()
                    .uri(peerUrl + "/raft/append-entries")
                    .body(request)
                    .retrieve()
                    .body(Map.class);

            if (response != null
                    && Boolean.TRUE.equals(response.get("success"))) {

                followersAcknowledged++;
                acknowledgedPeerUrls.add(peerUrl);
            }

        } catch (RestClientException exception) {
            System.out.println("Could not replicate to " + peerId);
        }
    }

    int totalAcknowledgements = followersAcknowledged + 1;
    int majority = 2;

    boolean committed = totalAcknowledgements >= majority;

    if (committed) {

        raftNode.updateCommitIndex(newEntryIndex);

        AppendEntriesRequest commitRequest = new AppendEntriesRequest(
                raftNode.getNodeId(),
                term,
                newEntryIndex,
                newEntry.getTerm(),
                List.of()
        );

        commitRequest.setLeaderCommit(raftNode.getCommitIndex());

        for (String peerUrl : acknowledgedPeerUrls) {
            try {
                restClient.post()
                        .uri(peerUrl + "/raft/append-entries")
                        .body(commitRequest)
                        .retrieve()
                        .body(Map.class);

            } catch (RestClientException exception) {
                System.out.println("Could not send commit index to " + peerUrl);
            }
        }
    }

    result.put("success", committed);
    result.put("committed", committed);
    result.put("leaderId", raftNode.getNodeId());
    result.put("term", term);
    result.put("followersAcknowledged", followersAcknowledged);
    result.put("totalAcknowledgements", totalAcknowledgements);
    result.put("majorityRequired", majority);
    result.put("commitIndex", raftNode.getCommitIndex());
    result.put("entries", raftNode.getLog().size());

    return result;
}


@GetMapping("/log")
public List<LogEntry> getLog() {
    return raftNode.getLog();
}
}
