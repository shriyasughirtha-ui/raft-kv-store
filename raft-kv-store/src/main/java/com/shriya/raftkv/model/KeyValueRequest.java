
package com.shriya.raftkv.model;

public class KeyValueRequest {

    private String value;

    public KeyValueRequest() {
    }

    public KeyValueRequest(String value) {
        this.value = value;
    }

    public String getValue() {
        return value;
    }

    public void setValue(String value) {
        this.value = value;
    }
}

