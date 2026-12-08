package com.turboexam.model;

import java.time.LocalDateTime;

public record Cuestionario(int id, int documentoId, String titulo, LocalDateTime fecha) {
    @Override public String toString() { return titulo; }
}
