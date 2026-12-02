<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="esc" uri="/WEB-INF/tlds/escape.tld" %>
<%@ page contentType="text/html; charset=UTF-8" language="java" %>

<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Mi universidad - Equipo Maravilla</title>
    <%@ include file="fragmentos/head.jspf" %>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/mi_universidad.css?v=1">
</head>
<body>
<%-- Administrador Local: los datos de su universidad y, desde aquí, sus facultades y las carreras de cada una.
     No hay selector de universidad: solo existe la suya (el servidor lo vuelve a comprobar en cada operación). --%>
<c:set var="tituloPagina" value="Mi universidad"/>
<%@ include file="fragmentos/layout_inicio.jspf" %>

<main class="container">
    <c:if test="${not empty mensaje}"><p class="aviso-ok" role="status"><c:out value="${mensaje}"/></p></c:if>
    <c:if test="${not empty error}"><p class="aviso-error" role="alert"><c:out value="${error}"/></p></c:if>

    <c:choose>
    <c:when test="${empty universidad}">
        <section class="seccion">
            <h2 class="titulo-seccion">Mi universidad</h2>
            <p class="aviso-error" role="alert">Su cuenta no tiene una universidad asignada. Pida al Administrador General que se la asigne.</p>
        </section>
    </c:when>
    <c:otherwise>

    <%-- ============ Información de la universidad ============ --%>
    <section class="seccion">
        <div class="mu-ficha-cab">
            <div>
                <h2 class="titulo-seccion mu-nombre"><c:out value="${universidad.nombre}"/></h2>
                <span class="mu-sub"><c:out value="${universidad.tipo}"/></span>
                <span class="sv-badge" data-estado="${universidad.estado}"><c:out value="${universidad.estado}"/></span>
            </div>
            <div class="mu-cifras">
                <div class="mu-cifra"><strong>${facultades.size()}</strong><span>Facultades</span></div>
                <div class="mu-cifra"><strong>${carreras.size()}</strong><span>Carreras</span></div>
            </div>
        </div>
        <dl class="mu-datos">
            <div><dt><i class="bi bi-geo-alt" aria-hidden="true"></i> Direcci&oacute;n</dt><dd><c:out value="${universidad.direccion}" default="—"/></dd></div>
            <div><dt><i class="bi bi-telephone" aria-hidden="true"></i> Tel&eacute;fono</dt><dd><c:out value="${universidad.telefono}" default="—"/></dd></div>
            <div><dt><i class="bi bi-envelope" aria-hidden="true"></i> Correo</dt><dd><c:out value="${universidad.correo}" default="—"/></dd></div>
        </dl>
    </section>

    <%-- ============ Facultades y sus carreras ============ --%>
    <section class="seccion">
        <h2 class="titulo-seccion">Facultades y carreras</h2>
        <div class="controles">
            <button type="button" class="btn-primario" onclick="abrirModalFacultad()"><i class="bi bi-plus-lg" aria-hidden="true"></i> Agregar Facultad</button>
            <div class="filtros">
                <input type="text" id="buscarOferta" placeholder="Buscar facultad o carrera..." aria-label="Buscar facultad o carrera" style="min-width: 18rem;">
            </div>
        </div>

        <c:if test="${empty facultades}">
            <p class="no-datos">Su universidad todav&iacute;a no tiene facultades. Use &laquo;Agregar Facultad&raquo; para crear la primera.</p>
        </c:if>
        <p id="sinResultadosOferta" class="no-datos oculto">Ninguna facultad ni carrera coincide con la b&uacute;squeda.</p>

        <c:forEach var="facultad" items="${facultades}">
            <c:set var="susCarreras" value="${carrerasPorFacultad[facultad.idFacultad]}"/>
            <article class="mu-facultad" data-facultad="${facultad.idFacultad}">
                <header class="mu-fac-cab">
                    <div class="mu-fac-info">
                        <h3 class="mu-fac-nombre"><i class="bi bi-collection" aria-hidden="true"></i> <c:out value="${facultad.nombre}"/></h3>
                        <span class="mu-fac-rector"><i class="bi bi-person-badge" aria-hidden="true"></i> Rector: <c:out value="${facultad.rector.nombre}" default="Sin rector"/></span>
                    </div>
                    <div class="mu-acciones">
                        <button type="button" class="logout"
                                onclick="abrirModalEditarFacultad('${esc:js(facultad.idFacultad)}', '${esc:js(facultad.nombre)}', '${esc:js(facultad.rector.idUsuario)}')">
                            <i class="bi bi-pencil-square" aria-hidden="true"></i> Editar
                        </button>
                        <button type="button" class="logout btn-peligro"
                                onclick="eliminarFacultad('${esc:js(facultad.nombre)}', '${esc:js(facultad.idFacultad)}')">
                            <i class="bi bi-trash3" aria-hidden="true"></i> Eliminar
                        </button>
                    </div>
                </header>

                <div class="mu-fac-cuerpo">
                    <div class="mu-carreras-cab">
                        <strong>Carreras (${susCarreras.size()})</strong>
                        <button type="button" class="btn-primario mu-btn-chico"
                                onclick="abrirModalCarrera('${esc:js(facultad.idFacultad)}', '${esc:js(facultad.nombre)}')">
                            <i class="bi bi-plus-lg" aria-hidden="true"></i> Agregar Carrera
                        </button>
                    </div>
                    <c:choose>
                    <c:when test="${empty susCarreras}">
                        <p class="mu-sin-carreras">Esta facultad todav&iacute;a no tiene carreras.</p>
                    </c:when>
                    <c:otherwise>
                    <div class="tabla-container">
                        <table class="tabla-clientes">
                            <thead>
                            <tr>
                                <th>ID</th>
                                <th>Nombre</th>
                                <th>Duraci&oacute;n</th>
                                <th>Grado</th>
                                <th>Modalidad</th>
                                <th>Estado</th>
                                <th>Opciones</th>
                            </tr>
                            </thead>
                            <tbody>
                            <c:forEach var="carrera" items="${susCarreras}">
                                <tr class="mu-fila-carrera">
                                    <td><c:out value="${carrera.idCarrera}"/></td>
                                    <td class="mu-carrera-nombre"><c:out value="${carrera.nombre}"/></td>
                                    <td>${carrera.duracionAnos} a&ntilde;os</td>
                                    <td><c:out value="${carrera.grado}"/></td>
                                    <td><c:out value="${carrera.modalidad}"/></td>
                                    <td><span class="sv-badge" data-estado="${carrera.estado}"><c:out value="${carrera.estado}"/></span></td>
                                    <td>
                                        <button type="button" class="logout"
                                                onclick="abrirModalEditarCarrera('${esc:js(carrera.idCarrera)}', '${esc:js(carrera.nombre)}', '${esc:js(carrera.duracionAnos)}', '${esc:js(carrera.grado)}', '${esc:js(carrera.modalidad)}', '${esc:js(carrera.estado)}', '${esc:js(facultad.idFacultad)}')">
                                            <i class="bi bi-pencil-square" aria-hidden="true"></i> Editar
                                        </button>
                                        <button type="button" class="logout btn-peligro"
                                                onclick="eliminarCarrera('${esc:js(carrera.idCarrera)}', '${esc:js(carrera.nombre)}')">
                                            <i class="bi bi-trash3" aria-hidden="true"></i> Eliminar
                                        </button>
                                    </td>
                                </tr>
                            </c:forEach>
                            </tbody>
                        </table>
                    </div>
                    </c:otherwise>
                    </c:choose>
                </div>
            </article>
        </c:forEach>
    </section>

    </c:otherwise>
    </c:choose>
