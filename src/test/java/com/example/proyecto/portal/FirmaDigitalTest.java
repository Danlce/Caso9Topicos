package com.example.proyecto.portal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.Base64;
import java.util.Date;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;

import com.example.proyecto.entity.Titulo;
import com.example.proyecto.firma.FirmaDigitalService;
import com.example.proyecto.firma.ResultadoFirma;
import com.example.proyecto.portal.ResultadoVerificacion.Tipo;

/** HU-09-03 – Firma digital del PDF con el certificado de prueba del Rector (keytool). */
class FirmaDigitalTest extends PruebaPortalBase {

    @Autowired FirmaDigitalService firmaDigital;

    @Test
    @DisplayName("El certificado de prueba generado con keytool está configurado")
    void certificadoConfigurado() {
        assertThat(firmaDigital.disponible()).isTrue();
        assertThat(firmaDigital.nombreCertificado()).contains("CERTIFICADO DE PRUEBA");
        assertThat(firmaDigital.huellaCertificado()).matches("([0-9A-F]{2}:){31}[0-9A-F]{2}");
    }

    @Test
    @DisplayName("El PDF del título sale firmado digitalmente y la firma se verifica")
    void pdfFirmado() throws Exception {
        byte[] pdf = descargarPdf(firmado);
        try (PDDocument doc = Loader.loadPDF(pdf)) {
            assertThat(doc.getSignatureDictionaries()).hasSize(1);
            assertThat(doc.getSignatureDictionaries().get(0).getSubFilter()).isEqualTo("adbe.pkcs7.detached");
        }
        ResultadoFirma firma = firmaDigital.verificar(pdf);
        assertThat(firma.estado()).isEqualTo(ResultadoFirma.Estado.VALIDA);
        assertThat(firma.firmante()).isEqualTo("Rectora Prueba");
        assertThat(firma.certificado()).contains("CERTIFICADO DE PRUEBA");

        ResultadoVerificacion r = verificarPdf(pdf);
        assertThat(r.resultado()).isEqualTo(Tipo.VALIDO);
        assertThat(r.firmaDigital().estado()).isEqualTo(ResultadoFirma.Estado.VALIDA);
        // La huella guardada es la del PDF ya firmado
        assertThat(tituloPdfRepository.findById(firmado.getIdTitulo()).orElseThrow().getHashSha256())
                .isEqualTo(TituloPdfService.sha256(pdf));
    }

    @Test
    @DisplayName("Al firmar el Rector se emite en ese momento el PDF firmado con su nombre")
    void rectorFirma() throws Exception {
        String imagen = "data:image/png;base64," + Base64.getEncoder().encodeToString(firmaPng());
        mvc.perform(post("/titulos/firmar").session(sesion(rector))
                        .param("idTitulo", pendiente.getIdTitulo().toString()).param("firmaBase64", imagen))
                .andExpect(redirectedUrl("/titulos"));

        byte[] emitido = tituloPdfRepository.findById(pendiente.getIdTitulo()).orElseThrow().getArchivo();
        ResultadoFirma firma = firmaDigital.verificar(emitido);
        assertThat(firma.estado()).isEqualTo(ResultadoFirma.Estado.VALIDA);
        assertThat(firma.firmante()).isEqualTo("Rectora Prueba");
    }

    @Test
    @DisplayName("Si se cambia un byte del PDF firmado, la firma deja de ser válida")
    void contenidoAlterado() throws Exception {
        byte[] pdf = descargarPdf(firmado);
        // Se cambia un byte dentro del primer flujo de contenido (zona cubierta por la firma)
        String texto = new String(pdf, StandardCharsets.ISO_8859_1);
        int pos = texto.indexOf(">>stream") >= 0 ? texto.indexOf(">>stream") : texto.indexOf("stream");
        assertThat(pos).isPositive();
        int[] rango;
        try (PDDocument doc = Loader.loadPDF(pdf)) {
            rango = doc.getSignatureDictionaries().get(0).getByteRange();
        }
        int objetivo = pos + ">>stream".length() + 12;
        assertThat(objetivo).isLessThan(rango[1]);
        byte[] falso = pdf.clone();
        falso[objetivo] = (byte) (falso[objetivo] ^ 0x01);

        assertThat(firmaDigital.verificar(falso).estado()).isEqualTo(ResultadoFirma.Estado.INVALIDA);
        ResultadoVerificacion r = verificarPdf(falso);
        assertThat(r.resultado()).isNotEqualTo(Tipo.VALIDO);
        assertThat(r.firmaDigital().estado()).isEqualTo(ResultadoFirma.Estado.INVALIDA);
    }

