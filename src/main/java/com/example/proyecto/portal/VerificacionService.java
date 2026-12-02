package com.example.proyecto.portal;

import java.io.IOException;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.example.proyecto.entity.Titulo;
import com.example.proyecto.entity.TituloPdf;
import com.example.proyecto.firma.FirmaDigitalService;
import com.example.proyecto.firma.ResultadoFirma;
import com.example.proyecto.portal.ResultadoVerificacion.Tipo;
import com.example.proyecto.repository.TituloPdfRepository;
import com.example.proyecto.repository.TituloRepository;

/**
 * HU-EP07-02 / HU-EP08-01 – Verificación pública de títulos:
 * por código (formulario o QR) y subiendo el PDF.
 */
@Service
public class VerificacionService {

    public static final long TAMANO_MAXIMO_PDF = 5L * 1024 * 1024;

    /** Los códigos del sistema son UUID en hexadecimal; se acepta también con guiones. */
    private static final Pattern FORMATO_CODIGO = Pattern.compile("^[A-Za-z0-9-]{8,100}$");
    private static final Pattern CODIGO_EN_TEXTO = Pattern.compile("Código de verificación:\\s*([A-Za-z0-9-]{8,100})");

    private final TituloRepository tituloRepository;
    private final TituloPdfRepository tituloPdfRepository;
    private final FirmaDigitalService firmaDigital;

    public VerificacionService(TituloRepository tituloRepository, TituloPdfRepository tituloPdfRepository,
                               FirmaDigitalService firmaDigital) {
        this.tituloRepository = tituloRepository;
        this.tituloPdfRepository = tituloPdfRepository;
        this.firmaDigital = firmaDigital;
    }

    @Transactional(readOnly = true)
    public ResultadoVerificacion porCodigo(String codigoIngresado) {
        String codigo = normalizar(codigoIngresado);
        if (codigo == null) {
            return ResultadoVerificacion.sinTitulo(Tipo.NO_ENCONTRADO,
                    "El código ingresado no tiene un formato válido.");
        }
        return tituloRepository.findByCodigoVerificacion(codigo)
                .map(this::segunEstado)
                .orElseGet(() -> ResultadoVerificacion.sinTitulo(Tipo.NO_ENCONTRADO,
                        "No existe ningún título registrado con ese código."));
    }

    @Transactional(readOnly = true)
    public ResultadoVerificacion porPdf(MultipartFile archivo) {
        if (archivo == null || archivo.isEmpty()) {
            return ResultadoVerificacion.sinTitulo(Tipo.NO_RECONOCIDO, "Seleccione el PDF del título.");
        }
        if (archivo.getSize() > TAMANO_MAXIMO_PDF) {
            return ResultadoVerificacion.sinTitulo(Tipo.NO_RECONOCIDO, "El archivo supera el tamaño máximo de 5 MB.");
        }
        byte[] bytes;
        try {
            bytes = archivo.getBytes();
        } catch (IOException e) {
            return ResultadoVerificacion.sinTitulo(Tipo.NO_RECONOCIDO, "No se pudo leer el archivo.");
        }
        if (bytes.length < 5 || !new String(bytes, 0, 5, java.nio.charset.StandardCharsets.US_ASCII).equals("%PDF-")) {
            return ResultadoVerificacion.sinTitulo(Tipo.NO_RECONOCIDO, "El archivo no es un PDF.");
        }

        // HU-09-03: además de la huella se revisa la firma digital del PDF
        ResultadoFirma firma = firmaDigital.verificar(bytes);
        return verificarContenido(bytes, firma).conFirma(firma);
    }

    private ResultadoVerificacion verificarContenido(byte[] bytes, ResultadoFirma firma) {
        // 1) Huella idéntica a la de un PDF emitido: el documento está íntegro
        Optional<TituloPdf> emitido = tituloPdfRepository.findByHashSha256(TituloPdfService.sha256(bytes));
        if (emitido.isPresent()) {
            Optional<Titulo> titulo = tituloRepository.findById(emitido.get().getIdTitulo());
            if (titulo.isPresent()) {
                ResultadoVerificacion r = segunEstado(titulo.get());
                if (r.resultado() == Tipo.VALIDO) {
                    return ResultadoVerificacion.de(Tipo.VALIDO,
                            "Documento auténtico: el PDF es idéntico al emitido por la universidad y el título es válido."
                                    + (firma.isValida() ? " Además, la firma digital del Rector(a) es válida." : ""),
                            titulo.get());
                }
                return r;
            }
        }

        // 2) La huella no coincide: ¿trae el código de un título real?
        String codigo = extraerCodigo(bytes);
        if (codigo == null) {
            return ResultadoVerificacion.sinTitulo(Tipo.NO_RECONOCIDO,
                    "El PDF no fue emitido por el sistema o no contiene un código de verificación.");
        }
        return tituloRepository.findByCodigoVerificacion(codigo)
                .map(t -> ResultadoVerificacion.de(Tipo.ALTERADO,
                        "El PDF contiene el código de un título registrado, pero el archivo NO coincide con el documento emitido: "
                                + "fue modificado o reemplazado. Compare con los datos oficiales que se muestran."
                                + (firma.estado() == ResultadoFirma.Estado.SIN_FIRMA ? "" : " " + firma.mensaje()), t))
                .orElseGet(() -> ResultadoVerificacion.sinTitulo(Tipo.NO_RECONOCIDO,
                        "El código que trae el PDF no corresponde a ningún título registrado."));
    }

    private ResultadoVerificacion segunEstado(Titulo t) {
        if (TituloPdfService.esEmitible(t)) {
            return ResultadoVerificacion.de(Tipo.VALIDO, "Título válido.", t);
        }
        String motivo = "Anulado".equalsIgnoreCase(t.getEstado())
                ? "El título fue anulado y no tiene validez."
                : "El título está registrado pero todavía no ha sido firmado ni emitido.";
        return ResultadoVerificacion.de(Tipo.NO_VALIDO, motivo, t);
    }

    /** Lee el código desde los metadatos del PDF o, si los borraron, desde el texto. */
    private static String extraerCodigo(byte[] bytes) {
        try (PDDocument doc = Loader.loadPDF(bytes)) {
            String enMetadatos = doc.getDocumentInformation().getCustomMetadataValue(TituloPdfService.METADATO_CODIGO);
            String codigo = normalizar(enMetadatos);
            if (codigo != null) {
                return codigo;
            }
            if (doc.getNumberOfPages() > 3) {
                return null;
            }
            PDFTextStripper lector = new PDFTextStripper();
            lector.setEndPage(1);
            Matcher m = CODIGO_EN_TEXTO.matcher(lector.getText(doc));
            return m.find() ? normalizar(m.group(1)) : null;
        } catch (IOException | RuntimeException e) {
            return null; // PDF dañado o cifrado
        }
    }

    private static String normalizar(String codigo) {
        if (codigo == null) {
            return null;
        }
        String c = codigo.trim();
        return FORMATO_CODIGO.matcher(c).matches() ? c.toUpperCase(java.util.Locale.ROOT) : null;
    }
}
