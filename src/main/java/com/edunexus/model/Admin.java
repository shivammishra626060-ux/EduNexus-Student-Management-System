package com.edunexus.model;

/** A person who can log in. Role is ADMIN or STAFF. */
public record Admin(int id, String username, String fullName, String role) {
    public boolean isAdmin() {
        return "ADMIN".equals(role);
    }
}
