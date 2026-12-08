package com.turboexam.service;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.turboexam.config.Config;
import com.turboexam.model.Pregunta;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Cliente de la API local de Ollama: lista de modelos, resúmenes y tests. */
public class OllamaService {
    private static final int TAM_BLOQUE = 6000;
    private static final int MAX_BLOQUES_RESUMEN = 8;

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    private static String normalizar(String url) {
        String u = url.trim();
        while (u.endsWith("/")) u = u.substring(0, u.length() - 1);
        return u.isEmpty() ? "http://localhost:11434" : u;
    }

    private static String base() {
        return normalizar(Config.get("ollama.url"));
    }

    /** Modelo elegido actualmente en la aplicación. */
    public static String modelo() {
        return Config.get("ollama.model").trim();
    }

    private HttpResponse<String> enviar(HttpRequest req) throws IOException, InterruptedException {
        try {
            return http.send(req, HttpResponse.BodyHandlers.ofString());
        } catch (java.net.ConnectException e) {
            throw new IOException("No se pudo conectar con Ollama. ¿Está en ejecución (ollama serve)?");
        }
    }

    /** Modelos instalados en Ollama (se excluyen los de embeddings, que no generan texto). */
    public List<String> listarModelos() throws IOException, InterruptedException {
        return listarModelos(base());
    }

    /** Igual que listarModelos(), pero contra una URL concreta (para probarla antes de guardarla). */
    public List<String> listarModelos(String urlBase) throws IOException, InterruptedException {
        HttpRequest req = HttpRequest.newBuilder(URI.create(normalizar(urlBase) + "/api/tags"))
                .timeout(Duration.ofSeconds(8)).GET().build();
        HttpResponse<String> resp = enviar(req);
        if (resp.statusCode() != 200) throw new IOException("Ollama respondió " + resp.statusCode() + " al pedir la lista de modelos.");
        List<String> out = new ArrayList<>();
        try {
            JsonArray arr = JsonParser.parseString(resp.body()).getAsJsonObject().getAsJsonArray("models");
            if (arr != null) {
                for (JsonElement el : arr) {
                    String nombre = el.getAsJsonObject().get("name").getAsString();
                    if (!nombre.toLowerCase().contains("embed")) out.add(nombre);
                }
            }
        } catch (JsonParseException | IllegalStateException | NullPointerException e) {
            throw new IOException("Respuesta de Ollama no válida al listar modelos.");
        }
        Collections.sort(out);
        return out;
    }

    private String generar(String prompt, boolean json) throws IOException, InterruptedException {
        JsonObject body = new JsonObject();
        body.addProperty("model", modelo());
        body.addProperty("prompt", prompt);
        body.addProperty("stream", false);
        body.addProperty("keep_alive", "30m");
        if (json) body.addProperty("format", "json");
        HttpRequest req = HttpRequest.newBuilder(URI.create(base() + "/api/generate"))
                .timeout(Duration.ofMinutes(10))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString())).build();
        HttpResponse<String> resp = enviar(req);
        if (resp.statusCode() != 200)
            throw new IOException("Ollama respondió " + resp.statusCode() + ": " + resp.body()
                    + "\n¿Has descargado el modelo «" + modelo() + "»? (ollama pull " + modelo() + ")");
        return JsonParser.parseString(resp.body()).getAsJsonObject().get("response").getAsString();
    }

    private List<String> dividir(String texto) {
        List<String> bloques = new ArrayList<>();
        for (int i = 0; i < texto.length(); i += TAM_BLOQUE)
            bloques.add(texto.substring(i, Math.min(texto.length(), i + TAM_BLOQUE)));
        return bloques;
    }

    public String resumir(String texto) throws IOException, InterruptedException {
        List<String> bloques = dividir(texto);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < Math.min(bloques.size(), MAX_BLOQUES_RESUMEN); i++) {
            String prompt = "Eres un asistente de estudio. Resume en español, de forma clara y estructurada, "
                    + "con ideas principales en viñetas y los conceptos clave en un apartado final, el siguiente "
                    + "fragmento de un temario. No inventes información.\n\nTEXTO:\n" + bloques.get(i);
            sb.append(generar(prompt, false).trim()).append("\n\n");
        }
        if (bloques.size() > MAX_BLOQUES_RESUMEN)
            sb.append("(Resumen limitado a los primeros ").append(MAX_BLOQUES_RESUMEN).append(" fragmentos del documento.)");
        return sb.toString().trim();
    }

    public List<Pregunta> generarTest(String texto, int numPreguntas) throws IOException, InterruptedException {
        String base = texto.length() > 9000 ? texto.substring(0, 9000) : texto;
        List<Pregunta> res = new ArrayList<>();
        // Los modelos pequeños a veces devuelven menos preguntas de las pedidas o un JSON roto:
        // se pide lo que falta hasta 4 veces, sin repetir enunciados.
        for (int intento = 0; intento < 4 && res.size() < numPreguntas; intento++) {
            int faltan = numPreguntas - res.size();
            String prompt = "Genera " + faltan + " preguntas tipo test en español basadas ÚNICAMENTE en el texto. "
                    + "Cada pregunta tiene exactamente 4 opciones y una sola correcta. Responde SOLO con JSON con este formato: "
                    + "{\"preguntas\":[{\"enunciado\":\"...\",\"opciones\":[\"...\",\"...\",\"...\",\"...\"],\"correcta\":\"A\"}]} "
                    + "donde \"correcta\" es A, B, C o D. Debes devolver " + faltan + " preguntas distintas dentro de la lista."
                    + "\n\nTEXTO:\n" + base;
            try {
                JsonArray arr = JsonParser.parseString(generar(prompt, true)).getAsJsonObject().getAsJsonArray("preguntas");
                for (JsonElement el : arr) {
                    if (res.size() >= numPreguntas) break;
                    JsonObject o = el.getAsJsonObject();
                    JsonArray ops = o.getAsJsonArray("opciones");
                    int idx = "ABCD".indexOf(o.get("correcta").getAsString().trim().toUpperCase().charAt(0));
                    if (ops.size() != 4 || idx < 0) continue;
                    String enunciado = o.get("enunciado").getAsString();
                    boolean repetida = false;
                    for (Pregunta q : res) if (q.enunciado().equalsIgnoreCase(enunciado)) repetida = true;
                    if (repetida) continue;
                    List<String> opciones = new ArrayList<>();
                    ops.forEach(x -> opciones.add(x.getAsString()));
                    res.add(new Pregunta(0, enunciado, opciones, idx));
                }
            } catch (JsonParseException | IllegalStateException | NullPointerException | StringIndexOutOfBoundsException e) {
                // respuesta mal formada: se vuelve a intentar
            }
        }
        if (res.isEmpty()) throw new IOException("El modelo no devolvió preguntas válidas. Inténtalo de nuevo.");
        return res;
    }
}