</main>

<c:if test="${not empty universidad}">
<%-- ============ MODAL NUEVA FACULTAD (sin selector de universidad: queda en la suya) ============ --%>
<div id="modalFacultad" class="modal">
    <div class="modal-content">
        <span class="close" onclick="cerrarModalFacultad()">&times;</span>
        <h2 id="tituloModalFacultad">Nueva Facultad</h2>

        <form id="formFacultad" action="${pageContext.request.contextPath}/facultades" method="post">
            <div class="form-grupo">
                <label for="nombreFacultad">Nombre de la facultad *</label>
                <input type="text" id="nombreFacultad" name="nombre" placeholder="Ej. Facultad de Ingenier&iacute;a" maxlength="150" required>
            </div>

            <div class="form-grupo">
                <label for="rectorFacultad">Rector de la facultad *</label>
                <select id="rectorFacultad" name="idRector" required>
                    <option value="">Seleccionar rector</option>
                    <c:forEach var="rector" items="${rectores}">
                        <option value="${rector.idUsuario}"><c:out value="${rector.nombre}"/> (<c:out value="${rector.correo}"/>)</option>
                    </c:forEach>
                    <%-- Si ningún rector existente corresponde a la facultad, se crea aquí mismo --%>
                    <option value="nuevo">+ Crear nuevo rector</option>
                </select>
            </div>

            <%-- Datos del nuevo Rector (solo si se eligió «Crear nuevo rector») --%>
            <div id="nuevoRector" style="display: none;">
                <div class="form-grupo">
                    <label for="rectorNombre">Nombre del nuevo rector *</label>
                    <input type="text" id="rectorNombre" name="rectorNombre" maxlength="150">
                </div>
                <div class="form-grupo">
                    <label for="rectorCorreo">Correo del nuevo rector *</label>
                    <input type="email" id="rectorCorreo" name="rectorCorreo" maxlength="150">
                </div>
                <div class="form-grupo">
                    <label for="rectorClave">Contrase&ntilde;a inicial *</label>
                    <input type="password" id="rectorClave" name="rectorClave" autocomplete="new-password"
                           minlength="8" maxlength="72" title="Al menos 8 caracteres, con una mayúscula, una minúscula, un número y un carácter especial" pattern="(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[^A-Za-z0-9\s]).{8,72}">
                    <small>El rector deber&aacute; cambiarla en su primer inicio de sesi&oacute;n.</small>
                </div>
            </div>

            <div class="form-botones">
                <button type="button" class="btn-cancelar" onclick="cerrarModalFacultad()">Cancelar</button>
                <button type="submit" class="btn-primario">Guardar Facultad</button>
            </div>
        </form>
    </div>
