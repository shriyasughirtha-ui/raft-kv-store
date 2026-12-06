
package com.shriya.raftkv.model;

public class LogEntry {

    private int term;
    private String key;
    private String value;
    private String operation;

    public LogEntry() {
    }

    public LogEntry(int term, String key, String value) {
        this.term = term;
        this.key = key;
        this.value = value;
        this.operation = "PUT";
    }

    public LogEntry(int term, String key, String value, String operation) {
        this.term = term;
        this.key = key;
        this.value = value;
        this.operation = operation;
    }

    public int getTerm() {
        return term;
    }

    public void setTerm(int term) {
        this.term = term;
    }

    public String getKey() {
        return key;
    }

    public void setKey(String key) {
        this.key = key;
    }

    public String getValue() {
        return value;
    }

    public void setValue(String value) {
        this.value = value;
    }

    public String getOperation() {
        return operation;
    }

    public void setOperation(String operation) {
        this.operation = operation;
    }
}
