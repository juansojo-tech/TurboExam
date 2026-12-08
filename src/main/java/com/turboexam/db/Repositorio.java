package com.turboexam.db;

import com.turboexam.model.*;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Acceso a datos (CRUD) de toda la aplicación mediante JDBC. */
public final class Repositorio {
    private Repositorio() {}

    private interface Mapper<T> { T map(ResultSet rs) throws SQLException; }

    private static <T> List<T> consultar(String sql, Mapper<T> m, Object... p) {
        try (Connection c = Database.get(); PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < p.length; i++) ps.setObject(i + 1, p[i]);
            try (ResultSet rs = ps.executeQuery()) {
                List<T> out = new ArrayList<>();
                while (rs.next()) out.add(m.map(rs));
                return out;
            }
        } catch (SQLException e) { throw error(e); }
    }

    private static int actualizar(String sql, Object... p) {
        try (Connection c = Database.get(); PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < p.length; i++) ps.setObject(i + 1, p[i]);
            return ps.executeUpdate();
        } catch (SQLException e) { throw error(e); }
    }

    private static IllegalStateException error(SQLException e) {
        return new IllegalStateException("Error de base de datos: " + e.getMessage(), e);
    }

    // ---------- Asignaturas ----------
    public static List<Asignatura> listAsignaturas() {
        return consultar("SELECT id, nombre FROM asignatura ORDER BY nombre",
                rs -> new Asignatura(rs.getInt("id"), rs.getString("nombre")));
    }
    public static void addAsignatura(String nombre) { actualizar("INSERT INTO asignatura(nombre) VALUES (?)", nombre); }
    public static void deleteAsignatura(int id) { actualizar("DELETE FROM asignatura WHERE id=?", id); }

    // ---------- Exámenes ----------
    public static List<Examen> listExamenes() {
        return consultar("SELECT e.id, e.asignatura_id, a.nombre, e.fecha, e.descripcion FROM examen e "
                + "JOIN asignatura a ON a.id=e.asignatura_id ORDER BY e.fecha",
                rs -> new Examen(rs.getInt(1), rs.getInt(2), rs.getString(3),
                        rs.getObject(4, LocalDate.class), rs.getString(5)));
    }
    public static void addExamen(int asignaturaId, LocalDate fecha, String desc) {
        actualizar("INSERT INTO examen(asignatura_id, fecha, descripcion) VALUES (?,?,?)", asignaturaId, fecha, desc);
    }
    public static void deleteExamen(int id) { actualizar("DELETE FROM examen WHERE id=?", id); }
    public static void updateExamen(int id, int asignaturaId, LocalDate fecha, String desc) {
        actualizar("UPDATE examen SET asignatura_id=?, fecha=?, descripcion=? WHERE id=?", asignaturaId, fecha, desc, id);
    }

    // ---------- Documentos ----------
    public static List<Documento> listDocumentos() {
        return consultar("SELECT d.id, d.asignatura_id, a.nombre, d.nombre, d.texto, d.resumen FROM documento d "
                + "JOIN asignatura a ON a.id=d.asignatura_id ORDER BY a.nombre, d.nombre",
                rs -> new Documento(rs.getInt(1), rs.getInt(2), rs.getString(3), rs.getString(4),
                        rs.getString(5), rs.getString(6)));
    }
    public static void addDocumento(int asignaturaId, String nombre, String texto) {
        actualizar("INSERT INTO documento(asignatura_id, nombre, texto) VALUES (?,?,?)", asignaturaId, nombre, texto);
    }
    public static void setResumen(int docId, String resumen) {
        actualizar("UPDATE documento SET resumen=? WHERE id=?", resumen, docId);
    }
    public static void deleteDocumento(int id) { actualizar("DELETE FROM documento WHERE id=?", id); }

    // ---------- Cuestionarios ----------
    public static List<Cuestionario> listCuestionarios() {
        return consultar("SELECT id, documento_id, titulo, fecha_creacion FROM cuestionario ORDER BY fecha_creacion DESC",
                rs -> new Cuestionario(rs.getInt(1), rs.getInt(2), rs.getString(3),
                        rs.getTimestamp(4).toLocalDateTime()));
    }
    public static List<Pregunta> listPreguntas(int cuestionarioId) {
        return consultar("SELECT id, enunciado, opcion_a, opcion_b, opcion_c, opcion_d, correcta "
                + "FROM pregunta WHERE cuestionario_id=? ORDER BY id",
                rs -> new Pregunta(rs.getInt(1), rs.getString(2),
                        List.of(rs.getString(3), rs.getString(4), rs.getString(5), rs.getString(6)), rs.getInt(7)),
                cuestionarioId);
    }
    public static void deleteCuestionario(int id) { actualizar("DELETE FROM cuestionario WHERE id=?", id); }

    /** Guarda cuestionario y preguntas en una única transacción. */
    public static int addCuestionario(int documentoId, String titulo, List<Pregunta> preguntas) {
        try (Connection c = Database.get()) {
            c.setAutoCommit(false);
            try {
                int id;
                try (PreparedStatement ps = c.prepareStatement(
                        "INSERT INTO cuestionario(documento_id, titulo) VALUES (?,?)", Statement.RETURN_GENERATED_KEYS)) {
                    ps.setInt(1, documentoId);
                    ps.setString(2, titulo);
                    ps.executeUpdate();
                    try (ResultSet k = ps.getGeneratedKeys()) { k.next(); id = k.getInt(1); }
                }
                try (PreparedStatement ps = c.prepareStatement("INSERT INTO pregunta(cuestionario_id, enunciado, "
                        + "opcion_a, opcion_b, opcion_c, opcion_d, correcta) VALUES (?,?,?,?,?,?,?)")) {
                    for (Pregunta p : preguntas) {
                        ps.setInt(1, id);
                        ps.setString(2, p.enunciado());
                        for (int i = 0; i < 4; i++) ps.setString(3 + i, p.opciones().get(i));
                        ps.setInt(7, p.correcta());
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }
                c.commit();
                return id;
            } catch (SQLException e) { c.rollback(); throw e; }
        } catch (SQLException e) { throw error(e); }
    }

    // ---------- Resultados ----------
    public static void addResultado(int cuestionarioId, int aciertos, int total) {
        actualizar("INSERT INTO resultado(cuestionario_id, aciertos, total) VALUES (?,?,?)",
                cuestionarioId, aciertos, total);
    }
    public static List<Resultado> listResultados() {
        return consultar("SELECT r.id, a.nombre, c.titulo, r.fecha, r.aciertos, r.total FROM resultado r "
                + "JOIN cuestionario c ON c.id=r.cuestionario_id JOIN documento d ON d.id=c.documento_id "
                + "JOIN asignatura a ON a.id=d.asignatura_id ORDER BY r.fecha",
                rs -> new Resultado(rs.getInt(1), rs.getString(2), rs.getString(3),
                        rs.getTimestamp(4).toLocalDateTime(), rs.getInt(5), rs.getInt(6)));
    }
}
