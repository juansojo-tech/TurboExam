package com.turboexam.model;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

public record Examen(int id, int asignaturaId, String asignatura, LocalDate fecha, String descripcion) {

    public long diasRestantes() {
        return ChronoUnit.DAYS.between(LocalDate.now(), fecha);
    }

    /** true si el examen es hoy o en los próximos «umbral» días. */
    public boolean proximo(int umbral) {
        long d = diasRestantes();
        return d >= 0 && d <= umbral;
    }

    public String cuentaAtras() {
        long d = diasRestantes();
        if (d > 0) return "Faltan " + d + (d == 1 ? " día" : " días");
        return d == 0 ? "¡Es hoy!" : "Finalizado";
    }

    @Override
    public String toString() {
        return asignatura + " · " + fecha.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")) + " · " + cuentaAtras()
                + (descripcion.isBlank() ? "" : " (" + descripcion + ")");
    }
}
