
package com.shriya.raftkv.raft;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shriya.raftkv.model.AppendEntriesRequest;
import com.shriya.raftkv.model.HeartbeatRequest;
import com.shriya.raftkv.model.LogEntry;
import com.shriya.raftkv.model.VoteRequest;
import com.shriya.raftkv.model.VoteResponse;

import jakarta.annotation.PostConstruct;

@Component
public class RaftNode {

    @Value("${raft.node-id:node1}")
    private String nodeId;
    private final Map<String, Integer> nextIndex = new HashMap<>();
private final Map<String, Integer> matchIndex = new HashMap<>();
    private final List<LogEntry> log = new ArrayList<>();
    private final KeyValueStateMachine stateMachine;
private int lastApplied = -1;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private Path logFile;
    private Path stateFile;

    private NodeRole role = NodeRole.FOLLOWER;
    private int currentTerm = 0;
    private String votedFor = null;
    private int commitIndex = -1;
    private String leaderId = null;

    private long lastHeartbeatTime = System.currentTimeMillis();

    private long electionTimeout = ThreadLocalRandom.current()
            .nextLong(5000, 8000);

    @PostConstruct
    public void loadLog() {

        try {
            Path directory = Path.of("data");

            Files.createDirectories(directory);

            logFile = directory.resolve(nodeId + "-log.json");
            stateFile = directory.resolve(nodeId + "-state.json");

            if (Files.exists(logFile)) {

                List<LogEntry> savedEntries = objectMapper.readValue(
                        logFile.toFile(),
                        new TypeReference<List<LogEntry>>() {}
                );

                if (savedEntries != null) {
                    log.addAll(savedEntries);
                }
            }

            if (Files.exists(stateFile)) {

                Map<String, Object> savedState = objectMapper.readValue(
                        stateFile.toFile(),
                        new TypeReference<Map<String, Object>>() {}
                );

                Object savedTerm = savedState.get("currentTerm");
                Object savedVote = savedState.get("votedFor");
                Object savedCommitIndex = savedState.get("commitIndex");

                if (savedTerm instanceof Number) {
                    currentTerm = ((Number) savedTerm).intValue();
                }

                if (savedVote instanceof String) {
                    votedFor = (String) savedVote;
                }
                if (savedCommitIndex instanceof Number) {
    commitIndex = ((Number) savedCommitIndex).intValue();
}
            }

            System.out.println("Loaded " + log.size()
            
                    + " log entries for " + nodeId);
System.out.println("Loaded term " + currentTerm
        + ", vote " + votedFor
        + ", and commit index " + commitIndex
        + " for " + nodeId);
applyCommittedEntries();
        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Could not load data for " + nodeId, exception);
        }
    }

    private void saveLog() {

        try {
            objectMapper.writerWithDefaultPrettyPrinter()
                    .writeValue(logFile.toFile(), log);

        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Could not save log for " + nodeId, exception);
        }
    }

    private void saveState() {

        try {
            Map<String, Object> state = new LinkedHashMap<>();
state.put("currentTerm", currentTerm);
state.put("votedFor", votedFor);
state.put("commitIndex", commitIndex);

            objectMapper.writerWithDefaultPrettyPrinter()
                    .writeValue(stateFile.toFile(), state);

        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Could not save state for " + nodeId, exception);
        }
    }

    public synchronized Map<String, Object> getStatus() {

        Map<String, Object> status = new LinkedHashMap<>();

        status.put("nodeId", nodeId);
        status.put("role", role);
        status.put("currentTerm", currentTerm);
        status.put("votedFor", votedFor);
        status.put("leaderId", leaderId);
        status.put("commitIndex", commitIndex);

        return status;
    }

  
public synchronized VoteResponse requestVote(VoteRequest request) {

    if (request.getTerm() < currentTerm) {
        return new VoteResponse(currentTerm, false);
    }

    if (request.getTerm() > currentTerm) {
        currentTerm = request.getTerm();
        votedFor = null;
        leaderId = null;
        role = NodeRole.FOLLOWER;
        saveState();
    }

    int lastLogIndex = log.size() - 1;
    int lastLogTerm = lastLogIndex >= 0
            ? log.get(lastLogIndex).getTerm()
            : 0;

    boolean candidateLogIsUpToDate =
            request.getLastLogTerm() > lastLogTerm
            || (request.getLastLogTerm() == lastLogTerm
            && request.getLastLogIndex() >= lastLogIndex);

    if (candidateLogIsUpToDate
            && (votedFor == null
            || votedFor.equals(request.getCandidateId()))) {

        votedFor = request.getCandidateId();
        role = NodeRole.FOLLOWER;
        leaderId = null;

        lastHeartbeatTime = System.currentTimeMillis();
        electionTimeout = ThreadLocalRandom.current().nextLong(5000, 8000);

        saveState();

        return new VoteResponse(currentTerm, true);
    }

    saveState();

    return new VoteResponse(currentTerm, false);
}

 
public synchronized void stepDownToTerm(int newTerm) {

    if (newTerm > currentTerm) {
        currentTerm = newTerm;
        votedFor = null;
        leaderId = null;
        role = NodeRole.FOLLOWER;
        saveState();
    }
}
   

