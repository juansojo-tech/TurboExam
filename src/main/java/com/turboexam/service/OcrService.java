package com.turboexam.service;

import com.turboexam.config.Config;
import net.sourceforge.tess4j.Tesseract;
import net.sourceforge.tess4j.TesseractException;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.function.Consumer;

/** OCR de PDF escaneados: PDFBox convierte cada página en imagen y Tesseract (Tess4J) lee el texto. */
public class OcrService {
    private static final int MAX_PAGINAS = 80;
    private static final float DPI = 200f;
    private static final String URL_DATOS = "https://raw.githubusercontent.com/tesseract-ocr/tessdata_fast/main/";

    /** true si existen los archivos .traineddata de todos los idiomas configurados. */
    public static boolean datosDisponibles() {
        File dir = new File(Config.get("ocr.dir"));
        for (String l : Config.get("ocr.lang").split("\\+")) {
            String idioma = l.trim();
            if (idioma.isEmpty() || !new File(dir, idioma + ".traineddata").isFile()) return false;
        }
        return true;
    }

    public String reconocerPdf(PDDocument doc, Consumer<String> progreso) throws IOException {
        int paginas = Math.min(doc.getNumberOfPages(), MAX_PAGINAS);
        StringBuilder sb = new StringBuilder();
        try {
            Tesseract t = new Tesseract();
            t.setDatapath(Config.get("ocr.dir"));
            t.setLanguage(Config.get("ocr.lang"));
            PDFRenderer renderer = new PDFRenderer(doc);
            for (int i = 0; i < paginas; i++) {
                progreso.accept("OCR: página " + (i + 1) + " de " + paginas + "…");
                BufferedImage img = renderer.renderImageWithDPI(i, DPI);
                sb.append(t.doOCR(img)).append("\n\n");
            }
        } catch (TesseractException e) {
            throw new IOException("Error del OCR: " + e.getMessage(), e);
        } catch (LinkageError e) {
            throw new IOException("No se pudo cargar el motor OCR. En Windows hace falta instalar «Microsoft Visual C++ Redistributable 2015-2022» (x64).", e);
        }
        if (doc.getNumberOfPages() > MAX_PAGINAS) {
            sb.append("(OCR limitado a las primeras ").append(MAX_PAGINAS).append(" páginas.)");
        }
        return sb.toString();
    }

    /** Descarga los datos de idioma (tessdata_fast) a la carpeta indicada. Necesita conexión a Internet. */
    public void descargarDatos(String idiomas, String carpeta, Consumer<String> progreso) throws IOException, InterruptedException {
        Path dir = Paths.get(carpeta);
        Files.createDirectories(dir);
        HttpClient http = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.ALWAYS)
                .connectTimeout(Duration.ofSeconds(15)).build();
        for (String l : idiomas.split("\\+")) {
            String idioma = l.trim();
            if (idioma.isEmpty()) continue;
            if (!idioma.matches("[A-Za-z_]+")) throw new IOException("Código de idioma no válido: " + idioma);
            progreso.accept("Descargando «" + idioma + "»…");
            Path tmp = dir.resolve(idioma + ".traineddata.part");
            HttpRequest rq = HttpRequest.newBuilder(URI.create(URL_DATOS + idioma + ".traineddata"))
                    .timeout(Duration.ofMinutes(3)).GET().build();
            HttpResponse<Path> r;
            try {
                r = http.send(rq, HttpResponse.BodyHandlers.ofFile(tmp));
            } catch (IOException e) {
                Files.deleteIfExists(tmp);
                throw new IOException("No se pudo descargar «" + idioma + "». ¿Hay conexión a Internet? (" + e.getMessage() + ")", e);
            }
            if (r.statusCode() != 200) {
                Files.deleteIfExists(tmp);
                throw new IOException("La descarga de «" + idioma + "» falló (código " + r.statusCode() + ").");
            }
            Files.move(tmp, dir.resolve(idioma + ".traineddata"), StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
