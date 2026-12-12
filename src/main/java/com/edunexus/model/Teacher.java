package com.edunexus.model;

public record Teacher(int id, String fullName, String email, String phone, String department, String qualification) {
    @Override
    public String toString() {
        return fullName;
    }
}
