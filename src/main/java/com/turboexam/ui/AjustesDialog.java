package com.turboexam.ui;

import com.turboexam.config.Config;
import com.turboexam.db.Database;
import com.turboexam.service.OcrService;
import com.turboexam.service.OllamaService;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.Optional;

/** Ventana de ajustes: conexión a MySQL, Ollama, avisos y OCR. Se guarda en ~/.turboexam/config.properties. */
public final class AjustesDialog {
    private AjustesDialog() {}

    private static Label seccion(String texto) {
        Label l = new Label(texto);
        l.getStyleClass().add("h2");
        return l;
    }

    /** Devuelve true si el usuario ha guardado los cambios. */
    public static boolean mostrar() {
        Dialog<ButtonType> d = new Dialog<>();
        d.setTitle("Ajustes");
        d.setHeaderText("Conexiones y opciones de TurboExam");
        ButtonType guardar = new ButtonType("Guardar", ButtonBar.ButtonData.OK_DONE);
        d.getDialogPane().getButtonTypes().addAll(guardar, ButtonType.CANCEL);

        // ----- MySQL -----
        TextField host = new TextField(Config.get("db.host"));
        TextField user = new TextField(Config.get("db.user"));
        PasswordField pass = new PasswordField();
        pass.setText(Config.get("db.pass"));
        Label resMysql = new Label();
        resMysql.setWrapText(true);
        Button probarMysql = new Button("Probar conexión");
        probarMysql.setOnAction(e -> {
            try {
                Database.probar(host.getText().trim(), user.getText().trim(), pass.getText());
                resMysql.setText("✔ Conexión correcta");
            } catch (Exception ex) {
                resMysql.setText("✘ " + ex.getMessage());
            }
        });

        // ----- Ollama -----
        TextField ollama = new TextField(Config.get("ollama.url"));
        Label resOllama = new Label();
        resOllama.setWrapText(true);
        Button probarOllama = new Button("Probar Ollama");
        probarOllama.setOnAction(e -> {
            try {
                List<String> ms = new OllamaService().listarModelos(ollama.getText());
                resOllama.setText("✔ Ollama responde. Modelos: " + (ms.isEmpty() ? "ninguno instalado" : String.join(", ", ms)));
            } catch (Exception ex) {
                resOllama.setText("✘ " + ex.getMessage());
            }
        });

        // ----- Avisos -----
        Spinner<Integer> dias = new Spinner<>(1, 60, Config.getInt("aviso.dias", 7));
        dias.setPrefWidth(90);

        // ----- OCR -----
        CheckBox ocrAuto = new CheckBox("Usar OCR automáticamente en PDF escaneados");
        ocrAuto.setSelected(Config.getBool("ocr.auto"));
        TextField lang = new TextField(Config.get("ocr.lang"));
        TextField dir = new TextField(Config.get("ocr.dir"));
        Label resOcr = new Label(OcrService.datosDisponibles() ? "✔ Datos de idioma instalados" : "⚠ Faltan datos de idioma");
        resOcr.setWrapText(true);
        ProgressIndicator pi = new ProgressIndicator();
        pi.setVisible(false);
        pi.setPrefSize(22, 22);
        Button bajar = new Button("Descargar datos de idioma");
        bajar.setOnAction(e -> {
            String idiomas = lang.getText().trim();
            String carpeta = dir.getText().trim();
            bajar.setDisable(true);
            pi.setVisible(true);
            resOcr.setText("Descargando…");
            Thread t = new Thread(() -> {
                String msg;
                try {
                    new OcrService().descargarDatos(idiomas, carpeta,
                            m -> Platform.runLater(() -> resOcr.setText(m)));
                    msg = "✔ Datos de idioma instalados en " + carpeta;
                } catch (Exception ex) {
                    msg = "✘ " + ex.getMessage();
                }
                final String fin = msg;
                Platform.runLater(() -> {
                    resOcr.setText(fin);
                    bajar.setDisable(false);
                    pi.setVisible(false);
                });
            }, "turboexam-ocr-datos");
            t.setDaemon(true);
            t.start();
        });

        GridPane g = new GridPane();
        g.setHgap(10);
        g.setVgap(9);
        int r = 0;
        g.add(seccion("🗄  Base de datos MySQL"), 0, r++, 2, 1);
        g.add(new Label("Servidor:puerto"), 0, r);
        g.add(host, 1, r++);
        g.add(new Label("Usuario"), 0, r);
        g.add(user, 1, r++);
        g.add(new Label("Contraseña"), 0, r);
        g.add(pass, 1, r++);
        g.add(new HBox(10, probarMysql), 1, r++);
        g.add(resMysql, 0, r++, 2, 1);

        g.add(seccion("🤖  IA local (Ollama)"), 0, r++, 2, 1);
        g.add(new Label("URL de Ollama"), 0, r);
        g.add(ollama, 1, r++);
        g.add(probarOllama, 1, r++);
        g.add(resOllama, 0, r++, 2, 1);

        g.add(seccion("⏰  Avisos de exámenes"), 0, r++, 2, 1);
        g.add(new Label("Avisar con (días)"), 0, r);
        g.add(dias, 1, r++);

        g.add(seccion("🔍  OCR (PDF escaneados)"), 0, r++, 2, 1);
        g.add(ocrAuto, 0, r++, 2, 1);
        g.add(new Label("Idiomas (ej. spa+eng)"), 0, r);
        g.add(lang, 1, r++);
        g.add(new Label("Carpeta de datos"), 0, r);
        g.add(dir, 1, r++);
        HBox filaBajar = new HBox(10, bajar, pi);
        filaBajar.setAlignment(Pos.CENTER_LEFT);
        g.add(filaBajar, 1, r++);
        g.add(resOcr, 0, r++, 2, 1);
        for (TextField tf : new TextField[] {host, user, pass, ollama, lang, dir}) GridPane.setHgrow(tf, Priority.ALWAYS);

        VBox caja = new VBox(g);
        caja.setPadding(new Insets(8));
        ScrollPane sp = new ScrollPane(caja);
        sp.setFitToWidth(true);
        sp.setPrefViewportHeight(480);
        sp.setPrefViewportWidth(560);
        d.getDialogPane().setContent(sp);
        Ui.aplicarEstilo(d);

        Optional<ButtonType> res = d.showAndWait();
        if (res.isPresent() && res.get() == guardar) {
            try {
                Config.set("db.host", host.getText().trim());
                Config.set("db.user", user.getText().trim());
                Config.set("db.pass", pass.getText());
                Config.set("ollama.url", ollama.getText().trim());
                Config.set("aviso.dias", String.valueOf(dias.getValue()));
                Config.set("ocr.auto", String.valueOf(ocrAuto.isSelected()));
                Config.set("ocr.lang", lang.getText().trim());
                Config.set("ocr.dir", dir.getText().trim());
                Config.save();
                return true;
            } catch (Exception ex) {
                Ui.error(ex);
            }
        }
        return false;
    }
}
