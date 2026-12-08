package com.turboexam.ui;

import com.turboexam.config.Config;
import com.turboexam.db.Repositorio;
import com.turboexam.model.Asignatura;
import com.turboexam.model.Documento;
import com.turboexam.model.Pregunta;
import com.turboexam.service.OcrService;
import com.turboexam.service.OllamaService;
import com.turboexam.service.PdfService;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextArea;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.io.File;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Consumer;

/** Gestión de PDF (con OCR), selector de modelo de IA, resúmenes y generación de tests. */
public class DocumentosTab extends HBox {
    private final PdfService pdf = new PdfService();
    private final OllamaService ia = new OllamaService();
    private final ComboBox<Asignatura> cbAsig = new ComboBox<>(Estado.asignaturas);
    private final ListView<Documento> lista = new ListView<>();
    private final TextArea resumen = new TextArea();
    private final ProgressIndicator spinner = new ProgressIndicator();
    private final Spinner<Integer> numPreguntas = new Spinner<>(3, 20, 8);
    private final ComboBox<String> cbModelo = new ComboBox<>();
    private final Label estadoModelo = new Label();
    private final Label estado = new Label();
    private final CheckBox chkOcr = new CheckBox("Leer PDF escaneados con OCR");
    private final Label estadoOcr = new Label();
    private final Consumer<String> progreso = m -> Platform.runLater(() -> estado.setText(m));
    private boolean actualizandoModelos;

    public DocumentosTab() {
        super(18);
        setPadding(new Insets(18));

        // ----- Columna izquierda: material -----
        cbAsig.setPromptText("Asignatura del PDF");
        cbAsig.setMaxWidth(Double.MAX_VALUE);
        Button btnAdd = new Button("📎  Añadir PDF…");
        btnAdd.getStyleClass().add("btn-primary");
        btnAdd.setOnAction(e -> anadirPdf());
        Button btnDel = new Button("🗑  Eliminar");
        btnDel.getStyleClass().add("btn-danger");
        btnDel.setOnAction(e -> {
            Documento d = lista.getSelectionModel().getSelectedItem();
            if (d == null) { Ui.info("Selecciona un documento de la lista."); return; }
            if (Ui.confirmar("¿Eliminar «" + d.nombre() + "»?", "Se borrarán también sus tests y resultados.")) {
                try {
                    Repositorio.deleteDocumento(d.id());
                    Estado.notificarCambio();
                } catch (Exception ex) { Ui.error(ex); }
            }
        });
        chkOcr.setOnAction(e -> {
            Config.set("ocr.auto", String.valueOf(chkOcr.isSelected()));
            Config.save();
        });
        estadoOcr.getStyleClass().add("muted");
        estadoOcr.setWrapText(true);

        VBox izq = new VBox(10, titulo("📄  Material de estudio"), cbAsig, new HBox(8, btnAdd, btnDel), lista,
                chkOcr, estadoOcr);
        izq.getStyleClass().add("card");
        izq.setPrefWidth(360);
        izq.setMinWidth(320);
        VBox.setVgrow(lista, Priority.ALWAYS);

        // ----- Columna derecha: IA -----
        cbModelo.setPrefWidth(230);
        cbModelo.setPromptText("Modelo de IA");
        cbModelo.setOnAction(e -> {
            if (!actualizandoModelos && cbModelo.getValue() != null) {
                Config.set("ollama.model", cbModelo.getValue());
                Config.save();
            }
        });
        Button btnModelos = new Button("↻");
        btnModelos.setOnAction(e -> cargarModelos());
        estadoModelo.getStyleClass().add("muted");
        HBox filaModelo = new HBox(8, new Label("Modelo:"), cbModelo, btnModelos, estadoModelo);
        filaModelo.setAlignment(Pos.CENTER_LEFT);

        resumen.setEditable(false);
        resumen.setWrapText(true);
        resumen.setPromptText("Selecciona un documento. Aquí aparecerá su resumen.");
        spinner.setVisible(false);
        spinner.setPrefSize(26, 26);
        numPreguntas.setPrefWidth(80);
        Button btnRes = new Button("✨  Generar resumen");
        btnRes.getStyleClass().add("btn-primary");
        btnRes.setOnAction(e -> generarResumen());
        Button btnTest = new Button("📝  Generar test");
        btnTest.getStyleClass().add("btn-primary");
        btnTest.setOnAction(e -> generarTest());
        HBox acciones = new HBox(10, btnRes, new Label("Preguntas:"), numPreguntas, btnTest, spinner);
        acciones.setAlignment(Pos.CENTER_LEFT);
        estado.getStyleClass().add("muted");

        VBox der = new VBox(10, titulo("🤖  Resumen y tests con IA local"), filaModelo, acciones, estado, resumen);
        der.getStyleClass().add("card");
        VBox.setVgrow(resumen, Priority.ALWAYS);
        HBox.setHgrow(der, Priority.ALWAYS);
        getChildren().addAll(izq, der);

        lista.getSelectionModel().selectedItemProperty().addListener((o, a, d) ->
                resumen.setText(d == null || d.resumen() == null ? "" : d.resumen()));
        Estado.oyentes.add(this::refrescar);
        cargarModelos();
    }