    @Test
    @DisplayName("Si se agregan cambios al PDF después de firmarlo, se detecta")
    void cambiosDespuesDeFirmar() throws Exception {
        byte[] pdf = descargarPdf(firmado);
        byte[] conCambios;
        try (PDDocument doc = Loader.loadPDF(pdf); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            doc.getDocumentCatalog().getCOSObject().setString("Agregado", "despues de firmar");
            doc.getDocumentCatalog().getCOSObject().setNeedToBeUpdated(true);
            doc.saveIncremental(out);
            conCambios = out.toByteArray();
        }
        assertThat(conCambios.length).isGreaterThan(pdf.length);
        assertThat(firmaDigital.verificar(conCambios).estado()).isEqualTo(ResultadoFirma.Estado.MODIFICADO_DESPUES);

        ResultadoVerificacion r = verificarPdf(conCambios);
        assertThat(r.resultado()).isEqualTo(Tipo.ALTERADO);
        assertThat(r.mensaje()).contains("después de firmarse");
    }

    @Test
    @DisplayName("Un PDF firmado con otro certificado no se acepta como firma de la universidad")
    void otroCertificado(@TempDir Path carpeta) throws Exception {
        Path ks = keystoreFalso(carpeta.resolve("falso.p12"), "clave-falsa");
        FirmaDigitalService impostor = new FirmaDigitalService(ks.toString(), "clave-falsa", "falso");
        assertThat(impostor.disponible()).isTrue();

        byte[] sinFirma = new TituloPdfService(tituloPdfRepository, new QrService(),
                new FirmaDigitalService("no-existe.p12", "", "x")).generar(firmado, "https://titulos.ejemplo.test");
        byte[] firmadoPorOtro = impostor.firmar(sinFirma, "Impostor", "prueba", "otro lugar");

        assertThat(firmaDigital.verificar(firmadoPorOtro).estado())
                .isEqualTo(ResultadoFirma.Estado.CERTIFICADO_DESCONOCIDO);
        assertThat(firmaDigital.verificar(sinFirma).estado()).isEqualTo(ResultadoFirma.Estado.SIN_FIRMA);
    }

    @Test
    @DisplayName("El certificado público se descarga sin la clave privada; sin almacén no se firma")
    void certificadoPublico() throws Exception {
        byte[] der = mvc.perform(get("/verificar/certificado.cer"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        X509Certificate cert = (X509Certificate) CertificateFactory.getInstance("X.509")
                .generateCertificate(new ByteArrayInputStream(der));
        assertThat(cert).isEqualTo(firmaDigital.certificado());
        assertThat(new String(der, StandardCharsets.ISO_8859_1)).doesNotContain("PRIVATE KEY");

        assertThat(new FirmaDigitalService("no-existe.p12", "", "rector").disponible()).isFalse();
    }

    // ------------------------------------------------------------ utilidades

    private byte[] descargarPdf(Titulo t) throws Exception {
        return mvc.perform(get("/titulos/" + t.getIdTitulo() + "/pdf").session(sesion(admin)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
    }

    private ResultadoVerificacion verificarPdf(byte[] pdf) throws Exception {
        MockMultipartFile archivo = new MockMultipartFile("archivo", "titulo.pdf", "application/pdf", pdf);
        return (ResultadoVerificacion) mvc.perform(multipart("/verificar/pdf").file(archivo))
                .andExpect(status().isOk()).andReturn().getModelAndView().getModel().get("resultado");
    }

    /** Certificado autofirmado distinto al de la universidad. */
    private static Path keystoreFalso(Path destino, String clave) throws Exception {
        KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA");
        gen.initialize(2048);
        KeyPair par = gen.generateKeyPair();
        X500Name nombre = new X500Name("CN=Universidad Falsa");
        Date desde = new Date(System.currentTimeMillis() - 60_000);
        Date hasta = new Date(System.currentTimeMillis() + 86_400_000L);
        X509Certificate cert = new JcaX509CertificateConverter().getCertificate(
                new JcaX509v3CertificateBuilder(nombre, BigInteger.ONE, desde, hasta, nombre, par.getPublic())
                        .build(new JcaContentSignerBuilder("SHA256withRSA").build(par.getPrivate())));
        KeyStore ks = KeyStore.getInstance("PKCS12");
        ks.load(null, null);
        ks.setKeyEntry("falso", par.getPrivate(), clave.toCharArray(), new X509Certificate[] {cert});
        try (OutputStream out = Files.newOutputStream(destino)) {
            ks.store(out, clave.toCharArray());
        }
        return destino;
    }
}
