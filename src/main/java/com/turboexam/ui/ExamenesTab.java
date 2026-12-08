package com.turboexam.ui;

import com.turboexam.config.Config;
import com.turboexam.db.Repositorio;
import com.turboexam.model.Asignatura;
import com.turboexam.model.Examen;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;

/** Calendario mensual interactivo + lista de exámenes con cuenta atrás. */
public class ExamenesTab extends HBox {
    private static final Locale ES = Locale.forLanguageTag("es-ES");
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private YearMonth mes = YearMonth.now();
    private List<Examen> examenes = List.of();
    private final GridPane rejilla = new GridPane();
    private final Label titulo = new Label();
    private final ListView<Examen> lista = new ListView<>();
    private final ComboBox<Asignatura> cbAsig = new ComboBox<>(Estado.asignaturas);

    public ExamenesTab() {
        super(18);
        setPadding(new Insets(18));

        // ----- Calendario -----
        Button ant = new Button("◀");
        Button sig = new Button("▶");
        Button hoy = new Button("Hoy");
        ant.setOnAction(e -> { mes = mes.minusMonths(1); pintar(); });
        sig.setOnAction(e -> { mes = mes.plusMonths(1); pintar(); });
        hoy.setOnAction(e -> { mes = YearMonth.now(); pintar(); });
        titulo.getStyleClass().add("h2");
        titulo.setMinWidth(170);
        titulo.setAlignment(Pos.CENTER);
        HBox cab = new HBox(10, ant, titulo, sig, hoy);
        cab.setAlignment(Pos.CENTER);
        rejilla.setHgap(6);
        rejilla.setVgap(6);
        rejilla.setAlignment(Pos.CENTER);

        HBox leyenda = new HBox(8, chip("Examen", "chip-exam"), chip("Próximo", "chip-soon"), chip("Hoy", "chip-today"));
        leyenda.setAlignment(Pos.CENTER);
        Label ayuda = new Label("Haz clic en un día para ver, editar, borrar o añadir exámenes.");
        ayuda.getStyleClass().add("muted");

        VBox izq = new VBox(14, titulo("📅  Calendario"), cab, rejilla, leyenda, ayuda);
        izq.getStyleClass().add("card");
        izq.setAlignment(Pos.TOP_CENTER);

        // ----- Asignaturas -----
        cbAsig.setPromptText("Selecciona asignatura");
        cbAsig.setMaxWidth(Double.MAX_VALUE);
        TextField nueva = new TextField();
        nueva.setPromptText("Nueva asignatura");
        HBox.setHgrow(nueva, Priority.ALWAYS);
        Button btnNueva = new Button("Añadir");
        btnNueva.getStyleClass().add("btn-primary");
        btnNueva.setOnAction(e -> {
            if (nueva.getText().isBlank()) return;
            try {
                Repositorio.addAsignatura(nueva.getText().trim());
                nueva.clear();
                Estado.notificarCambio();
            } catch (Exception ex) { Ui.error(ex); }
        });
        nueva.setOnAction(e -> btnNueva.fire());
        Button btnBorrarAsig = new Button("🗑  Eliminar asignatura seleccionada");
        btnBorrarAsig.getStyleClass().add("btn-danger");
        btnBorrarAsig.setOnAction(e -> {
            Asignatura a = cbAsig.getValue();
            if (a == null) { Ui.info("Selecciona primero una asignatura."); return; }
            if (Ui.confirmar("¿Eliminar «" + a.nombre() + "»?", "Se borrarán también sus exámenes, documentos y tests.")) {
                guardar(() -> Repositorio.deleteAsignatura(a.id()));
            }
        });
        VBox cardAsig = new VBox(10, titulo("📚  Asignaturas"), cbAsig, new HBox(8, nueva, btnNueva), btnBorrarAsig);
        cardAsig.getStyleClass().add("card");

        // ----- Lista de exámenes -----
        lista.setCellFactory(lv -> new ListCell<Examen>() {
            @Override
            protected void updateItem(Examen e, boolean empty) {
                super.updateItem(e, empty);
                getStyleClass().removeAll("exam-soon", "exam-warn", "exam-ok", "exam-past");
                if (empty || e == null) {
                    setText(null);
                    return;
                }
                setText(e.asignatura() + "  ·  " + e.fecha().format(FECHA) + "  ·  " + e.cuentaAtras()
                        + (e.descripcion().isBlank() ? "" : "\n" + e.descripcion()));
                long d = e.diasRestantes();
                getStyleClass().add(d < 0 ? "exam-past" : d <= 3 ? "exam-soon"
                        : d <= Config.getInt("aviso.dias", 7) ? "exam-warn" : "exam-ok");
            }
        });
        lista.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2) editar(lista.getSelectionModel().getSelectedItem());
        });
        Button nuevo = new Button("➕  Nuevo");
        nuevo.getStyleClass().add("btn-primary");
        nuevo.setOnAction(e -> crear(LocalDate.now().plusWeeks(2)));
        Button editar = new Button("✏  Editar");
        editar.setOnAction(e -> editar(lista.getSelectionModel().getSelectedItem()));
        Button borrar = new Button("🗑  Eliminar");
        borrar.getStyleClass().add("btn-danger");
        borrar.setOnAction(e -> eliminar(lista.getSelectionModel().getSelectedItem()));
        Label tip = new Label("Doble clic en un examen para editarlo.");
        tip.getStyleClass().add("muted");
        VBox cardEx = new VBox(10, titulo("📝  Próximos exámenes"), lista, new HBox(8, nuevo, editar, borrar), tip);
        cardEx.getStyleClass().add("card");
        VBox.setVgrow(lista, Priority.ALWAYS);

        VBox der = new VBox(18, cardAsig, cardEx);
        VBox.setVgrow(cardEx, Priority.ALWAYS);
        HBox.setHgrow(der, Priority.ALWAYS);
        getChildren().addAll(izq, der);

        Estado.oyentes.add(this::refrescar);
    }

    private static Label titulo(String texto) {
        Label l = new Label(texto);
        l.getStyleClass().add("h2");
        return l;
    }

    private static Label chip(String texto, String clase) {
        Label l = new Label(texto);
        l.getStyleClass().addAll("chip", clase);
        return l;
    }

    public void refrescar() {
        examenes = Repositorio.listExamenes();
        lista.setItems(FXCollections.observableArrayList(examenes));
        pintar();
    }

    // ----- Acciones sobre exámenes -----
    private void guardar(Runnable accion) {
        try {
            accion.run();
            Estado.notificarCambio();
        } catch (Exception ex) {
            Ui.error(ex);
        }
    }

    private void crear(LocalDate fecha) {
        if (Estado.asignaturas.isEmpty()) {
            Ui.info("Primero crea una asignatura en el panel «Asignaturas».");
            return;
        }
        ExamenForm.mostrar(null, fecha).ifPresent(d ->
                guardar(() -> Repositorio.addExamen(d.asignatura().id(), d.fecha(), d.descripcion())));
    }

    private void editar(Examen x) {
        if (x == null) {
            Ui.info("Selecciona un examen de la lista.");
            return;
        }
        ExamenForm.mostrar(x, x.fecha()).ifPresent(d ->
                guardar(() -> Repositorio.updateExamen(x.id(), d.asignatura().id(), d.fecha(), d.descripcion())));
    }

    private void eliminar(Examen x) {
        if (x == null) {
            Ui.info("Selecciona un examen de la lista.");
            return;
        }
        if (Ui.confirmar("¿Eliminar el examen de «" + x.asignatura() + "»?", "Fecha: " + x.fecha().format(FECHA))) {
            guardar(() -> Repositorio.deleteExamen(x.id()));
        }
    }

    /** Diálogo con los exámenes de un día del calendario: editar, borrar o añadir. */
    private void abrirDia(LocalDate f) {
        Dialog<ButtonType> d = new Dialog<>();
        d.setTitle("Exámenes del " + f.format(FECHA));
        d.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        VBox contenido = new VBox(10);
        contenido.setPadding(new Insets(10));
        contenido.setMinWidth(460);
        d.getDialogPane().setContent(contenido);
        Ui.aplicarEstilo(d);

        Runnable[] pintar = new Runnable[1];
        pintar[0] = () -> {
            contenido.getChildren().clear();
            List<Examen> delDia = examenes.stream().filter(x -> x.fecha().equals(f)).toList();
            if (delDia.isEmpty()) contenido.getChildren().add(new Label("No hay exámenes este día."));
            for (Examen x : delDia) {
                Label l = new Label(x.asignatura() + (x.descripcion().isBlank() ? "" : " — " + x.descripcion())
                        + "  (" + x.cuentaAtras() + ")");
                l.setWrapText(true);
                l.setMaxWidth(Double.MAX_VALUE);
                HBox.setHgrow(l, Priority.ALWAYS);
                Button ed = new Button("✏  Editar");
                ed.setOnAction(ev -> { editar(x); pintar[0].run(); });
                Button bo = new Button("🗑  Eliminar");
                bo.getStyleClass().add("btn-danger");
                bo.setOnAction(ev -> { eliminar(x); pintar[0].run(); });
                HBox fila = new HBox(8, l, ed, bo);
                fila.setAlignment(Pos.CENTER_LEFT);
                contenido.getChildren().add(fila);
            }
            Button nuevo = new Button("➕  Añadir examen este día");
            nuevo.getStyleClass().add("btn-primary");
            nuevo.setOnAction(ev -> { crear(f); pintar[0].run(); });
            contenido.getChildren().add(nuevo);
        };
        pintar[0].run();
        d.showAndWait();
    }

    // ----- Calendario -----
    private void pintar() {
        titulo.setText(mes.getMonth().getDisplayName(TextStyle.FULL, ES) + " " + mes.getYear());
        rejilla.getChildren().clear();
        String[] dias = {"L", "M", "X", "J", "V", "S", "D"};
        for (int i = 0; i < 7; i++) {
            Label l = new Label(dias[i]);
            l.setMinWidth(52);
            l.setAlignment(Pos.CENTER);
            l.getStyleClass().add("cal-head");
            rejilla.add(l, i, 0);
        }
        int umbral = Config.getInt("aviso.dias", 7);
        int offset = mes.atDay(1).getDayOfWeek().getValue() - 1;
        for (int dia = 1; dia <= mes.lengthOfMonth(); dia++) {
            LocalDate f = mes.atDay(dia);
            int pos = offset + dia - 1;
            Label c = new Label(String.valueOf(dia));
            c.setMinSize(52, 44);
            c.setAlignment(Pos.CENTER);
            c.getStyleClass().add("cal-day");
            List<Examen> delDia = examenes.stream().filter(x -> x.fecha().equals(f)).toList();
            if (!delDia.isEmpty()) {
                c.getStyleClass().add(delDia.get(0).proximo(umbral) ? "cal-exam-soon" : "cal-exam");
                StringBuilder sb = new StringBuilder();
                for (Examen x : delDia) sb.append(x.asignatura()).append(" · ").append(x.cuentaAtras()).append("\n");
                Tooltip.install(c, new Tooltip(sb.toString().trim()));
            }
            if (f.equals(LocalDate.now())) c.getStyleClass().add("cal-today");
            c.setOnMouseClicked(ev -> abrirDia(f));
            rejilla.add(c, pos % 7, pos / 7 + 1);
        }
    }
}
