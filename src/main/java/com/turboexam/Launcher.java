package com.turboexam;

/** Punto de entrada para el jar con dependencias y para jpackage (JavaFX no arranca desde una clase Application dentro de un jar normal). */
public final class Launcher {
    private Launcher() {}

    public static void main(String[] args) {
        App.main(args);
    }
}
