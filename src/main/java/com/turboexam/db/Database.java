package com.turboexam.db;

import com.turboexam.config.Config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/** Conexión JDBC con MySQL. Los datos de conexión se leen de Config en cada llamada. */
public final class Database {
    private static final String PARAMS = "?serverTimezone=UTC&useUnicode=true&characterEncoding=UTF-8&characterSetResults=UTF-8"
            + "&connectionCollation=utf8mb4_unicode_ci"
            + "&allowPublicKeyRetrieval=true&useSSL=false&connectTimeout=5000";

    static {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            // el driver también se registra solo por el mecanismo de servicios
        }
    }

    private Database() {}

    private static String url(String host, String bd) {
        return "jdbc:mysql://" + host + "/" + bd + PARAMS;
    }

    public static Connection get() throws SQLException {
        return DriverManager.getConnection(url(Config.get("db.host"), "turboexam"),
                Config.get("db.user"), Config.get("db.pass"));
    }

    /** Comprueba que se puede entrar al servidor con esos datos (sin tocar la base de datos). */
    public static void probar(String host, String user, String pass) throws SQLException {
        try (Connection c = DriverManager.getConnection(url(host, ""), user, pass)) {
            c.isValid(3);
        }
    }

    /** Crea la base de datos y las tablas si no existen (ejecuta schema.sql). */
    public static void init() throws SQLException, IOException {
        String sql;
        try (InputStream in = Database.class.getResourceAsStream("/schema.sql")) {
            sql = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        try (Connection c = DriverManager.getConnection(url(Config.get("db.host"), ""),
                Config.get("db.user"), Config.get("db.pass"));
             Statement st = c.createStatement()) {
            for (String s : sql.split(";")) {
                String t = s.replaceAll("(?m)--.*$", "").trim();
                if (!t.isEmpty()) st.execute(t);
            }
            // Si la base de datos ya existia con otra codificacion, se pasa a utf8mb4 (tildes, ñ...)
            st.execute("ALTER DATABASE turboexam CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
            for (String tabla : new String[]{"asignatura", "examen", "documento", "cuestionario", "pregunta", "resultado"}) {
                st.execute("ALTER TABLE " + tabla + " CONVERT TO CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
            }
        }
    }
}
