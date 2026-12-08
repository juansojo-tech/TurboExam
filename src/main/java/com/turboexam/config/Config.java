package com.turboexam.config;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

/**
 * Configuración persistente en ~/.turboexam/config.properties.
 * Valores por defecto: variables de entorno (compatibilidad con la versión 1) o valores fijos.
 */
public final class Config {
    private static final Path DIR = Paths.get(System.getProperty("user.home"), ".turboexam");
    private static final Path FILE = DIR.resolve("config.properties");
    private static final Properties PROPS = new Properties();
    private static final Map<String, String> DEF = new HashMap<>();

    static {
        DEF.put("db.host", env("TURBOEXAM_DB_HOST", "localhost:3306"));
        DEF.put("db.user", env("TURBOEXAM_DB_USER", "root"));
        DEF.put("db.pass", env("TURBOEXAM_DB_PASS", ""));
        DEF.put("ollama.url", baseOllama(env("OLLAMA_URL", "http://localhost:11434")));
        DEF.put("ollama.model", env("OLLAMA_MODEL", "llama3.2"));
        DEF.put("aviso.dias", "7");
        DEF.put("ocr.auto", "true");
        DEF.put("ocr.lang", "spa+eng");
        DEF.put("ocr.dir", DIR.resolve("tessdata").toString());
        DEF.put("tema", "claro");
        cargar();
    }

    private Config() {}

    private static String env(String clave, String def) {
        String v = System.getenv(clave);
        return v == null || v.isBlank() ? def : v;
    }

    private static String baseOllama(String url) {
        String u = url.trim();
        if (u.endsWith("/api/generate")) u = u.substring(0, u.length() - "/api/generate".length());
        while (u.endsWith("/")) u = u.substring(0, u.length() - 1);
        return u;
    }

    private static void cargar() {
        if (!Files.isRegularFile(FILE)) return;
        try (InputStream in = Files.newInputStream(FILE)) {
            PROPS.load(in);
        } catch (IOException e) {
            // si el archivo está dañado se usan los valores por defecto
        }
    }

    public static String get(String clave) {
        String v = PROPS.getProperty(clave);
        return v != null ? v : DEF.getOrDefault(clave, "");
    }

    public static int getInt(String clave, int def) {
        try {
            return Integer.parseInt(get(clave).trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    public static boolean getBool(String clave) {
        return Boolean.parseBoolean(get(clave).trim());
    }

    public static void set(String clave, String valor) {
        PROPS.setProperty(clave, valor == null ? "" : valor);
    }

    public static synchronized void save() {
        try {
            Files.createDirectories(DIR);
            try (OutputStream out = Files.newOutputStream(FILE)) {
                PROPS.store(out, "TurboExam");
            }
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo guardar la configuración: " + e.getMessage(), e);
        }
    }
}
