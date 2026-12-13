package com.edunexus.model;

public record AccountSummary(
        int id,
        Role role,
        String username,
        String fullName,
        boolean active,
        boolean mustChangePassword) {
}
