package com.turboexam.model;

import java.util.List;

/** correcta: índice de la opción correcta (0=A ... 3=D). */
public record Pregunta(int id, String enunciado, List<String> opciones, int correcta) {}
