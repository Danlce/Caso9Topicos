package com.example.proyecto.portal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Base64;

import javax.imageio.ImageIO;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;

import com.example.proyecto.entity.Titulo;
import com.example.proyecto.portal.ResultadoVerificacion.Tipo;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.HybridBinarizer;

/** HU-EP07-02 / HU-EP08-01 / QA-S08: portal público, QR y verificación por PDF. */
class PortalPublicoTest extends PruebaPortalBase {

    // ------------------------------------------------------------ por código

    @Test
    @DisplayName("El portal abre sin iniciar sesión")
    void portalSinSesion() throws Exception {
        mvc.perform(get("/verificar")).andExpect(status().isOk()).andExpect(view().name("verificar"));
    }

    @Test
    @DisplayName("Código de un título firmado: válido, con datos mínimos y sin el documento de identidad")
    void codigoValido() throws Exception {
        mvc.perform(get("/api/publico/titulos/" + firmado.getCodigo_verificacion().toLowerCase()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultado").value("VALIDO"))
                .andExpect(jsonPath("$.graduado").value("Cristina Jordán"))
                .andExpect(jsonPath("$.universidad").value("Universidad Tecnológica de Panamá"))
                .andExpect(jsonPath("$.firmadoPorRector").value(true))
                .andExpect(jsonPath("$.documento").doesNotExist())
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString(DOCUMENTO))));
    }

    @Test
    @DisplayName("Título pendiente o anulado: no válido")
    void codigoNoValido() throws Exception {
        mvc.perform(get("/api/publico/titulos/" + pendiente.getCodigo_verificacion()))
                .andExpect(jsonPath("$.resultado").value("NO_VALIDO"));
        mvc.perform(get("/api/publico/titulos/" + anulado.getCodigo_verificacion()))
                .andExpect(jsonPath("$.resultado").value("NO_VALIDO"))
                .andExpect(jsonPath("$.mensaje").value(org.hamcrest.Matchers.containsString("anulado")));
    }

    @Test
    @DisplayName("Código inexistente o con caracteres no permitidos: no encontrado")
    void codigoInexistente() throws Exception {
        mvc.perform(get("/api/publico/titulos/00000000000000000000000000000000"))
                .andExpect(jsonPath("$.resultado").value("NO_ENCONTRADO"))
                .andExpect(jsonPath("$.graduado").doesNotExist());
        mvc.perform(get("/verificar").param("codigo", "x' OR '1'='1"))
                .andExpect(status().isOk());
        assertThat(resultado(mvc.perform(get("/verificar").param("codigo", "x' OR '1'='1")).andReturn()).resultado())
                .isEqualTo(Tipo.NO_ENCONTRADO);
    }

    @Test
    @DisplayName("El QR del título apunta a la página pública de verificación")
    void qrApuntaAlPortal() throws Exception {
        byte[] png = mvc.perform(get("/verificar/" + firmado.getCodigo_verificacion() + "/qr.png"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andReturn().getResponse().getContentAsByteArray();
        var img = ImageIO.read(new ByteArrayInputStream(png));
        String texto = new MultiFormatReader().decode(
                new BinaryBitmap(new HybridBinarizer(new BufferedImageLuminanceSource(img)))).getText();
        assertThat(texto).isEqualTo("https://titulos.ejemplo.test/verificar/" + firmado.getCodigo_verificacion());

        mvc.perform(get("/verificar/00000000000000000000000000000000/qr.png")).andExpect(status().isNotFound());
    }

    // ------------------------------------------------------------ PDF

    @Test
    @DisplayName("PDF oficial: se emite una sola vez con QR, código y huella SHA-256")
    void pdfOficial() throws Exception {
        MvcResult r = mvc.perform(get("/titulos/" + firmado.getIdTitulo() + "/pdf").session(sesion(admin)))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andReturn();
        byte[] pdf = r.getResponse().getContentAsByteArray();
        assertThat(new String(pdf, 0, 5)).isEqualTo("%PDF-");
        assertThat(r.getResponse().getHeader("X-Huella-SHA256")).isEqualTo(TituloPdfService.sha256(pdf));

        try (PDDocument doc = Loader.loadPDF(pdf)) {
            String texto = new PDFTextStripper().getText(doc);
            assertThat(texto).contains("Cristina Jordán", "Ingeniería de Software", firmado.getCodigo_verificacion());
            assertThat(doc.getDocumentInformation().getCustomMetadataValue(TituloPdfService.METADATO_CODIGO))
                    .isEqualTo(firmado.getCodigo_verificacion());
        }

        // La segunda descarga entrega exactamente el mismo archivo
        byte[] otraVez = mvc.perform(get("/titulos/" + firmado.getIdTitulo() + "/pdf").session(sesion(rector)))
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(otraVez).isEqualTo(pdf);
    }

    @Test
    @DisplayName("PDF: no se emite para títulos pendientes ni sin iniciar sesión")
    void pdfRestringido() throws Exception {
        mvc.perform(get("/titulos/" + pendiente.getIdTitulo() + "/pdf").session(sesion(admin)))
                .andExpect(status().isConflict());
        mvc.perform(get("/titulos/" + firmado.getIdTitulo() + "/pdf"))
                .andExpect(redirectedUrl("/"));
        assertThat(tituloPdfRepository.count()).isZero();
    }

    @Test
    @DisplayName("Verificar subiendo el PDF original: documento auténtico")
    void pdfIntegro() throws Exception {
        byte[] pdf = descargarPdf(firmado);
        ResultadoVerificacion r = verificarPdf(pdf);
        assertThat(r.resultado()).isEqualTo(Tipo.VALIDO);
        assertThat(r.mensaje()).contains("auténtico");
    }

    @Test
    @DisplayName("Verificar un PDF modificado: documento alterado, con los datos oficiales para comparar")
    void pdfAlterado() throws Exception {
        byte[] original = descargarPdf(firmado);
        byte[] falso = modificar(original, false);

        ResultadoVerificacion r = verificarPdf(falso);
        assertThat(r.resultado()).isEqualTo(Tipo.ALTERADO);
        assertThat(r.graduado()).isEqualTo("Cristina Jordán");
        assertThat(r.carrera()).isEqualTo("Ingeniería de Software");
    }

    @Test
    @DisplayName("PDF modificado al que además le borraron los metadatos: se detecta por el texto")
    void pdfAlteradoSinMetadatos() throws Exception {
        byte[] falso = modificar(descargarPdf(firmado), true);
        assertThat(verificarPdf(falso).resultado()).isEqualTo(Tipo.ALTERADO);
    }

    @Test
    @DisplayName("PDF ajeno al sistema o archivo que no es PDF: no reconocido")
    void pdfNoReconocido() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (PDDocument doc = new PDDocument()) {
            doc.addPage(new PDPage());
            doc.save(out);
        }
        assertThat(verificarPdf(out.toByteArray()).resultado()).isEqualTo(Tipo.NO_RECONOCIDO);
        ResultadoVerificacion noPdf = verificarPdf("esto no es un pdf".getBytes());
        assertThat(noPdf.resultado()).isEqualTo(Tipo.NO_RECONOCIDO);
        assertThat(noPdf.mensaje()).contains("no es un PDF");
    }

    @Test
    @DisplayName("Un título firmado no se modifica (invalidaría la firma): solo se puede anular")
    void firmadoSoloSeAnula() throws Exception {
        byte[] emitido = descargarPdf(firmado);

        mvc.perform(post("/titulos/editar").session(sesion(secretario))
                        .param("idTitulo", firmado.getIdTitulo().toString())
                        .param("idGraduado", cristina.getIdGraduado().toString())
                        .param("idUniversidad", utp.getIdUniversidad().toString())
                        .param("carrera", "Otra Carrera")
                        .param("fecha_emision", "2025-12-21")
                        .param("estado", "Pendiente"))
                .andExpect(redirectedUrl("/titulos"))
                .andExpect(flash().attributeExists("error"));
        Titulo sinCambios = tituloRepository.findById(firmado.getIdTitulo()).orElseThrow();
        assertThat(sinCambios.getEstado()).isEqualTo("Firmado");
        assertThat(sinCambios.getCarrera()).isEqualTo("Ingeniería de Software");
        assertThat(verificarPdf(emitido).resultado()).isEqualTo(Tipo.VALIDO);

        mvc.perform(post("/titulos/editar").session(sesion(secretario))
                        .param("idTitulo", firmado.getIdTitulo().toString())
                        .param("idGraduado", cristina.getIdGraduado().toString())
                        .param("idUniversidad", utp.getIdUniversidad().toString())
                        .param("carrera", "Ingeniería de Software")
                        .param("fecha_emision", "2025-12-20")
                        .param("estado", "Anulado"))
                .andExpect(flash().attributeExists("mensaje"));
        mvc.perform(get("/api/publico/titulos/" + firmado.getCodigo_verificacion()))
                .andExpect(jsonPath("$.resultado").value("NO_VALIDO"));
    }

    @Test
    @DisplayName("Firma: solo el Rector firma; el título pasa a Firmado y queda registrado quién firmó")
    void firmaDelRector() throws Exception {
        String firma = "data:image/png;base64," + Base64.getEncoder().encodeToString(firmaPng());

        mvc.perform(post("/titulos/firmar").session(sesion(admin))
                        .param("idTitulo", pendiente.getIdTitulo().toString()).param("firmaBase64", firma))
                .andExpect(status().isForbidden());

        mvc.perform(post("/titulos/firmar").session(sesion(rector))
                        .param("idTitulo", pendiente.getIdTitulo().toString()).param("firmaBase64", firma))
                .andExpect(redirectedUrl("/titulos"));

        Titulo t = tituloRepository.findById(pendiente.getIdTitulo()).orElseThrow();
        assertThat(t.getEstado()).isEqualTo("Firmado");
        assertThat(t.getRector().getidUsuario()).isEqualTo(rector.getidUsuario());
        mvc.perform(get("/api/publico/titulos/" + t.getCodigo_verificacion()))
                .andExpect(jsonPath("$.resultado").value("VALIDO"));
    }

    // ------------------------------------------------------------ utilidades

    private byte[] descargarPdf(Titulo t) throws Exception {
        return mvc.perform(get("/titulos/" + t.getIdTitulo() + "/pdf").session(sesion(admin)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
    }

    private ResultadoVerificacion verificarPdf(byte[] pdf) throws Exception {
        MockMultipartFile archivo = new MockMultipartFile("archivo", "titulo.pdf", "application/pdf", pdf);
        return resultado(mvc.perform(multipart("/verificar/pdf").file(archivo))
                .andExpect(status().isOk()).andReturn());
    }

    private static ResultadoVerificacion resultado(MvcResult r) {
        return (ResultadoVerificacion) r.getModelAndView().getModel().get("resultado");
    }

    /** Simula una falsificación: agrega texto al PDF y opcionalmente borra los metadatos. */
    private static byte[] modificar(byte[] pdf, boolean borrarMetadatos) throws Exception {
        try (PDDocument doc = Loader.loadPDF(pdf); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage pagina = doc.getPage(0);
            try (PDPageContentStream cs = new PDPageContentStream(doc, pagina, PDPageContentStream.AppendMode.APPEND, true)) {
                cs.beginText();
                cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD), 20);
                cs.newLineAtOffset(250, 160);
                cs.showText("Summa Cum Laude");
                cs.endText();
            }
            if (borrarMetadatos) {
                doc.setDocumentInformation(new PDDocumentInformation());
            }
            doc.save(out);
            return out.toByteArray();
        }
    }
}
