package com.edunexus.model;

public record LinkedProfile(int id, String displayName) {
    @Override
    public String toString() {
        return displayName;
    }
}