</div>

<%-- ============ MODAL EDITAR FACULTAD ============ --%>
<div id="modalEditarFacultad" class="modal">
    <div class="modal-content">
        <span class="close" onclick="cerrarModalEditarFacultad()">&times;</span>
        <h2>Editar Facultad</h2>

        <form id="formEditarFacultad" action="${pageContext.request.contextPath}/facultades/editar" method="post">
            <input type="hidden" id="editarIdFacultad" name="idFacultad">

            <div class="form-grupo">
                <label for="editarNombreFacultad">Nombre de la facultad *</label>
                <input type="text" id="editarNombreFacultad" name="nombre" maxlength="150" required>
            </div>

            <div class="form-grupo">
                <label for="editarRectorFacultad">Rector *</label>
                <select id="editarRectorFacultad" name="idRector" required>
                    <option value="">Seleccionar rector</option>
                    <c:forEach var="rector" items="${rectores}">
                        <option value="${rector.idUsuario}"><c:out value="${rector.nombre}"/> (<c:out value="${rector.correo}"/>)</option>
                    </c:forEach>
                </select>
            </div>

            <div class="form-botones">
                <button type="button" class="btn-cancelar" onclick="cerrarModalEditarFacultad()">Cancelar</button>
                <button type="submit" class="btn-primario">Guardar cambios</button>
            </div>
        </form>
    </div>
</div>

<%-- ============ MODAL NUEVA CARRERA (se abre desde su facultad: ya sabe a cuál pertenece) ============ --%>
<div id="modalCarrera" class="modal">
    <div class="modal-content">
        <span class="close" onclick="cerrarModalCarrera()">&times;</span>
        <h2 id="tituloModalCarrera">Nueva Carrera</h2>
        <p class="mu-contexto"><i class="bi bi-collection" aria-hidden="true"></i> Facultad: <strong id="nombreFacultadCarrera"></strong></p>

        <form id="formCarrera" action="${pageContext.request.contextPath}/carreras" method="post">
            <input type="hidden" id="facultadCarrera" name="idFacultad">

            <div class="form-row">
                <div class="form-grupo">
                    <label for="nombreCarrera">Nombre de la carrera *</label>
                    <input type="text" id="nombreCarrera" name="nombre" placeholder="Ej. Ingenier&iacute;a de Sistemas" maxlength="150" required>
                </div>
                <div class="form-grupo">
                    <label for="duracionAnos">Duraci&oacute;n (a&ntilde;os) *</label>
                    <input type="number" id="duracionAnos" name="duracionAnos" min="1" max="10" required>
                </div>
            </div>

            <div class="form-row">
                <div class="form-grupo">
                    <label for="grado">Grado acad&eacute;mico *</label>
                    <select id="grado" name="grado" required>
                        <option value="">Seleccionar grado</option>
                        <option value="Licenciatura">Licenciatura</option>
                        <option value="Ingeniería">Ingenier&iacute;a</option>
                        <option value="Maestría">Maestr&iacute;a</option>
                        <option value="Doctorado">Doctorado</option>
                        <option value="Técnico">T&eacute;cnico</option>
                    </select>
                </div>
                <div class="form-grupo">
                    <label for="modalidad">Modalidad *</label>
                    <select id="modalidad" name="modalidad" required>
                        <option value="">Seleccionar modalidad</option>
                        <option value="Presencial">Presencial</option>
                        <option value="Virtual">Virtual</option>
                        <option value="Híbrida">H&iacute;brida</option>
                    </select>
                </div>
            </div>

            <div class="form-grupo">
                <label for="estadoCarrera">Estado *</label>
                <select id="estadoCarrera" name="estado" required>
                    <option value="Activa" selected>Activa</option>
                    <option value="Inactiva">Inactiva</option>
                </select>
            </div>

            <div class="form-botones">
                <button type="button" class="btn-cancelar" onclick="cerrarModalCarrera()">Cancelar</button>
                <button type="submit" class="btn-primario">Guardar Carrera</button>
            </div>
        </form>
    </div>
