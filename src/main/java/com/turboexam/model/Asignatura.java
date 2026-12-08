package com.turboexam.model;

public record Asignatura(int id, String nombre) {
    @Override public String toString() { return nombre; }
}
