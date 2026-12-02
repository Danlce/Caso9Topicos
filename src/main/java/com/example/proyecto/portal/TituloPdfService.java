package com.example.proyecto.portal;

import java.awt.Color;
import java.awt.color.ColorSpace;
import java.awt.color.ICC_Profile;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.Calendar;
import java.util.HexFormat;
import java.util.Set;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.common.PDMetadata;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.pdmodel.graphics.color.PDOutputIntent;
import org.apache.pdfbox.pdmodel.graphics.state.RenderingMode;
import org.apache.pdfbox.util.Matrix;
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.proyecto.entity.Titulo;
import com.example.proyecto.entity.TituloPdf;
import com.example.proyecto.firma.FirmaDigitalService;
import com.example.proyecto.repository.TituloPdfRepository;

/**
 * HU-EP08-01 – Genera el PDF oficial del título con su código QR y guarda la
 * huella SHA-256. El PDF se genera una sola vez y después se entrega el mismo
 * archivo, para que su huella siempre coincida con la guardada.
 */
@Service
public class TituloPdfService {

    /** Metadato del PDF donde viaja el código de verificación. */
    public static final String METADATO_CODIGO = "CodigoVerificacion";

    public static final Set<String> ESTADOS_EMITIBLES = Set.of("Firmado", "Emitido");

    private static final Color DORADO = new Color(163, 130, 79);
    private static final Color AZUL = new Color(0, 51, 102);
    /** Fuente TrueType incluida en PDFBox; se incrusta en el PDF (requisito de PDF/A). */
    private static final String FUENTE = "/org/apache/pdfbox/resources/ttf/LiberationSans-Regular.ttf";

    private final TituloPdfRepository tituloPdfRepository;
    private final QrService qrService;
    private final FirmaDigitalService firmaDigital;

    public TituloPdfService(TituloPdfRepository tituloPdfRepository, QrService qrService,
                            FirmaDigitalService firmaDigital) {
        this.tituloPdfRepository = tituloPdfRepository;
        this.qrService = qrService;
        this.firmaDigital = firmaDigital;
    }

    public static boolean esEmitible(Titulo titulo) {
        return titulo.getEstado() != null && ESTADOS_EMITIBLES.contains(titulo.getEstado());
    }

    /** Devuelve el PDF ya emitido o lo genera la primera vez. */
    @Transactional
    public TituloPdf obtener(Titulo titulo, String urlBase) {
        if (!esEmitible(titulo)) {
            throw new IllegalStateException(
                    "El PDF solo se emite para títulos en estado Firmado o Emitido (estado actual: " + titulo.getEstado() + ").");
        }
        return tituloPdfRepository.findById(titulo.getIdTitulo()).orElseGet(() -> {
            byte[] pdf = generar(titulo, urlBase);
            // HU-09-03: el PDF sale firmado digitalmente con el certificado del Rector.
            // La huella SHA-256 se calcula sobre el PDF ya firmado.
            if (firmaDigital.disponible()) {
                String rector = titulo.getRector() != null ? titulo.getRector().getNombre() : "Rector(a)";
                String universidad = titulo.getUniversidad() != null ? titulo.getUniversidad().getNombre() : "";
                pdf = firmaDigital.firmar(pdf, rector,
                        "Título universitario " + titulo.getCodigo_verificacion() + " firmado por el Rector(a)",
                        universidad);
            }
            TituloPdf registro = new TituloPdf();
            registro.setIdTitulo(titulo.getIdTitulo());
            registro.setArchivo(pdf);
            registro.setHashSha256(sha256(pdf));
            registro.setGeneradoEn(LocalDateTime.now());
            return tituloPdfRepository.save(registro);
        });
    }

    /** Si el título cambia o se vuelve a firmar, el PDF anterior deja de ser válido. */
    @Transactional
    public void invalidar(Integer idTitulo) {
        if (idTitulo != null && tituloPdfRepository.existsById(idTitulo)) {
            tituloPdfRepository.deleteById(idTitulo);
        }
    }