    public synchronized int startElection() {

        currentTerm++;
        role = NodeRole.CANDIDATE;
        votedFor = nodeId;
        leaderId = null;

        lastHeartbeatTime = System.currentTimeMillis();
        electionTimeout = ThreadLocalRandom.current().nextLong(5000, 8000);

        saveState();

        return currentTerm;
    }


public synchronized boolean becomeLeader(int electionTerm) {

    if (role != NodeRole.CANDIDATE || currentTerm != electionTerm) {
        return false;
    }

    role = NodeRole.LEADER;
    leaderId = nodeId;

    nextIndex.clear();
    matchIndex.clear();

    LogEntry noOpEntry = new LogEntry(
            currentTerm,
            null,
            null,
            "NO_OP"
    );

    log.add(noOpEntry);
    saveLog();

    System.out.println("New leader appended NO_OP entry for term "
            + currentTerm);

    return true;
}


    public synchronized boolean receiveHeartbeat(HeartbeatRequest request) {

        if (request.getTerm() < currentTerm) {
            return false;
        }

        if (request.getTerm() > currentTerm) {
            currentTerm = request.getTerm();
            votedFor = null;

            saveState();
        }

        leaderId = request.getLeaderId();
        role = NodeRole.FOLLOWER;

        lastHeartbeatTime = System.currentTimeMillis();
        electionTimeout = ThreadLocalRandom.current().nextLong(5000, 8000);

        return true;
    }

    public synchronized String getNodeId() {
        return nodeId;
    }

    public synchronized long getTimeSinceLastHeartbeat() {
        return System.currentTimeMillis() - lastHeartbeatTime;
    }

    public synchronized long getElectionTimeout() {
        return electionTimeout;
    }

    public synchronized void addLogEntry(LogEntry entry) {

        log.add(entry);
        saveLog();
    }

    public synchronized List<LogEntry> getLog() {

        return new ArrayList<>(log);
    }

 
public synchronized boolean receiveAppendEntries(
        AppendEntriesRequest request) {

    if (request.getTerm() < currentTerm) {
        return false;
    }

    if (request.getTerm() > currentTerm) {
        currentTerm = request.getTerm();
        votedFor = null;
        saveState();
    }

    role = NodeRole.FOLLOWER;
    leaderId = request.getLeaderId();

    lastHeartbeatTime = System.currentTimeMillis();
    electionTimeout = ThreadLocalRandom.current().nextLong(5000, 8000);

    int prevLogIndex = request.getPrevLogIndex();
    int prevLogTerm = request.getPrevLogTerm();

    if (prevLogIndex >= 0) {

        if (prevLogIndex >= log.size()) {
            return false;
        }

        if (log.get(prevLogIndex).getTerm() != prevLogTerm) {
            return false;
        }
    }

    if (request.getEntries() != null) {

        int newEntriesStart = prevLogIndex + 1;

        for (int i = 0; i < request.getEntries().size(); i++) {

            int logIndex = newEntriesStart + i;

            if (logIndex < log.size()) {

                if (log.get(logIndex).getTerm()
                        != request.getEntries().get(i).getTerm()) {

                    log.subList(logIndex, log.size()).clear();
                    log.addAll(request.getEntries().subList(i,
                            request.getEntries().size()));
                    break;
                }

            } else {

                log.addAll(request.getEntries().subList(i,
                        request.getEntries().size()));
                break;
            }
        }
    }

 if (request.getLeaderCommit() > commitIndex) {
    commitIndex = Math.min(
            request.getLeaderCommit(),
            log.size() - 1
    );

    saveState();
}
applyCommittedEntries();
    saveLog();

    return true;
}
private synchronized void applyCommittedEntries() {

    while (lastApplied < commitIndex) {

        lastApplied++;

        if (lastApplied < log.size()) {
            LogEntry entry = log.get(lastApplied);
            stateMachine.apply(entry);

            System.out.println("Applied log entry: "
                    + entry.getKey() + " = " + entry.getValue()
                    + " on " + nodeId);
        }
    }
}
public synchronized String getValue(String key) {
    return stateMachine.get(key);
}

public synchronized Map<String, String> getAllValues() {
    return stateMachine.getAll();
}
public synchronized void initializeReplication(List<String> followerIds) {

    int next = log.size();

    for (String followerId : followerIds) {
        nextIndex.putIfAbsent(followerId, next);
        matchIndex.putIfAbsent(followerId, -1);
    }
}

public synchronized int getNextIndex(String followerId) {
    return nextIndex.getOrDefault(followerId, log.size());
}

public synchronized void decreaseNextIndex(String followerId) {
    int current = getNextIndex(followerId);

    if (current > 0) {
        nextIndex.put(followerId, current - 1);
    }
}

public synchronized void updateMatchIndex(String followerId, int index) {

    matchIndex.put(followerId, Math.max(
            matchIndex.getOrDefault(followerId, -1),
            index
    ));

    nextIndex.put(followerId, matchIndex.get(followerId) + 1);

    advanceCommitIndex();
}

private synchronized void advanceCommitIndex() {

    int majority = (matchIndex.size() + 1) / 2 + 1;

    for (int index = log.size() - 1; index > commitIndex; index--) {

        if (log.get(index).getTerm() != currentTerm) {
            continue;
        }

        int replicatedCount = 1;

        for (int matchedIndex : matchIndex.values()) {
            if (matchedIndex >= index) {
                replicatedCount++;
            }
        }

        if (replicatedCount >= majority) {
            updateCommitIndex(index);

            System.out.println("Leader advanced commit index to "
                    + commitIndex);

            break;
        }
    }
}

public synchronized int getCommitIndex() {
    return commitIndex;
}

public synchronized void updateCommitIndex(int newCommitIndex) {

    if (newCommitIndex > commitIndex && newCommitIndex < log.size()) {

        commitIndex = newCommitIndex;
        saveState();

        applyCommittedEntries();
    }
}
public RaftNode(KeyValueStateMachine stateMachine) {
    this.stateMachine = stateMachine;
}
}
