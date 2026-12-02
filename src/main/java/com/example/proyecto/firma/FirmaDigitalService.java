package com.example.proyecto.firma;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.cert.X509Certificate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Calendar;
import java.util.Collection;
import java.util.HexFormat;
import java.util.List;

import javax.security.auth.x500.X500Principal;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.interactive.digitalsignature.PDSignature;
import org.apache.pdfbox.pdmodel.interactive.digitalsignature.SignatureOptions;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.JcaCertStore;
import org.bouncycastle.cms.CMSProcessableByteArray;
import org.bouncycastle.cms.CMSSignedData;
import org.bouncycastle.cms.CMSSignedDataGenerator;
import org.bouncycastle.cms.SignerInformation;
import org.bouncycastle.cms.jcajce.JcaSignerInfoGeneratorBuilder;
import org.bouncycastle.cms.jcajce.JcaSimpleSignerInfoVerifierBuilder;
import org.bouncycastle.operator.ContentSigner;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * HU-09-03 – Firma digital del PDF del título.
 *
 * Firma PAdES básica (adbe.pkcs7.detached): PDFBox reserva el espacio de la firma
 * y BouncyCastle genera la firma CMS con SHA-256 y la clave privada del
 * certificado del Rector. Cualquier cambio posterior en el PDF rompe la firma.
 *
 * El certificado es AUTOFIRMADO y de PRUEBA (creado con keytool, ver
 * certificados/LEEME.txt). Demuestra el proceso; en producción se usaría un
 * certificado emitido por una autoridad certificadora reconocida.
 */
@Service
public class FirmaDigitalService {

    private static final Logger log = LoggerFactory.getLogger(FirmaDigitalService.class);
    private static final DateTimeFormatter FORMATO_FECHA = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final PrivateKey clavePrivada;
    private final X509Certificate certificado;

    public FirmaDigitalService(@Value("${app.firma.keystore:certificados/firma-rector-prueba.p12}") String rutaKeystore,
                               @Value("${app.firma.clave:}") String clave,
                               @Value("${app.firma.alias:rector}") String alias) {
        PrivateKey k = null;
        X509Certificate c = null;
        Path ruta = Path.of(rutaKeystore);
        if (Files.isReadable(ruta)) {
            try (InputStream in = Files.newInputStream(ruta)) {
                KeyStore ks = KeyStore.getInstance("PKCS12");
                ks.load(in, clave.toCharArray());
                k = (PrivateKey) ks.getKey(alias, clave.toCharArray());
                c = (X509Certificate) ks.getCertificate(alias);
                if (k == null || c == null) {
                    log.warn("El almacén {} no tiene la clave '{}': los PDF se emitirán sin firma digital.", ruta, alias);
                    k = null;
                    c = null;
                } else {
                    log.info("Firma digital activa con el certificado {}", c.getSubjectX500Principal().getName());
                }
            } catch (Exception e) {
                log.warn("No se pudo abrir el almacén de firma {}: los PDF se emitirán sin firma digital.", ruta, e);
                k = null;
                c = null;
            }
        } else {
            log.warn("No existe el almacén de firma {}: los PDF se emitirán sin firma digital.", ruta.toAbsolutePath());
        }
        this.clavePrivada = k;
        this.certificado = c;
    }

    public boolean disponible() {
        return clavePrivada != null && certificado != null;
    }

    public X509Certificate certificado() {
        return certificado;
    }

    /** Nombre común (CN) del certificado del Rector. */
    public String nombreCertificado() {
        return certificado == null ? null : nombreComun(certificado.getSubjectX500Principal());
    }

    /** Huella SHA-256 del certificado, para comprobarlo a mano. */
    public String huellaCertificado() {
        return certificado == null ? null : huella(certificado);
    }

    // ------------------------------------------------------------ firmar

    /**
     * Devuelve el PDF firmado digitalmente.
     * @param firmante nombre del Rector que firma (queda en la firma)
     */
    public byte[] firmar(byte[] pdf, String firmante, String motivo, String lugar) {
        if (!disponible()) {
            throw new IllegalStateException("La firma digital no está configurada.");
        }
        try (PDDocument doc = Loader.loadPDF(pdf);
             ByteArrayOutputStream salida = new ByteArrayOutputStream();
             SignatureOptions opciones = new SignatureOptions()) {
            PDSignature firma = new PDSignature();
            firma.setFilter(PDSignature.FILTER_ADOBE_PPKLITE);
            firma.setSubFilter(PDSignature.SUBFILTER_ADBE_PKCS7_DETACHED);
            firma.setName(firmante);
            firma.setReason(motivo);
            firma.setLocation(lugar);
            firma.setSignDate(Calendar.getInstance());
            opciones.setPreferredSignatureSize(SignatureOptions.DEFAULT_SIGNATURE_SIZE * 2);
            doc.addSignature(firma, this::firmaCms, opciones);
            doc.saveIncremental(salida);
            return salida.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo firmar digitalmente el PDF", e);
        }
    }

