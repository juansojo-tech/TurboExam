package com.turboexam.ui;

import com.turboexam.model.Asignatura;
import com.turboexam.model.Examen;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;

import java.time.LocalDate;
import java.util.Optional;

/** Formulario (diálogo) para crear o editar un examen. */
final class ExamenForm {
    /** Datos introducidos por el usuario. */
    record Datos(Asignatura asignatura, LocalDate fecha, String descripcion) {}

    private ExamenForm() {}

    /** existente = null para crear uno nuevo; en ese caso se usa fechaPorDefecto. */
    static Optional<Datos> mostrar(Examen existente, LocalDate fechaPorDefecto) {
        Dialog<ButtonType> d = new Dialog<>();
        d.setTitle(existente == null ? "Nuevo examen" : "Editar examen");
        d.setHeaderText(existente == null ? "Registrar un examen" : "Modificar el examen de " + existente.asignatura());

        ComboBox<Asignatura> cb = new ComboBox<>(Estado.asignaturas);
        cb.setPromptText("Asignatura");
        cb.setMaxWidth(Double.MAX_VALUE);
        if (existente != null) {
            for (Asignatura a : Estado.asignaturas) {
                if (a.id() == existente.asignaturaId()) cb.setValue(a);
            }
        }
        DatePicker dp = new DatePicker(existente != null ? existente.fecha() : fechaPorDefecto);
        dp.setMaxWidth(Double.MAX_VALUE);
        TextField tf = new TextField(existente != null ? existente.descripcion() : "");
        tf.setPromptText("Descripción (opcional)");

        GridPane g = new GridPane();
        g.setHgap(12);
        g.setVgap(12);
        g.setPadding(new Insets(10));
        g.add(new Label("Asignatura"), 0, 0);
        g.add(cb, 1, 0);
        g.add(new Label("Fecha"), 0, 1);
        g.add(dp, 1, 1);
        g.add(new Label("Descripción"), 0, 2);
        g.add(tf, 1, 2);
        GridPane.setHgrow(cb, Priority.ALWAYS);
        GridPane.setHgrow(dp, Priority.ALWAYS);
        GridPane.setHgrow(tf, Priority.ALWAYS);
        g.setMinWidth(420);

        d.getDialogPane().setContent(g);
        d.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        Ui.aplicarEstilo(d);
        Button ok = (Button) d.getDialogPane().lookupButton(ButtonType.OK);
        ok.disableProperty().bind(cb.valueProperty().isNull().or(dp.valueProperty().isNull()));

        return d.showAndWait()
                .filter(b -> b == ButtonType.OK)
                .map(b -> new Datos(cb.getValue(), dp.getValue(), tf.getText().trim()));
    }
}
