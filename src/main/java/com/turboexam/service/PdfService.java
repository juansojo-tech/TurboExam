package com.turboexam.service;

import com.turboexam.config.Config;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;

import java.io.File;
import java.io.IOException;
import java.util.function.Consumer;

/** Extracción de texto de PDF con Apache PDFBox; si el PDF es un escaneo, recurre al OCR. */
public class PdfService {
    private static final int MIN_CARACTERES = 40;

    /** Texto extraído y si se ha necesitado OCR para obtenerlo. */
    public record Texto(String texto, boolean ocr) {}

    private final OcrService ocr = new OcrService();

    public Texto extraerTexto(File pdf, Consumer<String> progreso) throws IOException {
        try (PDDocument doc = Loader.loadPDF(pdf)) {
            String t = new PDFTextStripper().getText(doc).replaceAll("[ \\t]+", " ").trim();
            if (t.length() >= MIN_CARACTERES) return new Texto(t, false);

            if (!Config.getBool("ocr.auto"))
                throw new IOException("El PDF no contiene texto (parece un escaneo) y el OCR está desactivado.\nActívalo en la pestaña Documentos o en ⚙ Ajustes.");
            if (!OcrService.datosDisponibles())
                throw new IOException("El PDF parece un escaneo y faltan los datos de idioma del OCR.\nAbre ⚙ Ajustes y pulsa «Descargar datos de idioma».");

            progreso.accept("PDF escaneado: aplicando OCR…");
            String r = ocr.reconocerPdf(doc, progreso).trim();
            if (r.length() < 20) throw new IOException("El OCR no ha podido reconocer texto en este PDF.");
            return new Texto(r, true);
        }
    }
}