    /** Firma CMS (PKCS#7) separada del contenido que PDFBox indica en /ByteRange. */
    private byte[] firmaCms(InputStream contenido) throws IOException {
        try {
            ContentSigner firmador = new JcaContentSignerBuilder("SHA256withRSA").build(clavePrivada);
            CMSSignedDataGenerator gen = new CMSSignedDataGenerator();
            gen.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(new JcaDigestCalculatorProviderBuilder().build())
                    .build(firmador, certificado));
            gen.addCertificates(new JcaCertStore(List.of(certificado)));
            CMSSignedData firmado = gen.generate(new CMSProcessableByteArray(contenido.readAllBytes()), false);
            return firmado.getEncoded();
        } catch (Exception e) {
            throw new IOException("Error al generar la firma CMS", e);
        }
    }

    // ------------------------------------------------------------ verificar

    /**
     * Revisa la firma digital de un PDF:
     *  1) que la firma criptográfica corresponda al contenido firmado,
     *  2) que cubra todo el archivo (nada agregado después de firmar),
     *  3) que el certificado sea el de la universidad.
     */
    public ResultadoFirma verificar(byte[] pdf) {
        try (PDDocument doc = Loader.loadPDF(pdf)) {
            List<PDSignature> firmas = doc.getSignatureDictionaries();
            if (firmas.isEmpty()) {
                return ResultadoFirma.sinFirma();
            }
            PDSignature firma = firmas.get(firmas.size() - 1);
            String fecha = firma.getSignDate() == null ? null
                    : firma.getSignDate().toInstant().atZone(ZoneId.systemDefault()).format(FORMATO_FECHA);

            byte[] contenidoFirmado = firma.getSignedContent(pdf);
            CMSSignedData cms = new CMSSignedData(new CMSProcessableByteArray(contenidoFirmado), firma.getContents(pdf));
            SignerInformation firmante = cms.getSignerInfos().getSigners().iterator().next();
            @SuppressWarnings("unchecked")
            Collection<X509CertificateHolder> certs = cms.getCertificates().getMatches(firmante.getSID());
            if (certs.isEmpty()) {
                return new ResultadoFirma(ResultadoFirma.Estado.INVALIDA, firma.getName(), null, fecha,
                        "La firma no incluye el certificado del firmante.");
            }
            X509CertificateHolder cert = certs.iterator().next();
            String cn = nombreComun(new X500Principal(cert.getSubject().getEncoded()));

            if (!firmante.verify(new JcaSimpleSignerInfoVerifierBuilder().build(cert))) {
                return new ResultadoFirma(ResultadoFirma.Estado.INVALIDA, firma.getName(), cn, fecha,
                        "La firma digital no es válida: el contenido fue modificado después de firmarse.");
            }
            int[] rango = firma.getByteRange();
            boolean cubreTodo = rango != null && rango.length == 4 && (long) rango[2] + rango[3] == pdf.length;
            if (!cubreTodo) {
                return new ResultadoFirma(ResultadoFirma.Estado.MODIFICADO_DESPUES, firma.getName(), cn, fecha,
                        "La firma es auténtica, pero el PDF recibió cambios después de firmarse.");
            }
            if (certificado == null || !java.util.Arrays.equals(cert.getEncoded(), certificado.getEncoded())) {
                return new ResultadoFirma(ResultadoFirma.Estado.CERTIFICADO_DESCONOCIDO, firma.getName(), cn, fecha,
                        "El PDF está firmado, pero con un certificado que no es el de la universidad.");
            }
            return new ResultadoFirma(ResultadoFirma.Estado.VALIDA, firma.getName(), cn, fecha,
                    "Firma digital válida del Rector(a) con el certificado de la universidad.");
        } catch (Exception e) {
            return new ResultadoFirma(ResultadoFirma.Estado.INVALIDA, null, null, null,
                    "No se pudo leer la firma digital del PDF: la firma está dañada.");
        }
    }

    // ------------------------------------------------------------ utilidades

    private static String nombreComun(X500Principal p) {
        for (String parte : p.getName(X500Principal.RFC2253).split(",(?=(?:[^\"]*\"[^\"]*\")*[^\"]*$)")) {
            if (parte.trim().startsWith("CN=")) {
                return parte.trim().substring(3).replace("\\", "");
            }
        }
        return p.getName();
    }

    private static String huella(X509Certificate c) {
        try {
            return HexFormat.ofDelimiter(":").withUpperCase()
                    .formatHex(MessageDigest.getInstance("SHA-256").digest(c.getEncoded()));
        } catch (Exception e) {
            return null;
        }
    }
}
