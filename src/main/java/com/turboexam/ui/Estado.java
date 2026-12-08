package com.turboexam.ui;

import com.turboexam.db.Repositorio;
import com.turboexam.model.Asignatura;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.util.ArrayList;
import java.util.List;

/** Estado compartido entre pestañas: al cambiar datos se refrescan todas. */
public final class Estado {
    public static final ObservableList<Asignatura> asignaturas = FXCollections.observableArrayList();
    public static final List<Runnable> oyentes = new ArrayList<>();

    private Estado() {}

    public static void notificarCambio() {
        List<Asignatura> nuevas = Repositorio.listAsignaturas();
        // solo se reemplaza la lista si ha cambiado, para no perder la selección de los desplegables
        if (!nuevas.equals(asignaturas)) asignaturas.setAll(nuevas);
        for (Runnable r : oyentes) r.run();
    }
}