    public static String sha256(byte[] datos) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(datos));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    // ------------------------------------------------------------ diseño del PDF

    /** Vista previa sin firma ni registro, con la marca BORRADOR (revisión antes de firmar). */
    public byte[] borrador(Titulo titulo, String urlBase) {
        return generar(titulo, urlBase, true);
    }

    byte[] generar(Titulo t, String urlBase) {
        return generar(t, urlBase, false);
    }

    /**
     * PDF/A-2B: la fuente va incrustada (LiberationSans, incluida en PDFBox), con perfil
     * de color sRGB (OutputIntent) y metadatos XMP que declaran la conformidad.
     */
    private byte[] generar(Titulo t, String urlBase, boolean borrador) {
        String codigo = t.getCodigo_verificacion();
        String universidad = t.getUniversidad() != null ? t.getUniversidad().getNombre() : "";
        String graduado = t.getGraduado() != null ? t.getGraduado().getNombre() : "";
        String documento = t.getGraduado() != null ? t.getGraduado().getDocumento() : "";
        String urlQr = QrService.urlVerificacion(urlBase, codigo);

        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream salida = new ByteArrayOutputStream()) {
            PDFont fuente;
            try (InputStream ttf = TituloPdfService.class.getResourceAsStream(FUENTE)) {
                if (ttf == null) {
                    throw new IOException("No se encontró la fuente " + FUENTE);
                }
                fuente = PDType0Font.load(doc, ttf, true);
            }
            Texto normal = new Texto(fuente, false, false);
            Texto negrita = new Texto(fuente, true, false);
            Texto cursiva = new Texto(fuente, false, true);

            PDRectangle carta = new PDRectangle(PDRectangle.LETTER.getHeight(), PDRectangle.LETTER.getWidth()); // horizontal
            PDPage pagina = new PDPage(carta);
            doc.addPage(pagina);
            float ancho = carta.getWidth();
            float alto = carta.getHeight();

            try (PDPageContentStream cs = new PDPageContentStream(doc, pagina)) {
                // Marco doble
                cs.setStrokingColor(DORADO);
                cs.setLineWidth(4);
                cs.addRect(24, 24, ancho - 48, alto - 48);
                cs.stroke();
                cs.setLineWidth(1);
                cs.addRect(34, 34, ancho - 68, alto - 68);
                cs.stroke();

                if (borrador) {
                    marcaBorrador(cs, negrita, ancho, alto);
                }

                centrado(cs, negrita, 28, AZUL, mayus(universidad), ancho, alto - 100);
                centrado(cs, normal, 13, Color.DARK_GRAY, "En uso de las facultades que le confiere la ley, otorga a", ancho, alto - 150);
                centrado(cs, negrita, 32, Color.BLACK, graduado, ancho, alto - 205);
                centrado(cs, normal, 12, Color.DARK_GRAY, "Documento de identidad: " + documento, ancho, alto - 230);
                centrado(cs, normal, 13, Color.DARK_GRAY, "el título de", ancho, alto - 270);
                centrado(cs, negrita, 24, AZUL, t.getCarrera(), ancho, alto - 310);
                centrado(cs, cursiva, 13, Color.DARK_GRAY, "Fecha de emisión: " + t.getFecha_emision(), ancho, alto - 345);

                // Firma del Rector (imagen dibujada en el Sprint 6)
                float firmaX = 110;
                float lineaY = 130;
                if (t.getFirma() != null && t.getFirma().length > 0) {
                    try {
                        PDImageXObject firma = PDImageXObject.createFromByteArray(doc, t.getFirma(), "firma.png");
                        float escala = Math.min(200f / firma.getWidth(), 70f / firma.getHeight());
                        cs.drawImage(firma, firmaX + (220 - firma.getWidth() * escala) / 2, lineaY + 4,
                                firma.getWidth() * escala, firma.getHeight() * escala);
                    } catch (IOException | RuntimeException ignorada) {
                        // Si la imagen está dañada, el título se emite sin la imagen de la firma
                    }
                }
                cs.setStrokingColor(Color.DARK_GRAY);
                cs.setLineWidth(0.8f);
                cs.moveTo(firmaX, lineaY);
                cs.lineTo(firmaX + 220, lineaY);
                cs.stroke();
                String rector = t.getRector() != null ? t.getRector().getNombre() : "Rector(a)";
                texto(cs, negrita, 11, Color.BLACK, rector, firmaX + (220 - ancho(negrita, 11, rector)) / 2, lineaY - 15);
                texto(cs, normal, 10, Color.DARK_GRAY, "Rector(a)", firmaX + (220 - ancho(normal, 10, "Rector(a)")) / 2, lineaY - 28);
                if (firmaDigital.disponible() && !borrador) {
                    String leyenda = "Documento firmado digitalmente (certificado X.509)";
                    texto(cs, cursiva, 8, AZUL, leyenda, firmaX + (220 - ancho(cursiva, 8, leyenda)) / 2, lineaY - 41);
                }

                // Código QR y código de verificación
                float qrTam = 110;
                float qrX = ancho - 110 - qrTam;
                float qrY = 80;
                PDImageXObject qr = LosslessFactory.createFromImage(doc, qrService.generar(urlQr, 330));
                cs.drawImage(qr, qrX, qrY, qrTam, qrTam);
                String etiqueta = "Verifique este título escaneando el código";
                texto(cs, normal, 8, Color.DARK_GRAY, etiqueta, qrX + (qrTam - ancho(normal, 8, etiqueta)) / 2, qrY - 12);

                texto(cs, normal, 9, Color.DARK_GRAY, "Código de verificación: " + codigo, 50, 50);
                texto(cs, normal, 8, Color.GRAY, urlQr, 50, 38);
            }

            Calendar creado = Calendar.getInstance();
            creado.set(Calendar.MILLISECOND, 0);
            String titulo = (borrador ? "BORRADOR - " : "") + "Título - " + graduado;
            String asunto = "Título universitario emitido por el Sistema Digital de Títulos";
            PDDocumentInformation info = doc.getDocumentInformation();
            info.setTitle(titulo);
            info.setAuthor(universidad);
            info.setSubject(asunto);
            info.setCustomMetadataValue(METADATO_CODIGO, codigo);
            info.setCreationDate(creado);
            info.setModificationDate(creado);
            pdfA(doc, titulo, universidad, asunto, creado);

            doc.save(salida);
            return salida.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo generar el PDF del título", e);
        }
    }

    /** Declaración PDF/A-2B: perfil sRGB como OutputIntent y metadatos XMP iguales al diccionario Info. */
    private static void pdfA(PDDocument doc, String titulo, String autor, String asunto, Calendar fecha)
            throws IOException {
        byte[] icc = ICC_Profile.getInstance(ColorSpace.CS_sRGB).getData();
        PDOutputIntent intent = new PDOutputIntent(doc, new ByteArrayInputStream(icc));
        intent.setInfo("sRGB IEC61966-2.1");
        intent.setOutputCondition("sRGB IEC61966-2.1");
        intent.setOutputConditionIdentifier("sRGB IEC61966-2.1");
        intent.setRegistryName("http://www.color.org");
        doc.getDocumentCatalog().addOutputIntent(intent);

        String f = DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(
                fecha.toInstant().atZone(fecha.getTimeZone().toZoneId()).toOffsetDateTime());
        String xmp = "<?xpacket begin=\"﻿\" id=\"W5M0MpCehiHzreSzNTczkc9d\"?>\n"
                + "<x:xmpmeta xmlns:x=\"adobe:ns:meta/\">\n"
                + "<rdf:RDF xmlns:rdf=\"http://www.w3.org/1999/02/22-rdf-syntax-ns#\">\n"
                + "<rdf:Description rdf:about=\"\" xmlns:pdfaid=\"http://www.aiim.org/pdfa/ns/id/\">"
                + "<pdfaid:part>2</pdfaid:part><pdfaid:conformance>B</pdfaid:conformance></rdf:Description>\n"
                + "<rdf:Description rdf:about=\"\" xmlns:dc=\"http://purl.org/dc/elements/1.1/\">"
                + "<dc:title><rdf:Alt><rdf:li xml:lang=\"x-default\">" + xml(titulo) + "</rdf:li></rdf:Alt></dc:title>"
                + "<dc:creator><rdf:Seq><rdf:li>" + xml(autor) + "</rdf:li></rdf:Seq></dc:creator>"
                + "<dc:description><rdf:Alt><rdf:li xml:lang=\"x-default\">" + xml(asunto) + "</rdf:li></rdf:Alt></dc:description>"
                + "</rdf:Description>\n"
                + "<rdf:Description rdf:about=\"\" xmlns:xmp=\"http://ns.adobe.com/xap/1.0/\">"
                + "<xmp:CreateDate>" + f + "</xmp:CreateDate><xmp:ModifyDate>" + f + "</xmp:ModifyDate>"
                + "</rdf:Description>\n"
                + "</rdf:RDF>\n</x:xmpmeta>\n<?xpacket end=\"w\"?>";
        PDMetadata metadata = new PDMetadata(doc);
        metadata.importXMPMetadata(xmp.getBytes(StandardCharsets.UTF_8));
        doc.getDocumentCatalog().setMetadata(metadata);
    }

    private static String xml(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    private static void marcaBorrador(PDPageContentStream cs, Texto t, float ancho, float alto) throws IOException {
        String marca = "BORRADOR - PENDIENTE DE FIRMA";
        cs.saveGraphicsState();
        cs.beginText();
        cs.setFont(t.fuente(), 46);
        cs.setNonStrokingColor(new Color(225, 205, 205));
        cs.setTextMatrix(Matrix.getRotateInstance(Math.toRadians(25), ancho / 2 - 330, alto / 2 - 150));
        cs.showText(marca);
        cs.endText();
        cs.restoreGraphicsState();
    }

    /** Estilo de texto con una sola fuente incrustada: la negrita se simula con trazo y la cursiva con inclinación. */
    private record Texto(PDFont fuente, boolean negrita, boolean cursiva) {}

    private static void centrado(PDPageContentStream cs, Texto f, float tam, Color c, String s,
                                 float anchoPagina, float y) throws IOException {
        String limpio = seguro(f.fuente(), s);
        float tamFinal = tam;
        while (ancho(f, tamFinal, limpio) > anchoPagina - 120 && tamFinal > 10) {
            tamFinal -= 1; // nombres largos: se reduce la letra para que quepan
        }
        texto(cs, f, tamFinal, c, limpio, (anchoPagina - ancho(f, tamFinal, limpio)) / 2, y);
    }

    private static void texto(PDPageContentStream cs, Texto f, float tam, Color c, String s, float x, float y)
            throws IOException {
        cs.saveGraphicsState();
        cs.beginText();
        cs.setFont(f.fuente(), tam);
        cs.setNonStrokingColor(c);
        if (f.negrita()) {
            cs.setStrokingColor(c);
            cs.setLineWidth(tam / 35f);
            cs.setRenderingMode(RenderingMode.FILL_STROKE);
        }
        if (f.cursiva()) {
            cs.setTextMatrix(new Matrix(1, 0, 0.2f, 1, x, y));
        } else {
            cs.newLineAtOffset(x, y);
        }
        cs.showText(seguro(f.fuente(), s));
        cs.endText();
        cs.restoreGraphicsState();
    }

    private static float ancho(Texto f, float tam, String s) {
        try {
            return f.fuente().getStringWidth(seguro(f.fuente(), s)) / 1000 * tam;
        } catch (IOException e) {
            return 0;
        }
    }

    /** Los caracteres que la fuente no tiene se reemplazan por '?'. */
    private static String seguro(PDFont f, String s) {
        if (s == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        s.codePoints().forEach(cp -> {
            String ch = new String(Character.toChars(cp));
            try {
                f.encode(ch);
                sb.append(ch);
            } catch (IOException | IllegalArgumentException e) {
                sb.append('?');
            }
        });
        return sb.toString();
    }

    private static String mayus(String s) {
        return s == null ? "" : s.toUpperCase(java.util.Locale.forLanguageTag("es"));
    }
}
