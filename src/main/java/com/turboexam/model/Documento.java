package com.turboexam.model;

public record Documento(int id, int asignaturaId, String asignatura, String nombre, String texto, String resumen) {
    @Override public String toString() { return nombre + "  [" + asignatura + "]" + (resumen != null ? "  ✔ resumen" : ""); }
}
