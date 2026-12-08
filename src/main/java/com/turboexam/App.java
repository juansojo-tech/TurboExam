package com.turboexam;

import com.turboexam.config.Config;
import com.turboexam.db.Database;
import com.turboexam.db.Repositorio;
import com.turboexam.model.Examen;
import com.turboexam.ui.AjustesDialog;
import com.turboexam.ui.DocumentosTab;
import com.turboexam.ui.Estado;
import com.turboexam.ui.ExamenesTab;
import com.turboexam.ui.ResultadosTab;
import com.turboexam.ui.TestTab;
import com.turboexam.ui.Ui;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.image.Image;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.io.InputStream;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

public class App extends Application {
    private final StackPane contenido = new StackPane();
    private final HBox banner = new HBox(10);
    private final Label bannerTexto = new Label();
    private final Button btnTema = new Button();
    private Scene scene;
    private boolean bannerCerrado;

    @Override
    public void start(Stage stage) {
        if (!conectarBD()) {
            Platform.exit();
            return;
        }

        ExamenesTab examenes = new ExamenesTab();
        DocumentosTab documentos = new DocumentosTab();
        TestTab tests = new TestTab();
        ResultadosTab resultados = new ResultadosTab();
        List<Node> vistas = List.of(examenes, documentos, tests, resultados);
        String[] nombres = {"📅  Exámenes", "📄  Documentos", "📝  Tests", "📈  Resultados"};

        // ----- Menú lateral -----
        VBox menu = new VBox(6);
        menu.getStyleClass().add("sidebar");
        menu.setPrefWidth(210);
        ToggleGroup grupo = new ToggleGroup();
        for (int i = 0; i < vistas.size(); i++) {
            final int idx = i;
            ToggleButton tb = new ToggleButton(nombres[i]);
            tb.setToggleGroup(grupo);
            tb.getStyleClass().add("nav-btn");
            tb.setMaxWidth(Double.MAX_VALUE);
            tb.setOnAction(e -> {
                tb.setSelected(true);
                mostrar(vistas, idx);
            });
            menu.getChildren().add(tb);
            contenido.getChildren().add(vistas.get(i));
            if (i == 0) tb.setSelected(true);
        }
        mostrar(vistas, 0);
        Region relleno = new Region();
        VBox.setVgrow(relleno, Priority.ALWAYS);
        Label version = new Label("TurboExam 2.0");
        version.getStyleClass().add("muted");
        menu.getChildren().addAll(relleno, version);

        // ----- Cabecera -----
        Label t = new Label("🎓  TurboExam");
        t.getStyleClass().add("h1");
        Label sub = new Label("Organiza tus exámenes y prepárate con IA local");
        sub.getStyleClass().add("sub");
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        btnTema.getStyleClass().add("btn-ghost");
        btnTema.setOnAction(e -> {
            Config.set("tema", esOscuro() ? "claro" : "oscuro");
            Config.save();
            aplicarTema();
        });
        Button btnAjustes = new Button("⚙  Ajustes");
        btnAjustes.getStyleClass().add("btn-ghost");
        btnAjustes.setOnAction(e -> {
            if (AjustesDialog.mostrar()) {
                try {
                    Database.init();
                    Estado.notificarCambio();
                } catch (Exception ex) {
                    Ui.error(ex);
                }
            }
        });
        HBox header = new HBox(12, new VBox(2, t, sub), sp, btnTema, btnAjustes);
        header.getStyleClass().add("header");
        header.setAlignment(Pos.CENTER_LEFT);

        // ----- Banner de avisos -----
        bannerTexto.setWrapText(true);
        HBox.setHgrow(bannerTexto, Priority.ALWAYS);
        Button cerrar = new Button("✕");
        cerrar.getStyleClass().add("btn-flat");
        cerrar.setOnAction(e -> {
            bannerCerrado = true;
            actualizarBanner();
        });
        banner.getChildren().addAll(bannerTexto, cerrar);
        banner.getStyleClass().add("banner");
        banner.setAlignment(Pos.CENTER_LEFT);
        banner.setVisible(false);
        banner.setManaged(false);

        BorderPane raiz = new BorderPane();
        raiz.setTop(new VBox(header, banner));
        raiz.setLeft(menu);
        raiz.setCenter(contenido);

        scene = new Scene(raiz, 1220, 780);
        scene.getStylesheets().add(Ui.css());
        aplicarTema();

        Estado.oyentes.add(this::actualizarBanner);
        Estado.notificarCambio();

        stage.setTitle("TurboExam");
        InputStream icono = App.class.getResourceAsStream("/icon.png");
        if (icono != null) stage.getIcons().add(new Image(icono));
        stage.setMinWidth(1020);
        stage.setMinHeight(680);
        stage.setScene(scene);
        stage.show();

        // Revisa los avisos cada 30 minutos por si la aplicación queda abierta varios días
        Timeline reloj = new Timeline(new KeyFrame(Duration.minutes(30), e -> actualizarBanner()));
        reloj.setCycleCount(Animation.INDEFINITE);
        reloj.play();

        Platform.runLater(this::avisoInicial);
    }

