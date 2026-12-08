package com.turboexam.ui;

import com.turboexam.config.Config;
import javafx.concurrent.Task;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.ProgressIndicator;

import java.util.concurrent.Callable;
import java.util.function.Consumer;

public final class Ui {
    private Ui() {}

    public static String css() {
        return Ui.class.getResource("/style.css").toExternalForm();
    }

    /** Aplica la hoja de estilos y el tema actual a un diálogo. */
    public static void aplicarEstilo(Dialog<?> d) {
        DialogPane p = d.getDialogPane();
        if (!p.getStylesheets().contains(css())) p.getStylesheets().add(css());
        p.getStyleClass().remove("dark");
        if ("oscuro".equals(Config.get("tema"))) p.getStyleClass().add("dark");
    }

    /** Ejecuta el trabajo en un hilo en segundo plano sin bloquear la interfaz. */
    public static <T> void async(Node panel, ProgressIndicator pi, Callable<T> trabajo, Consumer<T> alTerminar) {
        async(panel, pi, trabajo, alTerminar, () -> { });
    }

    public static <T> void async(Node panel, ProgressIndicator pi, Callable<T> trabajo, Consumer<T> alTerminar, Runnable alFinalizar) {
        Task<T> t = new Task<>() {
            @Override protected T call() throws Exception { return trabajo.call(); }
        };
        panel.setDisable(true);
        pi.setVisible(true);
        t.setOnSucceeded(e -> { panel.setDisable(false); pi.setVisible(false); alFinalizar.run(); alTerminar.accept(t.getValue()); });
        t.setOnFailed(e -> { panel.setDisable(false); pi.setVisible(false); alFinalizar.run(); error(t.getException()); });
        Thread th = new Thread(t, "turboexam-worker");
        th.setDaemon(true);
        th.start();
    }

    public static void error(Throwable e) {
        Alert a = new Alert(Alert.AlertType.ERROR, e.getMessage() == null ? e.toString() : e.getMessage());
        a.setHeaderText("Ha ocurrido un error");
        aplicarEstilo(a);
        a.showAndWait();
    }

    public static void info(String msg) {
        Alert a = new Alert(Alert.AlertType.INFORMATION, msg);
        a.setHeaderText(null);
        aplicarEstilo(a);
        a.showAndWait();
    }

    public static boolean confirmar(String titulo, String msg) {
        Alert a = new Alert(Alert.AlertType.CONFIRMATION, msg);
        a.setHeaderText(titulo);
        aplicarEstilo(a);
        return a.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK;
    }
}
