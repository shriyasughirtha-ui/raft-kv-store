
package com.shriya.raftkv.service;

import org.springframework.stereotype.Service;

import com.shriya.raftkv.raft.RaftNode;

@Service
public class KeyValueService {

    private final RaftNode raftNode;

    public KeyValueService(RaftNode raftNode) {
        this.raftNode = raftNode;
    }

    public String get(String key) {
        return raftNode.getValue(key);
    }
}