</div>

<%-- ============ MODAL EDITAR CARRERA ============ --%>
<div id="modalEditarCarrera" class="modal">
    <div class="modal-content">
        <span class="close" onclick="cerrarModalEditarCarrera()">&times;</span>
        <h2 id="tituloModalEditarCarrera">Editar Carrera</h2>

        <form id="formEditarCarrera" action="${pageContext.request.contextPath}/carreras/editar" method="post">
            <input type="hidden" id="editarIdCarrera" name="idCarrera">

            <div class="form-row">
                <div class="form-grupo">
                    <label for="editarNombreCarrera">Nombre de la carrera *</label>
                    <input type="text" id="editarNombreCarrera" name="nombre" maxlength="150" required>
                </div>
                <div class="form-grupo">
                    <label for="editarDuracionAnos">Duraci&oacute;n (a&ntilde;os) *</label>
                    <input type="number" id="editarDuracionAnos" name="duracionAnos" min="1" max="10" required>
                </div>
            </div>

            <div class="form-row">
                <div class="form-grupo">
                    <label for="editarGrado">Grado acad&eacute;mico *</label>
                    <select id="editarGrado" name="grado" required>
                        <option value="Licenciatura">Licenciatura</option>
                        <option value="Ingeniería">Ingenier&iacute;a</option>
                        <option value="Maestría">Maestr&iacute;a</option>
                        <option value="Doctorado">Doctorado</option>
                        <option value="Técnico">T&eacute;cnico</option>
                    </select>
                </div>
                <div class="form-grupo">
                    <label for="editarModalidad">Modalidad *</label>
                    <select id="editarModalidad" name="modalidad" required>
                        <option value="Presencial">Presencial</option>
                        <option value="Virtual">Virtual</option>
                        <option value="Híbrida">H&iacute;brida</option>
                    </select>
                </div>
            </div>

            <div class="form-row">
                <div class="form-grupo">
                    <label for="editarEstadoCarrera">Estado *</label>
                    <select id="editarEstadoCarrera" name="estado" required>
                        <option value="Activa">Activa</option>
                        <option value="Inactiva">Inactiva</option>
                    </select>
                </div>
                <div class="form-grupo">
                    <label for="editarFacultadCarrera">Facultad *</label>
                    <select id="editarFacultadCarrera" name="idFacultad" required>
                        <c:forEach var="facultad" items="${facultades}">
                            <option value="${facultad.idFacultad}"><c:out value="${facultad.nombre}"/></option>
                        </c:forEach>
                    </select>
                </div>
            </div>

            <div class="form-botones">
                <button type="button" class="btn-cancelar" onclick="cerrarModalEditarCarrera()">Cancelar</button>
                <button type="submit" class="btn-primario">Guardar Cambios</button>
            </div>
        </form>
    </div>
</div>
</c:if>

<%@ include file="fragmentos/layout_fin.jspf" %>

<script>
    const contextPath = "${pageContext.request.contextPath}";
</script>
<script src="${pageContext.request.contextPath}/js/mi_universidad.js"></script>
<script src="${pageContext.request.contextPath}/js/ver_clave.js"></script>
</body>
</html>
