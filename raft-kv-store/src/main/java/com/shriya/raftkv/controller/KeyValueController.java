
package com.shriya.raftkv.controller;

import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.shriya.raftkv.model.KeyValueRequest;
import com.shriya.raftkv.model.LogEntry;
import com.shriya.raftkv.raft.RaftNode;

@RestController
@CrossOrigin(origins = {
        "http://localhost:5173",
        "https://raft-kv-store.onrender.com"
})
@RequestMapping("/api/kv")
public class KeyValueController {

    private final RaftNode raftNode;
    private final RaftStatusController raftStatusController;

    public KeyValueController(
            RaftNode raftNode,
            RaftStatusController raftStatusController) {

        this.raftNode = raftNode;
        this.raftStatusController = raftStatusController;
    }

    @PutMapping("/{key}")
    public ResponseEntity<Map<String, Object>> put(
            @PathVariable String key,
            @RequestBody KeyValueRequest request) {

        LogEntry entry = new LogEntry(
                0,
                key,
                request.getValue()
        );

        Map<String, Object> result =
                raftStatusController.replicate(entry);

        if (!Boolean.TRUE.equals(result.get("committed"))) {
            return ResponseEntity.status(409).body(result);
        }

        return ResponseEntity.ok(result);
    }

    @GetMapping("/{key}")
    public ResponseEntity<Map<String, String>> get(
            @PathVariable String key) {

        String value = raftNode.getValue(key);

        if (value == null) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok(
                Map.of("key", key, "value", value)
        );
    }

    @GetMapping
    public Map<String, String> getAll() {
        return raftNode.getAllValues();
    }

    @DeleteMapping("/{key}")
    public ResponseEntity<Map<String, Object>> delete(
            @PathVariable String key) {

        LogEntry entry = new LogEntry(
                0,
                key,
                null,
                "DELETE"
        );

        Map<String, Object> result =
                raftStatusController.replicate(entry);

        if (!Boolean.TRUE.equals(result.get("committed"))) {
            return ResponseEntity.status(409).body(result);
        }

        return ResponseEntity.ok(result);
    }
}
