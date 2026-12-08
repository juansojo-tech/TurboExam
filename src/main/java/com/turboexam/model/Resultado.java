package com.turboexam.model;

import java.time.LocalDateTime;

public record Resultado(int id, String asignatura, String test, LocalDateTime fecha, int aciertos, int total) {
    public double porcentaje() { return total == 0 ? 0 : aciertos * 100.0 / total; }
}
