package com.edunexus.model;

public record AppUser(
        int accountId,
        Role role,
        int profileId,
        String username,
        String fullName,
        boolean mustChangePassword) {
}
