
package com.shriya.raftkv.raft;

import java.util.HashMap;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.shriya.raftkv.model.LogEntry;

@Component
public class KeyValueStateMachine {

    private final Map<String, String> store = new HashMap<>();

    public synchronized void apply(LogEntry entry) {

        if ("NO_OP".equals(entry.getOperation())) {
            return;
        }

        if ("DELETE".equals(entry.getOperation())) {
            store.remove(entry.getKey());
        } else {
            store.put(entry.getKey(), entry.getValue());
        }
    }

    public synchronized String get(String key) {
        return store.get(key);
    }

    public synchronized Map<String, String> getAll() {
        return new HashMap<>(store);
    }
}
