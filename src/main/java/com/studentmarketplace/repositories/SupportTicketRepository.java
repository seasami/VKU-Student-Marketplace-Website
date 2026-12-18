package com.studentmarketplace.repositories;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.studentmarketplace.models.SupportTicket;
import com.studentmarketplace.utilities.JdbcUtil;

public class SupportTicketRepository {
    public Optional<SupportTicket> findById(Long ticketId) throws SQLException {
        String sql = "SELECT * FROM support_ticket WHERE ticket_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, ticketId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return Optional.of(mapSupportTicket(resultSet));
                }
            }
        }
        return Optional.empty();
    }

    public List<SupportTicket> findByRequesterId(Long requesterId) throws SQLException {
        String sql = "SELECT * FROM support_ticket WHERE requester_id = ? ORDER BY updated_at DESC, ticket_id DESC";
        List<SupportTicket> tickets = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, requesterId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    tickets.add(mapSupportTicket(resultSet));
                }
            }
        }
        return tickets;
    }

    public List<SupportTicket> findByAdminId(Long adminId) throws SQLException {
        String sql = "SELECT * FROM support_ticket WHERE assigned_admin_id = ?";
        List<SupportTicket> tickets = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, adminId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    tickets.add(mapSupportTicket(resultSet));
                }
            }
        }
        return tickets;
    }

    public List<SupportTicket> findByStatus(String status) throws SQLException {
        String sql = """
                SELECT * FROM support_ticket WHERE (? IS NULL OR status = ?)
                ORDER BY FIELD(status, 'OPEN', 'IN_PROGRESS', 'RESOLVED', 'CLOSED'),
                         FIELD(priority, 'URGENT', 'HIGH', 'NORMAL', 'LOW'), updated_at DESC, ticket_id DESC
                """;
        List<SupportTicket> tickets = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, status);
            statement.setString(2, status);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    tickets.add(mapSupportTicket(resultSet));
                }
            }
        }
        return tickets;
    }

    public Long insert(SupportTicket ticket) throws SQLException {
        String sql = "INSERT INTO support_ticket (requester_id, subject, description, priority) VALUES (?, ?, ?, ?)";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, PreparedStatement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, ticket.getRequesterId());
            statement.setString(2, ticket.getSubject());
            statement.setString(3, ticket.getDescription());
            statement.setString(4, ticket.getPriority());
            int affectedRows = statement.executeUpdate();
            if (affectedRows == 0) {
                throw new SQLException("Tạo support ticket thất bại.");
            }
            try (ResultSet generatedKeys = statement.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    return generatedKeys.getLong(1);
                } else {
                    throw new SQLException("Tạo support ticket thất bại. Không nhận được ID.");
                }
            }
        }
    }

    public int assignAdmin(Long ticketId, Long adminId) throws SQLException {
        String sql = """
                UPDATE support_ticket SET assigned_admin_id = ?, status = 'IN_PROGRESS'
                WHERE ticket_id = ? AND status IN ('OPEN', 'IN_PROGRESS') AND assigned_admin_id IS NULL
                """;
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, adminId);
            statement.setLong(2, ticketId);
            return statement.executeUpdate();
        }
    }

    public int updateStatus(Long ticketId, String status) throws SQLException {
        String sql = "UPDATE support_ticket SET status = ? WHERE ticket_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, status);
            statement.setLong(2, ticketId);
            return statement.executeUpdate();
        }
    }

    public int resolve(Long ticketId, Long adminId, String resolutionNote) throws SQLException {
        String sql = """
                UPDATE support_ticket SET status = 'RESOLVED', resolution_note = ?, resolved_at = CURRENT_TIMESTAMP
                WHERE ticket_id = ? AND assigned_admin_id = ? AND status = 'IN_PROGRESS'
                """;
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            JdbcUtil.setNullableString(statement, 1, resolutionNote);
            statement.setLong(2, ticketId);
            statement.setLong(3, adminId);
            return statement.executeUpdate();
        }
    }

    public int close(Long ticketId, Long adminId) throws SQLException {
        String sql = "UPDATE support_ticket SET status = 'CLOSED' WHERE ticket_id = ? AND assigned_admin_id = ? AND status = 'RESOLVED'";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, ticketId);
            statement.setLong(2, adminId);
            return statement.executeUpdate();
        }
    }

    private SupportTicket mapSupportTicket(ResultSet resultSet) throws SQLException {
        Long assignedAdminId = resultSet.getObject("assigned_admin_id", Long.class);
        String resolutionNote = resultSet.getObject("resolution_note", String.class);
        LocalDateTime resolvedAt = resultSet.getObject("resolved_at", LocalDateTime.class);
        return new SupportTicket(
                resultSet.getLong("ticket_id"),
                resultSet.getLong("requester_id"),
                assignedAdminId,
                resultSet.getString("subject"),
                resultSet.getString("description"),
                resultSet.getString("priority"),
                resultSet.getString("status"),
                resolutionNote,
                resultSet.getObject("created_at", LocalDateTime.class),
                resultSet.getObject("updated_at", LocalDateTime.class),
                resolvedAt
        );
    }
}
