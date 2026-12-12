package com.edunexus.model;

import java.time.LocalDate;

/** One fee record of a student. paymentDate and receiptNo are null until a payment is made. */
public record Fee(int id, int studentId, String studentName, String title, double amount,
                  double paidAmount, LocalDate dueDate, LocalDate paymentDate, String receiptNo) {

    public double pending() {
        return Math.max(0, amount - paidAmount);
    }

    /** PAID, PARTIAL or PENDING. */
    public String status() {
        if (paidAmount >= amount) {
            return "PAID";
        }
        return paidAmount > 0 ? "PARTIAL" : "PENDING";
    }
}