    /** Intenta conectar con MySQL; si falla, deja corregir los datos en Ajustes y reintenta. */
    private boolean conectarBD() {
        while (true) {
            try {
                Database.init();
                return true;
            } catch (Exception e) {
                Ui.error(new Exception("No se pudo conectar con MySQL:\n" + e.getMessage()
                        + "\n\nA continuación se abrirán los ajustes para revisar usuario, contraseña y servidor."));
                if (!AjustesDialog.mostrar()) return false;
            }
        }
    }

    private static void mostrar(List<Node> vistas, int idx) {
        for (int i = 0; i < vistas.size(); i++) {
            vistas.get(i).setVisible(i == idx);
            vistas.get(i).setManaged(i == idx);
        }
    }

    private static boolean esOscuro() {
        return "oscuro".equals(Config.get("tema"));
    }

    private void aplicarTema() {
        var clases = scene.getRoot().getStyleClass();
        clases.remove("dark");
        if (esOscuro()) clases.add("dark");
        btnTema.setText(esOscuro() ? "☀  Modo claro" : "🌙  Modo oscuro");
    }

    private static List<Examen> proximos() {
        int umbral = Config.getInt("aviso.dias", 7);
        return Repositorio.listExamenes().stream().filter(x -> x.proximo(umbral)).toList();
    }

    /** Muestra u oculta la franja amarilla con los exámenes que están cerca. */
    private void actualizarBanner() {
        List<Examen> prox;
        try {
            prox = proximos();
        } catch (Exception e) {
            return;
        }
        boolean ver = !prox.isEmpty() && !bannerCerrado;
        if (!prox.isEmpty()) {
            String detalle = prox.stream().limit(3)
                    .map(x -> x.asignatura() + " (" + x.cuentaAtras() + ")")
                    .collect(Collectors.joining("  ·  "));
            bannerTexto.setText("⏰  " + prox.size() + (prox.size() == 1 ? " examen próximo: " : " exámenes próximos: ") + detalle
                    + (prox.size() > 3 ? "  ·  …" : ""));
        }
        banner.setVisible(ver);
        banner.setManaged(ver);
    }

    private void avisoInicial() {
        List<Examen> prox;
        try {
            prox = proximos();
        } catch (Exception e) {
            return;
        }
        if (prox.isEmpty()) return;
        StringBuilder sb = new StringBuilder();
        for (Examen x : prox) {
            sb.append("• ").append(x.asignatura()).append(" — ")
                    .append(x.fecha().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")))
                    .append("  (").append(x.cuentaAtras()).append(")\n");
        }
        Alert a = new Alert(Alert.AlertType.WARNING, sb.toString().trim());
        a.setTitle("Exámenes próximos");
        a.setHeaderText("⏰ Tienes exámenes en los próximos " + Config.getInt("aviso.dias", 7) + " días");
        Ui.aplicarEstilo(a);
        a.showAndWait();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
