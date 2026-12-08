package com.turboexam.ui;

import com.turboexam.db.Repositorio;
import com.turboexam.model.Cuestionario;
import com.turboexam.model.Pregunta;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Toggle;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;

/** Realización y corrección de cuestionarios. */
public class TestTab extends VBox {
    private final ComboBox<Cuestionario> cbTest = new ComboBox<>();
    private final VBox contenido = new VBox(14);
    private final Button btnCorregir = new Button("✔  Corregir");
    private final Label nota = new Label();
    private final Label progreso = new Label();
    private final List<ToggleGroup> grupos = new ArrayList<>();
    private List<Pregunta> preguntas = List.of();
    private Cuestionario actual;
    private boolean corregido;

    public TestTab() {
        super(14);
        setPadding(new Insets(18));

        cbTest.setPromptText("Elige un test");
        cbTest.setPrefWidth(430);
        Button btnEmpezar = new Button("▶  Empezar");
        btnEmpezar.getStyleClass().add("btn-primary");
        btnEmpezar.setOnAction(e -> empezar());
        Button btnBorrar = new Button("🗑  Eliminar test");
        btnBorrar.getStyleClass().add("btn-danger");
        btnBorrar.setOnAction(e -> {
            Cuestionario c = cbTest.getValue();
            if (c == null) return;
            if (Ui.confirmar("¿Eliminar este test?", c.titulo())) {
                try {
                    Repositorio.deleteCuestionario(c.id());
                    Estado.notificarCambio();
                } catch (Exception ex) { Ui.error(ex); }
            }
        });
        Label t = new Label("📝  Tests");
        t.getStyleClass().add("h2");
        HBox barra = new HBox(10, cbTest, btnEmpezar, btnBorrar);
        barra.setAlignment(Pos.CENTER_LEFT);
        VBox cardTop = new VBox(10, t, barra);
        cardTop.getStyleClass().add("card");

        btnCorregir.setDisable(true);
        btnCorregir.getStyleClass().add("btn-primary");
        btnCorregir.setOnAction(e -> corregir());
        nota.getStyleClass().add("h2");
        progreso.getStyleClass().add("muted");
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        HBox pie = new HBox(15, btnCorregir, nota, sp, progreso);
        pie.setAlignment(Pos.CENTER_LEFT);
        pie.getStyleClass().add("card");

        ScrollPane sp2 = new ScrollPane(contenido);
        sp2.setFitToWidth(true);
        contenido.setPadding(new Insets(4));
        VBox.setVgrow(sp2, Priority.ALWAYS);
        mensajeVacio();

        getChildren().addAll(cardTop, sp2, pie);
        Estado.oyentes.add(this::refrescar);
    }

    private void mensajeVacio() {
        contenido.getChildren().setAll(new Label("Elige un test y pulsa «Empezar». Puedes generarlos desde la pestaña Documentos."));
    }

    public void refrescar() {
        Cuestionario sel = cbTest.getValue();
        cbTest.setItems(FXCollections.observableArrayList(Repositorio.listCuestionarios()));
        if (sel != null) {
            cbTest.getItems().stream().filter(c -> c.id() == sel.id()).findFirst().ifPresent(cbTest::setValue);
        }
    }

    private void actualizarProgreso() {
        long n = grupos.stream().filter(g -> g.getSelectedToggle() != null).count();
        progreso.setText("Respondidas " + n + " de " + grupos.size());
    }

    private void empezar() {
        actual = cbTest.getValue();
        if (actual == null) return;
        preguntas = Repositorio.listPreguntas(actual.id());
        grupos.clear();
        contenido.getChildren().clear();
        nota.setText("");
        nota.getStyleClass().removeAll("nota-ok", "nota-bad");
        corregido = false;
        for (int i = 0; i < preguntas.size(); i++) {
            Pregunta p = preguntas.get(i);
            Label q = new Label((i + 1) + ". " + p.enunciado());
            q.setWrapText(true);
            q.getStyleClass().add("pregunta");
            VBox bloque = new VBox(6, q);
            bloque.getStyleClass().add("q-card");
            ToggleGroup g = new ToggleGroup();
            g.selectedToggleProperty().addListener((o, a, b) -> {
                if (!corregido) actualizarProgreso();
            });
            grupos.add(g);
            for (int j = 0; j < p.opciones().size(); j++) {
                RadioButton rb = new RadioButton((char) ('A' + j) + ") " + p.opciones().get(j));
                rb.setToggleGroup(g);
                rb.setUserData(j);
                rb.setWrapText(true);
                bloque.getChildren().add(rb);
            }
            contenido.getChildren().add(bloque);
        }
        actualizarProgreso();
        btnCorregir.setDisable(false);
    }

    private void corregir() {
        corregido = true;
        int aciertos = 0;
        for (int i = 0; i < preguntas.size(); i++) {
            Pregunta p = preguntas.get(i);
            ToggleGroup g = grupos.get(i);
            Toggle marcado = g.getSelectedToggle();
            if (marcado != null && (int) marcado.getUserData() == p.correcta()) aciertos++;
            for (Toggle t : g.getToggles()) {
                RadioButton rb = (RadioButton) t;
                int idx = (int) rb.getUserData();
                if (idx == p.correcta()) rb.getStyleClass().add("opt-ok");
                else if (rb.isSelected()) rb.getStyleClass().add("opt-wrong");
                rb.setMouseTransparent(true);
                rb.setFocusTraversable(false);
            }
        }
        btnCorregir.setDisable(true);
        int total = preguntas.size();
        int pct = total == 0 ? 0 : Math.round(aciertos * 100f / total);
        nota.setText("Resultado: " + aciertos + " / " + total + "  (" + pct + " %)");
        nota.getStyleClass().add(pct >= 50 ? "nota-ok" : "nota-bad");
        progreso.setText("Test corregido");
        Repositorio.addResultado(actual.id(), aciertos, total);
        Estado.notificarCambio();
    }
}