    private static Label titulo(String texto) {
        Label l = new Label(texto);
        l.getStyleClass().add("h2");
        return l;
    }

    public void refrescar() {
        Documento sel = lista.getSelectionModel().getSelectedItem();
        List<Documento> docs = Repositorio.listDocumentos();
        lista.setItems(FXCollections.observableArrayList(docs));
        if (sel != null) {
            docs.stream().filter(d -> d.id() == sel.id()).findFirst()
                    .ifPresent(d -> lista.getSelectionModel().select(d));
        }
        chkOcr.setSelected(Config.getBool("ocr.auto"));
        estadoOcr.setText(OcrService.datosDisponibles()
                ? "Datos de idioma del OCR instalados ✔"
                : "⚠ Faltan los datos de idioma del OCR: abre ⚙ Ajustes → «Descargar datos de idioma».");
    }

    // ----- Modelos de IA -----
    private void cargarModelos() {
        estadoModelo.setText("Buscando modelos…");
        Thread t = new Thread(() -> {
            try {
                List<String> ms = ia.listarModelos();
                Platform.runLater(() -> mostrarModelos(ms));
            } catch (Exception e) {
                String msg = e.getMessage();
                Platform.runLater(() -> {
                    cbModelo.getItems().clear();
                    estadoModelo.setText("⚠ " + msg);
                });
            }
        }, "turboexam-modelos");
        t.setDaemon(true);
        t.start();
    }

    private void mostrarModelos(List<String> ms) {
        actualizandoModelos = true;
        cbModelo.getItems().setAll(ms);
        String actual = OllamaService.modelo();
        String elegido = null;
        for (String m : ms) {
            if (m.equals(actual) || m.startsWith(actual + ":")) elegido = m;
        }
        if (elegido == null && !ms.isEmpty()) {
            elegido = ms.get(0);
            Config.set("ollama.model", elegido);
            Config.save();
        }
        cbModelo.setValue(elegido);
        actualizandoModelos = false;
        estadoModelo.setText(ms.isEmpty()
                ? "⚠ No hay modelos instalados. Ejecuta: ollama pull llama3.2"
                : ms.size() + " modelo(s) disponible(s)");
    }

    // ----- Acciones -----
    private void anadirPdf() {
        Asignatura a = cbAsig.getValue();
        if (a == null) { Ui.info("Primero elige la asignatura a la que pertenece el PDF."); return; }
        FileChooser fc = new FileChooser();
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF", "*.pdf"));
        File f = fc.showOpenDialog(getScene().getWindow());
        if (f == null) return;
        Ui.async(this, spinner, () -> {
            PdfService.Texto t = pdf.extraerTexto(f, progreso);
            Repositorio.addDocumento(a.id(), f.getName(), t.texto());
            return t;
        }, t -> {
            Estado.notificarCambio();
            Ui.info("PDF añadido (" + t.texto().length() + " caracteres"
                    + (t.ocr() ? ", leídos con OCR" : "") + ").");
        }, () -> estado.setText(""));
    }

    private void generarResumen() {
        Documento d = lista.getSelectionModel().getSelectedItem();
        if (d == null) { Ui.info("Selecciona un documento."); return; }
        progreso.accept("Generando resumen con " + OllamaService.modelo() + "…");
        Ui.async(this, spinner, () -> {
            String r = ia.resumir(d.texto());
            Repositorio.setResumen(d.id(), r);
            return r;
        }, r -> {
            Estado.notificarCambio();
            resumen.setText(r);
        }, () -> estado.setText(""));
    }

    private void generarTest() {
        Documento d = lista.getSelectionModel().getSelectedItem();
        if (d == null) { Ui.info("Selecciona un documento."); return; }
        int n = numPreguntas.getValue();
        progreso.accept("Generando test con " + OllamaService.modelo() + "…");
        Ui.async(this, spinner, () -> {
            List<Pregunta> ps = ia.generarTest(d.texto(), n);
            String titulo = "Test " + d.nombre() + " ("
                    + LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM HH:mm")) + ")";
            Repositorio.addCuestionario(d.id(), titulo, ps);
            return ps.size();
        }, k -> {
            Estado.notificarCambio();
            Ui.info("Test generado con " + k + " preguntas. Ya puedes hacerlo en la pestaña «Tests».");
        }, () -> estado.setText(""));
    }
}
