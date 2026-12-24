package com.studentmarketplace.repositories;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class AdminRepositorySql {
    private AdminRepositorySql() {}

    private static void bind(PreparedStatement statement, Object... args) throws SQLException {
        for (int i = 0; i < args.length; i++) statement.setObject(i + 1, args[i]);
    }

    public static List<Map<String, Object>> rows(Connection c, String sql, Object... args) throws SQLException {
        try (var statement = c.prepareStatement(sql)) {
            bind(statement, args);
            try (var rs = statement.executeQuery()) {
                var columns = rs.getMetaData();
                List<Map<String, Object>> result = new ArrayList<>();
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    for (int i = 1; i <= columns.getColumnCount(); i++) {
                        Object value = rs.getObject(i);
                        row.put(columns.getColumnLabel(i), value instanceof Number || value instanceof Boolean ? value : rs.getString(i));
                    }
                    result.add(row);
                }
                return result;
            }
        }
    }

    public static int update(Connection c, String sql, Object... args) throws SQLException {
        try (var statement = c.prepareStatement(sql)) {
            bind(statement, args);
            return statement.executeUpdate();
        }
    }

    public static void audit(Connection c, Long actor, String action, Long id, String detail) throws SQLException {
        update(c, """
                INSERT INTO admin_audit(actor_id,actor_name,action_name,target_id,detail)
                VALUES (?,COALESCE((SELECT username FROM app_user WHERE user_id=?),'Hệ thống'),?,?,?)
                """, actor, actor, action, id, detail);
    }
}
