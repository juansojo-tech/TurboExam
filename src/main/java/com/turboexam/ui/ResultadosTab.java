package com.turboexam.ui;

import com.turboexam.db.Repositorio;
import com.turboexam.model.Asignatura;
import com.turboexam.model.Resultado;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** Historial de resultados con filtro por asignatura, estadísticas y gráfica de evolución. */
public class ResultadosTab extends VBox {
    private static final DateTimeFormatter F = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final DateTimeFormatter F_CORTA = DateTimeFormatter.ofPattern("dd/MM");
    private static final Asignatura TODAS = new Asignatura(0, "Todas las asignaturas");

    private final ComboBox<Asignatura> filtro = new ComboBox<>();
    private final TableView<Resultado> tabla = new TableView<>();
    private final LineChart<String, Number> grafico;
    private final Label lblTests = new Label("0");
    private final Label lblMedia = new Label("–");
    private final Label lblMejor = new Label("–");
    private List<Resultado> todos = List.of();
    private boolean actualizando;

    public ResultadosTab() {
        super(14);
        setPadding(new Insets(18));

        Label t = new Label("📈  Resultados");
        t.getStyleClass().add("h2");
        filtro.setPrefWidth(260);
        filtro.setOnAction(e -> {
            if (!actualizando) aplicar();
        });
        Label lf = new Label("Filtrar por asignatura:");
        HBox barra = new HBox(10, lf, filtro);
        barra.setAlignment(Pos.CENTER_LEFT);

        HBox tiles = new HBox(14, tile("Tests realizados", lblTests), tile("Nota media", lblMedia), tile("Mejor nota", lblMejor));
        VBox cardTop = new VBox(10, t, barra, tiles);
        cardTop.getStyleClass().add("card");

        tabla.getColumns().add(columna("Asignatura", Resultado::asignatura));
        tabla.getColumns().add(columna("Test", Resultado::test));
        tabla.getColumns().add(columna("Fecha", r -> r.fecha().format(F)));
        tabla.getColumns().add(columna("Aciertos", r -> r.aciertos() + "/" + r.total()));
        tabla.getColumns().add(columna("Nota", r -> String.format("%.0f %%", r.porcentaje())));
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tabla.setPrefHeight(210);
        tabla.setPlaceholder(new Label("Todavía no hay tests realizados."));

        NumberAxis y = new NumberAxis(0, 100, 10);
        y.setLabel("% de aciertos");
        grafico = new LineChart<>(new CategoryAxis(), y);
        grafico.setAnimated(false);
        grafico.setTitle("Evolución por asignatura");
        VBox cardGraf = new VBox(grafico);
        cardGraf.getStyleClass().add("card");
        VBox.setVgrow(grafico, Priority.ALWAYS);
        VBox.setVgrow(cardGraf, Priority.ALWAYS);

        getChildren().addAll(cardTop, tabla, cardGraf);
        Estado.oyentes.add(this::refrescar);
    }

    private static VBox tile(String texto, Label valor) {
        valor.getStyleClass().add("stat-num");
        Label l = new Label(texto);
        l.getStyleClass().add("muted");
        VBox v = new VBox(2, valor, l);
        v.getStyleClass().add("stat");
        v.setMinWidth(170);
        return v;
    }

    private TableColumn<Resultado, String> columna(String t, Function<Resultado, String> f) {
        TableColumn<Resultado, String> c = new TableColumn<>(t);
        c.setCellValueFactory(d -> new ReadOnlyStringWrapper(f.apply(d.getValue())));
        return c;
    }

    public void refrescar() {
        todos = Repositorio.listResultados();
        String sel = filtro.getValue() == null ? TODAS.nombre() : filtro.getValue().nombre();
        actualizando = true;
        filtro.getItems().setAll(TODAS);
        filtro.getItems().addAll(Estado.asignaturas);
        Asignatura elegida = TODAS;
        for (Asignatura a : filtro.getItems()) {
            if (a.nombre().equals(sel)) elegida = a;
        }
        filtro.setValue(elegida);
        actualizando = false;
        aplicar();
    }

    private void aplicar() {
        Asignatura f = filtro.getValue();
        List<Resultado> rs = (f == null || f.id() == 0)
                ? todos
                : todos.stream().filter(r -> r.asignatura().equals(f.nombre())).toList();
        tabla.setItems(FXCollections.observableArrayList(rs));

        double suma = 0;
        double mejor = 0;
        for (Resultado r : rs) {
            suma += r.porcentaje();
            mejor = Math.max(mejor, r.porcentaje());
        }
        lblTests.setText(String.valueOf(rs.size()));
        lblMedia.setText(rs.isEmpty() ? "–" : String.format("%.0f %%", suma / rs.size()));
        lblMejor.setText(rs.isEmpty() ? "–" : String.format("%.0f %%", mejor));

        Map<String, XYChart.Series<String, Number>> series = new LinkedHashMap<>();
        Map<String, Integer> contador = new LinkedHashMap<>();
        for (Resultado r : rs) {
            XYChart.Series<String, Number> s = series.get(r.asignatura());
            if (s == null) {
                s = new XYChart.Series<>();
                s.setName(r.asignatura());
                series.put(r.asignatura(), s);
            }
            int n = contador.merge(r.asignatura(), 1, Integer::sum);
            s.getData().add(new XYChart.Data<>("(" + n + ") " + r.fecha().format(F_CORTA), r.porcentaje()));
        }
        grafico.getData().setAll(series.values());
    }
}
