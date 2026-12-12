package com.edunexus.config;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public final class FeePaymentService {
    private FeePaymentService() { }

    public static void save(Integer paymentId, int feeId, BigDecimal amount, Date paymentDate, String receiptNumber)
            throws SQLException {
        if (paymentDate == null) throw new IllegalArgumentException("Payment date is required.");
        if (receiptNumber == null || receiptNumber.isBlank()) {
            throw new IllegalArgumentException("Receipt number is required.");
        }
        try (var connection = DBConnection.getConnection()) {
            connection.setAutoCommit(false);
            try {
                Integer previousFeeId = paymentId == null ? null : findFeeId(connection, paymentId);
                validateAmount(connection, paymentId, feeId, amount);
                String sql = paymentId == null
                        ? "INSERT INTO fee_payments(fee_id, amount, payment_date, receipt_no) VALUES(?, ?, ?, ?)"
                        : "UPDATE fee_payments SET fee_id = ?, amount = ?, payment_date = ?, receipt_no = ? WHERE id = ?";
                try (PreparedStatement statement = connection.prepareStatement(sql)) {
                    statement.setInt(1, feeId);
                    statement.setBigDecimal(2, amount);
                    statement.setString(3, paymentDate.toLocalDate().toString());
                    statement.setString(4, receiptNumber);
                    if (paymentId != null) statement.setInt(5, paymentId);
                    statement.executeUpdate();
                }
                refreshFeeTotals(connection, feeId);
                if (previousFeeId != null && previousFeeId != feeId) {
                    refreshFeeTotals(connection, previousFeeId);
                }
                connection.commit();
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(true);
            }
        }
    }

    public static void delete(int paymentId) throws SQLException {
        try (var connection = DBConnection.getConnection()) {
            connection.setAutoCommit(false);
            try {
                int feeId = findFeeId(connection, paymentId);
                try (PreparedStatement statement = connection.prepareStatement(
                        "DELETE FROM fee_payments WHERE id = ?")) {
                    statement.setInt(1, paymentId);
                    statement.executeUpdate();
                }
                refreshFeeTotals(connection, feeId);
                connection.commit();
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(true);
            }
        }
    }

    private static void validateAmount(java.sql.Connection connection, Integer paymentId, int feeId, BigDecimal amount)
            throws SQLException {
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("Payment amount must be greater than zero.");
        }
        String sql = "SELECT f.amount - COALESCE(SUM(p.amount), 0) FROM fees f "
                + "LEFT JOIN fee_payments p ON p.fee_id = f.id AND (? IS NULL OR p.id <> ?) "
                + "WHERE f.id = ? GROUP BY f.id";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            if (paymentId == null) {
                statement.setNull(1, java.sql.Types.INTEGER);
                statement.setNull(2, java.sql.Types.INTEGER);
            } else {
                statement.setInt(1, paymentId);
                statement.setInt(2, paymentId);
            }
            statement.setInt(3, feeId);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) throw new IllegalArgumentException("Select a valid fee.");
                if (amount.compareTo(result.getBigDecimal(1)) > 0) {
                    throw new IllegalArgumentException("Payment exceeds the remaining fee balance.");
                }
            }
        }
    }

    private static int findFeeId(java.sql.Connection connection, int paymentId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT fee_id FROM fee_payments WHERE id = ?")) {
            statement.setInt(1, paymentId);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) throw new IllegalArgumentException("That payment no longer exists.");
                return result.getInt(1);
            }
        }
    }

    private static void refreshFeeTotals(java.sql.Connection connection, int feeId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE fees SET paid_amount = COALESCE((SELECT SUM(amount) FROM fee_payments WHERE fee_id = ?), 0), "
                        + "payment_date = (SELECT MAX(payment_date) FROM fee_payments WHERE fee_id = ?), "
                        + "receipt_no = (SELECT receipt_no FROM fee_payments WHERE fee_id = ? "
                        + "ORDER BY payment_date DESC, id DESC LIMIT 1) WHERE id = ?")) {
            statement.setInt(1, feeId);
            statement.setInt(2, feeId);
            statement.setInt(3, feeId);
            statement.setInt(4, feeId);
            statement.executeUpdate();
        }
    }
}
