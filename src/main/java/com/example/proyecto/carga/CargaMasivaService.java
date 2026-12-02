package com.example.proyecto.carga;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.example.proyecto.carga.LectorArchivoGraduados.FilaArchivo;
import com.example.proyecto.entity.Carrera;
import com.example.proyecto.entity.Graduado;
import com.example.proyecto.entity.Universidad;
import com.example.proyecto.repository.CarreraRepository;
import com.example.proyecto.repository.GraduadoRepository;
import com.example.proyecto.repository.UniversidadRepository;
import com.example.proyecto.service.CuentaGraduadoService;

/**
 * HU-EP07-01 – Carga masiva de graduados desde CSV o Excel.
 *
 * 1. Valida el archivo (extensión, contenido real, tamaño, macros).
 * 2. Lee las filas (LectorArchivoGraduados).
 * 3. Valida fila por fila (TASK-03).
 * 4. Inserta las filas válidas en una sola transacción (TASK-04).
 * 5. Devuelve el resumen (TASK-05).
 */
@Service
public class CargaMasivaService {

    private static final Logger log = LoggerFactory.getLogger(CargaMasivaService.class);

    public static final long TAMANO_MAXIMO = 5L * 1024 * 1024; // 5 MB

    private static final Pattern DOCUMENTO = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9-]{0,29}$");
    private static final Pattern NOMBRE = Pattern.compile("^[\\p{L}][\\p{L} .'-]{1,149}$");
    private static final List<DateTimeFormatter> FORMATOS_FECHA = List.of(
            DateTimeFormatter.ISO_LOCAL_DATE,                 // 2025-12-15
            DateTimeFormatter.ofPattern("d/M/uuuu"),          // 15/12/2025
            DateTimeFormatter.ofPattern("d-M-uuuu"));         // 15-12-2025

    private final LectorArchivoGraduados lector;
    private final GraduadoLoteService loteService;
    private final GraduadoRepository graduadoRepository;
    private final UniversidadRepository universidadRepository;
    private final CarreraRepository carreraRepository;
    private final CuentaGraduadoService cuentaGraduadoService;

    public CargaMasivaService(LectorArchivoGraduados lector,
                              GraduadoLoteService loteService,
                              GraduadoRepository graduadoRepository,
                              UniversidadRepository universidadRepository,
                              CarreraRepository carreraRepository,
                              CuentaGraduadoService cuentaGraduadoService) {
        this.lector = lector;
        this.loteService = loteService;
        this.graduadoRepository = graduadoRepository;
        this.universidadRepository = universidadRepository;
        this.carreraRepository = carreraRepository;
        this.cuentaGraduadoService = cuentaGraduadoService;
    }

    public ResultadoCarga procesar(MultipartFile archivo) {
        return procesar(archivo, null, false);
    }

    /**
     * universidadPermitida != null: el Secretario solo carga graduados de su universidad.
     * soloValidar = true: valida todo y devuelve la vista previa sin guardar nada.
     */
    public ResultadoCarga procesar(MultipartFile archivo, Integer universidadPermitida, boolean soloValidar) {
        long inicio = System.currentTimeMillis();
        String nombreArchivo = archivo == null ? "" : limpiarNombre(archivo.getOriginalFilename());

        ResultadoCarga resultado;
        try {
            List<FilaArchivo> filas = leer(archivo, nombreArchivo);
            resultado = validarEInsertar(filas, universidadPermitida, soloValidar);
            resultado.setArchivo(nombreArchivo);
        } catch (ArchivoInvalidoException e) {
            resultado = ResultadoCarga.fallido(nombreArchivo, e.getMessage());
        }

        resultado.setDuracionMs(System.currentTimeMillis() - inicio);
        log.info("Carga masiva '{}': total={}, insertadas={}, rechazadas={}, revertido={}, error={}",
                nombreArchivo, resultado.getTotalFilas(), resultado.getInsertadas(),
                resultado.getRechazadas(), resultado.isRevertido(), resultado.getErrorGeneral());
        return resultado;
    }

    // ------------------------------------------------------------ 1. archivo

    private List<FilaArchivo> leer(MultipartFile archivo, String nombre) {
        if (archivo == null || archivo.isEmpty()) {
            throw new ArchivoInvalidoException("El archivo está vacío.");
        }
        if (archivo.getSize() > TAMANO_MAXIMO) {
            throw new ArchivoInvalidoException("El archivo supera el tamaño máximo de 5 MB.");
        }

        String extension = extension(nombre);
        byte[] contenido;
        try {
            contenido = archivo.getBytes();
        } catch (IOException e) {
            throw new ArchivoInvalidoException("No se pudo leer el archivo subido.");
        }

        List<FilaArchivo> filas = switch (extension) {
            case "csv" -> {
                if (esZip(contenido)) {
                    throw new ArchivoInvalidoException("El contenido no corresponde a un CSV (parece un Excel renombrado).");
                }
                yield lector.leerCsv(contenido);
            }
            case "xlsx" -> {
                if (!esZip(contenido)) {
                    throw new ArchivoInvalidoException("El contenido no corresponde a un archivo .xlsx.");
                }
                if (tieneMacros(contenido)) {
                    throw new ArchivoInvalidoException("El archivo contiene macros y fue rechazado.");
                }
                yield lector.leerExcel(contenido);
            }
            case "xlsm", "xltm", "xls" -> throw new ArchivoInvalidoException(
                    "Formato ." + extension + " no permitido: los archivos con macros o de Excel 97-2003 se rechazan. Use .xlsx o .csv.");
            default -> throw new ArchivoInvalidoException(
                    "Formato no permitido. Solo se aceptan archivos .csv y .xlsx.");
        };

        if (filas.isEmpty()) {
            throw new ArchivoInvalidoException("El archivo no tiene filas de datos, solo el encabezado.");
        }
        return filas;
    }

    // ------------------------------------------------------- 3. validación

    private ResultadoCarga validarEInsertar(List<FilaArchivo> filas, Integer universidadPermitida,
                                            boolean soloValidar) {
        ResultadoCarga resultado = new ResultadoCarga();
        resultado.setSimulacion(soloValidar);
        resultado.setTotalFilas(filas.size());

        Catalogo catalogo = new Catalogo(universidadRepository.findAll());

        // Duplicados contra la base de datos, en una sola consulta
        Set<String> documentosArchivo = new HashSet<>();
        for (FilaArchivo f : filas) {
            if (!f.documento().isBlank()) {
                documentosArchivo.add(f.documento().toUpperCase(Locale.ROOT));
            }
        }
        Set<String> enBaseDeDatos = new HashSet<>();
        if (!documentosArchivo.isEmpty()) {
            graduadoRepository.findDocumentosExistentes(documentosArchivo)
                    .forEach(d -> enBaseDeDatos.add(d.toUpperCase(Locale.ROOT)));
        }

        Map<String, Integer> vistosEnArchivo = new HashMap<>();
        List<Graduado> validos = new ArrayList<>();

        // Cada graduado recibe un correo nombre.apellido@gmail.com (con número si ya existe):
        // aquí se calcula el que le tocaría, para mostrarlo en la vista previa
        Set<String> correosPrevistos = cuentaGraduadoService.correosEnUso();

        for (FilaArchivo fila : filas) {
            List<String> errores = new ArrayList<>();
            String documento = fila.documento().toUpperCase(Locale.ROOT);

            // Inyección de fórmulas (CSV injection): se rechaza la fila completa
            for (String celda : List.of(fila.documento(), fila.nombre(), fila.universidad(), fila.carrera(), fila.fecha())) {
                if (esFormula(celda)) {
                    errores.add("contiene una fórmula o un carácter inicial no permitido (=, +, -, @)");
                    break;
                }
            }

            // Campos obligatorios y formatos
            if (fila.documento().isBlank()) {
                errores.add("documento obligatorio");
            } else if (!DOCUMENTO.matcher(fila.documento()).matches()) {
                errores.add("documento con formato inválido (solo letras, números y guiones, máx. 30)");
            }

            if (fila.nombre().isBlank()) {
                errores.add("nombre obligatorio");
            } else if (!NOMBRE.matcher(fila.nombre()).matches()) {
                errores.add("nombre inválido (solo letras y espacios, máx. 150)");
            }

            LocalDate fecha = null;
            if (fila.fecha().isBlank()) {
                errores.add("fecha_graduacion obligatoria");
            } else {
                fecha = parsearFecha(fila.fecha());
                if (fecha == null) {
                    errores.add("fecha_graduacion inválida (use AAAA-MM-DD o DD/MM/AAAA)");
                }
            }

            // Universidad y carrera deben existir
            Universidad universidad = null;
            Carrera carrera = null;
            if (fila.universidad().isBlank()) {
                errores.add("universidad obligatoria");
            } else {
                universidad = catalogo.universidad(fila.universidad()).orElse(null);
                if (universidad == null) {
                    errores.add("la universidad '" + fila.universidad() + "' no existe");
                } else if (universidadPermitida != null && !universidadPermitida.equals(universidad.getIdUniversidad())) {
                    // Aislamiento entre universidades: no se cargan graduados de otra institución
                    errores.add("la universidad '" + universidad.getNombre() + "' no es la suya");
                    universidad = null;
                } else if (!"Activa".equalsIgnoreCase(universidad.getEstado())) {
                    errores.add("la universidad '" + universidad.getNombre() + "' está inactiva");
                }
            }
            if (fila.carrera().isBlank()) {
                errores.add("carrera obligatoria");
            } else if (universidad != null) {
                carrera = catalogo.carrera(universidad, fila.carrera()).orElse(null);
                if (carrera == null) {
                    errores.add("la carrera '" + fila.carrera() + "' no está registrada en " + universidad.getNombre());
                } else if (!"Activa".equalsIgnoreCase(carrera.getEstado())) {
                    errores.add("la carrera '" + carrera.getNombre() + "' está inactiva");
                }
            }

            // Duplicados dentro del archivo y contra la base de datos
            if (!documento.isBlank()) {
                Integer filaAnterior = vistosEnArchivo.putIfAbsent(documento, fila.numero());
                if (filaAnterior != null) {
                    errores.add("documento duplicado en el archivo (ya aparece en la fila " + filaAnterior + ")");
                }
                if (enBaseDeDatos.contains(documento)) {
                    errores.add("ya existe un graduado con este documento");
                }
            }

            if (errores.isEmpty()) {
                Graduado g = new Graduado();
                g.setDocumento(fila.documento());
                g.setNombre(fila.nombre().replaceAll("\\s+", " "));
                g.setCarrera(carrera.getNombre());
                g.setFecha_graduacion(fecha);
                g.setUniversidad(universidad);
                validos.add(g);
                if (resultado.getVistaPrevia().size() < ResultadoCarga.MAXIMO_VISTA_PREVIA) {
                    resultado.getVistaPrevia().add(new ResultadoCarga.FilaValida(fila.numero(), g.getDocumento(),
                            g.getNombre(), g.getCarrera(), String.valueOf(fecha),
                            CuentaGraduadoService.generarCorreo(g.getNombre(), correosPrevistos)));
                }
            } else {
                resultado.agregarError(fila.numero(), fila.documento(), String.join("; ", errores));
            }
        }

        resultado.setRechazadas(resultado.getErrores().size());
        resultado.setValidas(validos.size());
        if (soloValidar) {
            return resultado;
        }

        // --------------------------------------------------- 4. inserción
        if (!validos.isEmpty()) {
            try {
                resultado.setInsertadas(loteService.insertarLote(validos));
            } catch (DataAccessException e) {
                log.error("Fallo al guardar el lote de graduados; se hizo rollback", e);
                resultado.setInsertadas(0);
                resultado.setRevertido(true);
                resultado.setErrorGeneral("Falló la escritura en la base de datos. Se revirtió la carga: no se guardó ningún graduado.");
            }
        }
        return resultado;
    }

    // ------------------------------------------------------------ utilidades

    /** Carreras e universidades en memoria para no consultar la BD por cada fila. */
    private final class Catalogo {
        private final Map<String, Universidad> porNombre = new HashMap<>();
        private final Map<Integer, Universidad> porId = new HashMap<>();
        private final Map<Integer, Map<String, Carrera>> carreras = new HashMap<>();

        Catalogo(List<Universidad> universidades) {
            for (Universidad u : universidades) {
                porId.put(u.getIdUniversidad(), u);
                porNombre.putIfAbsent(LectorArchivoGraduados.normalizar(u.getNombre()), u);
            }
        }

        /** Acepta el ID numérico o el nombre de la universidad. */
        Optional<Universidad> universidad(String valor) {
            if (valor.matches("\\d{1,9}")) {
                return Optional.ofNullable(porId.get(Integer.valueOf(valor)));
            }
            return Optional.ofNullable(porNombre.get(LectorArchivoGraduados.normalizar(valor)));
        }

        Optional<Carrera> carrera(Universidad u, String nombre) {
            Map<String, Carrera> deUniversidad = carreras.computeIfAbsent(u.getIdUniversidad(), id -> {
                Map<String, Carrera> m = new HashMap<>();
                for (Carrera c : carreraRepository.findByFacultadUniversidadIdUniversidad(id)) {
                    m.putIfAbsent(LectorArchivoGraduados.normalizar(c.getNombre()), c);
                }
                return m;
            });
            return Optional.ofNullable(deUniversidad.get(LectorArchivoGraduados.normalizar(nombre)));
        }
    }

    static boolean esFormula(String celda) {
        if (celda == null || celda.isEmpty()) {
            return false;
        }
        char c = celda.charAt(0);
        return c == '=' || c == '+' || c == '-' || c == '@' || c == '\t' || c == '\r';
    }

    private static LocalDate parsearFecha(String texto) {
        for (DateTimeFormatter f : FORMATOS_FECHA) {
            try {
                LocalDate fecha = LocalDate.parse(texto, f.withResolverStyle(java.time.format.ResolverStyle.STRICT));
                if (fecha.getYear() < 1900 || fecha.getYear() > 2100) {
                    return null;
                }
                return fecha;
            } catch (DateTimeParseException ignorada) {
                // probar el siguiente formato
            }
        }
        return null;
    }

    private static boolean esZip(byte[] b) {
        return b.length >= 4 && b[0] == 'P' && b[1] == 'K' && b[2] == 3 && b[3] == 4;
    }

    /** Un .xlsx renombrado desde .xlsm conserva vbaProject.bin dentro del zip. */
    private static boolean tieneMacros(byte[] contenido) {
        try (var zip = new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(contenido))) {
            java.util.zip.ZipEntry entrada;
            while ((entrada = zip.getNextEntry()) != null) {
                String n = entrada.getName().toLowerCase(Locale.ROOT);
                if (n.endsWith("vbaproject.bin") || n.contains("macrosheets/")) {
                    return true;
                }
            }
            return false;
        } catch (IOException e) {
            throw new ArchivoInvalidoException("El archivo .xlsx está dañado.");
        }
    }

    private static String extension(String nombre) {
        int punto = nombre.lastIndexOf('.');
        return punto < 0 ? "" : nombre.substring(punto + 1).toLowerCase(Locale.ROOT);
    }

    private static String limpiarNombre(String nombre) {
        if (nombre == null) {
            return "";
        }
        String base = nombre.replace('\\', '/');
        base = base.substring(base.lastIndexOf('/') + 1);
        return base.replaceAll("[^\\p{L}\\p{N} ._()-]", "_");
    }
}
