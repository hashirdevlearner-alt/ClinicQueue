
package com.clinic;

import java.sql.*;
import java.util.*;

public final class Db {

    private Db() {}

    public static Connection open() throws SQLException {

        String user = System.getenv("CLINIC_DB_USER");
        String pass = System.getenv("CLINIC_DB_PASSWORD");

        if (user == null || user.isBlank()
                || pass == null || pass.isBlank()) {
            throw new SQLException(
                "Set CLINIC_DB_USER and CLINIC_DB_PASSWORD before starting Tomcat."
            );
        }

        try {
            Class.forName(
                "com.microsoft.sqlserver.jdbc.SQLServerDriver"
            );
        } catch (ClassNotFoundException e) {
            throw new SQLException(
                "Microsoft SQL Server JDBC Driver not found.", e
            );
        }

        String url =
            "jdbc:sqlserver://127.0.0.1:1433;" +
            "databaseName=clinic_queue_db;" +
            "encrypt=true;" +
            "trustServerCertificate=true;";

        return DriverManager.getConnection(url, user, pass);
    }

    public static PreparedStatement statement(
            Connection c, String sql, Object... args)
            throws SQLException {

        PreparedStatement p = c.prepareStatement(sql);

        for (int i = 0; i < args.length; i++) {
            p.setObject(i + 1, args[i]);
        }

        return p;
    }

    public static List<Map<String, Object>> rows(
            Connection c, String sql, Object... args)
            throws SQLException {

        try (PreparedStatement p = statement(c, sql, args);
             ResultSet r = p.executeQuery()) {

            List<Map<String, Object>> list = new ArrayList<>();
            ResultSetMetaData m = r.getMetaData();

            while (r.next()) {
                Map<String, Object> row = new LinkedHashMap<>();

                for (int i = 1; i <= m.getColumnCount(); i++) {
                    row.put(m.getColumnLabel(i), r.getObject(i));
                }

                list.add(row);
            }

            return list;
        }
    }

    public static int update(
            Connection c, String sql, Object... args)
            throws SQLException {

        try (PreparedStatement p = statement(c, sql, args)) {
            return p.executeUpdate();
        }
    }

    public static Map<String, Object> one(
            Connection c, String sql, Object... args)
            throws SQLException {

        var rows = rows(c, sql, args);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public static int number(Object o) {
        return ((Number) o).intValue();
    }
}
