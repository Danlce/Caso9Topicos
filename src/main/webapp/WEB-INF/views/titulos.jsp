<%@ page contentType="text/html; charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="esc" uri="/WEB-INF/tlds/escape.tld" %>

<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">

    <title>Títulos - Equipo Maravilla</title>

    <%@ include file="fragmentos/head.jspf" %>

</head>

<body>

<c:set var="tituloPagina" value="Títulos"/>
<%@ include file="fragmentos/layout_inicio.jspf" %>

<main class="container">
    <section class="seccion">

        <h2 class="titulo-seccion">Gestión de Títulos</h2>
        <c:if test="${not empty mensaje}">
            <p id="mensajeTitulos" role="status" style="background:#e3f6e8;color:#1b5e20;padding:10px 14px;border-radius:8px;margin-bottom:14px;"><c:out value="${mensaje}"/></p>
        </c:if>
        <c:if test="${not empty error}">
            <p id="errorTitulos" role="alert" style="background:#fbe3e3;color:#9b1c1c;padding:10px 14px;border-radius:8px;margin-bottom:14px;"><c:out value="${error}"/></p>
        </c:if>

        <div class="controles">

            <%-- El Secretario prepara los títulos; el Rector los firma o devuelve; el Administrador Local solo consulta --%>
            <c:choose>
                <c:when test="${sessionScope.tipoUsuario eq 'Secretario'}">
                    <div style="display:flex; gap:10px; flex-wrap:wrap;">
                        <button type="button"
                                class="btn-primario"
                                onclick="abrirModalTitulo()"><i class="bi bi-plus-lg" aria-hidden="true"></i> Agregar Título
                        </button>
                        <%-- Titulación sin proceso individual: un título Pendiente a cada graduado que aún no tenga uno --%>
                        <form action="${pageContext.request.contextPath}/titulos/titular-todos" method="post" style="margin:0"
                              onsubmit="return confirm('Se creará un título pendiente de firma para ${graduadosSinTitulo} graduado(s) sin título. Los que ya tienen título no se duplican. ¿Continuar?');">
                            <button type="submit" id="btnTitularTodos" class="btn-primario"
                                    ${graduadosSinTitulo == 0 ? 'disabled title="Todos los graduados ya tienen su título"' : ''}><i class="bi bi-plus-lg" aria-hidden="true"></i> Titular graduados sin título (${graduadosSinTitulo})
                            </button>
                        </form>
                    </div>
                </c:when>
                <c:otherwise>
                    <span></span><%-- mantiene los filtros alineados a la derecha --%>
                </c:otherwise>
            </c:choose>
            <div class="filtros">
                <select id="filtroColumna">
                    <option value="">Seleccionar columna</option>
                    <option value="0">ID</option>
                    <option value="1">Graduado</option>
                    <option value="2">Universidad</option>
                    <option value="3">Carrera</option>
                    <option value="4">Fecha de emisión</option>
                    <option value="5">Estado</option>
                    <option value="6">Código de verificación</option>
                </select>

                <input type="text"
                       id="buscarTitulo"
                       placeholder="Escribe para buscar..."
                       style="width: 400px;">
            </div>
        </div>

        <div class="tabla-container">
            <table class="tabla-clientes" id="tablaTitulos">
                <thead>
                    <tr>
                        <th>ID</th>
                        <th>Graduado</th>
                        <th>Universidad</th>
                        <th>Carrera</th>
                        <th>Fecha de emisión</th>
                        <th>Estado</th>
                        <th>Código de verificación</th>
                        <th>Opciones</th>
                    </tr>
                </thead>
                <tbody>
                    <c:forEach var="titulo" items="${titulos}">
                        <c:set var="firmable" value="${titulo.estado eq 'Pendiente'}"/>
                        <c:set var="emitido" value="${titulo.estado eq 'Firmado' or titulo.estado eq 'Emitido'}"/>
                        <tr>
                            <td><c:out value="${titulo.idTitulo}"/></td>
                            <td><c:out value="${titulo.graduado.nombre}"/></td>
                            <td><c:out value="${titulo.universidad.nombre}"/></td>
                            <td><c:out value="${titulo.carrera}"/></td>
                            <td><c:out value="${titulo.fecha_emision}"/></td>
                            <td>
                                <span class="sv-badge" data-estado="${titulo.estado}"><c:out value="${titulo.estado}"/></span>
                                <c:if test="${titulo.estado eq 'Devuelto' and not empty titulo.motivoDevolucion}">
                                    <div class="motivo-devolucion">Motivo: <c:out value="${titulo.motivoDevolucion}"/></div>
                                </c:if>
                            </td>
                            <td><c:out value="${titulo.codigo_verificacion}"/></td>

                            <td>
                                <div class="acciones-titulo">
                                    <%-- Secretario: corrige y reenvía los pendientes o devueltos; anula los firmados --%>
                                    <c:if test="${sessionScope.tipoUsuario eq 'Secretario'}">
                                        <c:if test="${titulo.estado eq 'Pendiente' or titulo.estado eq 'Devuelto'}">
                                            <button type="button"
                                                    class="logout"
                                                    onclick="abrirModalEditarTitulo(this)"
                                                    data-id="${titulo.idTitulo}"
                                                    data-graduado="${titulo.graduado.idGraduado}"
                                                    data-universidad="${titulo.universidad.idUniversidad}"
                                                    data-carrera="<c:out value='${titulo.carrera}'/>"
                                                    data-fecha="<c:out value='${titulo.fecha_emision}'/>"
                                                    data-estado="Pendiente">
                                                ${titulo.estado eq 'Devuelto' ? 'Corregir' : 'Editar'}
                                            </button>
                                            <form action="${pageContext.request.contextPath}/titulos/eliminar"
                                                  method="post"
                                                  onsubmit="return confirm('¿Estás seguro de que deseas eliminar este título?');">
                                                <input type="hidden" name="id" value="${titulo.idTitulo}">
                                                <button type="submit" class="logout btn-peligro"><i class="bi bi-trash3" aria-hidden="true"></i> Eliminar</button>
                                            </form>
                                        </c:if>
                                        <c:if test="${emitido}">
                                            <form action="${pageContext.request.contextPath}/titulos/editar"
                                                  method="post"
                                                  onsubmit="return confirm('¿Anular este título? Dejará de ser válido en el portal público.');">
                                                <input type="hidden" name="idTitulo" value="${titulo.idTitulo}">
                                                <input type="hidden" name="idGraduado" value="${titulo.graduado.idGraduado}">
                                                <input type="hidden" name="idUniversidad" value="${titulo.universidad.idUniversidad}">
                                                <input type="hidden" name="carrera" value="<c:out value='${titulo.carrera}'/>">
                                                <input type="hidden" name="fecha_emision" value="<c:out value='${titulo.fecha_emision}'/>">
                                                <input type="hidden" name="estado" value="Anulado">
                                                <button type="submit" class="logout btn-peligro"><i class="bi bi-slash-circle" aria-hidden="true"></i> Anular</button>
                                            </form>
                                        </c:if>
                                    </c:if>

                                    <%-- Revisión del diploma antes de firmar (vista previa con marca BORRADOR) --%>
                                    <c:if test="${(sessionScope.tipoUsuario eq 'Secretario' or sessionScope.tipoUsuario eq 'Rector')
                                                  and (titulo.estado eq 'Pendiente' or titulo.estado eq 'Devuelto')}">
                                        <a class="logout" style="text-decoration:none; display:inline-block;" target="_blank" rel="noopener"
                                           href="${pageContext.request.contextPath}/titulos/${titulo.idTitulo}/vista-previa"><i class="bi bi-eye" aria-hidden="true"></i> Vista previa</a>
                                    </c:if>

                                    <%-- Rector: firma o devuelve los pendientes de su universidad --%>
                                    <c:if test="${sessionScope.tipoUsuario eq 'Rector' and firmable}">
                                        <button type="button" class="logout btn-exito"
                                                onclick="abrirModalFirma('${esc:js(titulo.idTitulo)}')"><i class="bi bi-pen" aria-hidden="true"></i> Firmar</button>
                                        <button type="button" class="logout"
                                                onclick="abrirModalDevolver('${esc:js(titulo.idTitulo)}')"><i class="bi bi-arrow-return-left" aria-hidden="true"></i> Devolver</button>
                                    </c:if>

                                    <%-- PDF oficial firmado y verificación de su integridad en el portal público --%>
                                    <c:if test="${emitido}">
                                        <a class="logout" style="text-decoration:none; display:inline-block;"
                                           href="${pageContext.request.contextPath}/titulos/${titulo.idTitulo}/pdf"><i class="bi bi-file-earmark-pdf" aria-hidden="true"></i> PDF</a>
                                        <a class="logout" style="text-decoration:none; display:inline-block;" target="_blank" rel="noopener"
                                           href="${pageContext.request.contextPath}/verificar/${titulo.codigo_verificacion}"><i class="bi bi-patch-check" aria-hidden="true"></i> Verificar</a>
                                    </c:if>
                                    <%-- HU-09-01: historial del título (Administrador Local) --%>
                                    <c:if test="${sessionScope.tipoUsuario eq 'Administrador Local'}">
                                        <a class="logout" style="text-decoration:none; display:inline-block;"
                                           href="${pageContext.request.contextPath}/auditoria?entidad=T%C3%ADtulo&amp;idElemento=${titulo.idTitulo}"><i class="bi bi-clock-history" aria-hidden="true"></i> Historial</a>
                                    </c:if>
                                </div>
                            </td>
                        </tr>
                    </c:forEach>
                </tbody>
            </table>
        </div>
    </section>
</main>

<!-- MODAL NUEVO TÍTULO -->
<div id="modalTitulo" class="modal">
    <div class="modal-content">

        <span class="close"
              onclick="cerrarModalTitulo()">&times;</span>

        <h2>Nuevo Título</h2>

        <form id="formTitulo"
              action="${pageContext.request.contextPath}/titulos"
              method="post">

            <div class="form-grupo">
                <label for="graduadoTitulo">Graduado *</label>
                <select id="graduadoTitulo" name="idGraduado" required>
                    <option value="">Seleccionar graduado</option>

                    <c:forEach var="graduado" items="${graduados}">
                        <option value="${graduado.idGraduado}"
                                data-universidad="${graduado.universidad.idUniversidad}"
                                data-carrera="<c:out value='${graduado.carrera}'/>">
                            <c:out value="${graduado.nombre}"/>
                            — <c:out value="${graduado.documento}"/>
                        </option>
                    </c:forEach>
                </select>
            </div>

            <label for="universidadNuevo">Universidad:</label>
            <div class="form-grupo">
				<select id="universidadNuevo" name="idUniversidad" required>
				    <option value="">Seleccione una universidad</option>
				    <c:forEach var="universidad" items="${universidades}">
				        <option value="${universidad.idUniversidad}">
				            <c:out value="${universidad.nombre}"/>
				        </option>
				    </c:forEach>
				</select>
			</div>
			
			<label for="carreraNuevo">Carrera:</label>
			<div class="form-grupo">
				<select id="carreraNuevo" name="carrera" required disabled>
				    <option value="">Primero seleccione una universidad</option>
				    <c:forEach var="carrera" items="${carreras}">
				        <option value="${carrera.nombre}"
				                data-universidad="${carrera.facultad.universidad.idUniversidad}">
				            <c:out value="${carrera.nombre}"/>
				        </option>
				    </c:forEach>
				</select>
			</div>

            <div class="form-grupo">
                <label for="fechaEmision">Fecha de emisión *</label>

                <div class="campo-fecha-hoy">
                    <input type="date"
                           id="fechaEmision"
                           name="fecha_emision"
                           required>
                    <button type="button"
                            id="btnFechaHoy"
                            class="btn-cancelar"
                            title="Poner la fecha de hoy"
                            onclick="ponerFechaHoy()">
                        <i class="bi bi-calendar-check" aria-hidden="true"></i> Hoy
                    </button>
                </div>
            </div>

            <%-- Un título nuevo queda Pendiente de la firma del Rector (lo fija el servidor) --%>
            <input type="hidden" id="estadoTitulo" name="estado" value="Pendiente">

            <div class="form-botones">
                <button type="button"
                        class="btn-cancelar"
                        onclick="cerrarModalTitulo()">
                    Cancelar
                </button>
                <button type="submit" class="btn-primario">
                    Guardar Título
                </button>
            </div>
        </form>
    </div>
</div>

<!-- MODAL EDITAR TÍTULO -->
<div id="modalEditarTitulo" class="modal">
    <div class="modal-content">

        <span class="close"
              onclick="cerrarModalEditarTitulo()">&times;</span>

        <h2>Editar Título</h2>
        <form id="formEditarTitulo"
              action="${pageContext.request.contextPath}/titulos/editar"
              method="post">

            <input type="hidden" id="editarIdTitulo" name="idTitulo">

            <div class="form-grupo">
                <label for="editarGraduadoTitulo">Graduado *</label>
                <select id="editarGraduadoTitulo"
                        name="idGraduado"
                        required>
                    <option value="">Seleccionar graduado</option>

                    <c:forEach var="graduado" items="${graduados}">
                        <option value="${graduado.idGraduado}">
                            <c:out value="${graduado.nombre}"/>
                            — <c:out value="${graduado.documento}"/>
                        </option>
                    </c:forEach>
                </select>
            </div>

			<div class="form-grupo">
	            <label for="universidadEditar">Universidad:</label>
				<select id="universidadEditar" name="idUniversidad" required>
				    <option value="">Seleccione una universidad</option>
				    <c:forEach var="universidad" items="${universidades}">
				        <option value="${universidad.idUniversidad}">
				            <c:out value="${universidad.nombre}"/>
				        </option>
				    </c:forEach>
				</select>
			</div>
			
			<div class="form-grupo">
				<label for="carreraEditar">Carrera:</label>
				<select id="carreraEditar" name="carrera" required disabled>
				    <option value="">Primero seleccione una universidad</option>
				    <c:forEach var="carrera" items="${carreras}">
				        <option value="${carrera.nombre}"
				                data-universidad="${carrera.facultad.universidad.idUniversidad}">
				            <c:out value="${carrera.nombre}"/>
				        </option>
				    </c:forEach>
				</select>
			</div>

            <div class="form-grupo">
                <label for="editarFechaEmision">Fecha de emisión *</label>

                <input type="date"
                       id="editarFechaEmision"
                       name="fecha_emision"
                       required>
            </div>

            <div class="form-grupo">
                <label for="editarEstadoTitulo">Estado *</label>

                <select id="editarEstadoTitulo"
                        name="estado"
                        required>
                    <option value="Pendiente">Pendiente (enviar al Rector para firma)</option>
                    <option value="Anulado">Anulado</option>
                </select>
            </div>

            <div class="form-botones">
                <button type="button"
                        class="btn-cancelar"
                        onclick="cerrarModalEditarTitulo()">
                    Cancelar
                </button>

                <button type="submit" class="btn-primario">
                    Guardar Cambios
                </button>
            </div>
        </form>
    </div>
</div>


<!-- MODAL PARA FIRMAR TITULO -->
<div id="modalFirma" class="modal">
    <div class="modal-content modal-firma">

        <span class="close" onclick="cerrarModalFirma()">&times;</span>

        <h2>Firmar título</h2>
        <p>Dibuja tu firma en el recuadro inferior.</p>

        <form id="formFirma"
              action="${pageContext.request.contextPath}/titulos/firmar"
              method="post">
            <input type="hidden"
		       name="${_csrf.parameterName}"
		       value="${_csrf.token}">

            <input type="hidden"
                   id="firmaIdTitulo"
                   name="idTitulo">

            <input type="hidden"
                   id="firmaBase64"
                   name="firmaBase64">

            <div class="lienzo-firma">
                <canvas id="canvasFirma"></canvas>
            </div>

            <div class="form-botones botones-firma">
                <button type="button"
                        class="btn-cancelar"
                        onclick="limpiarFirma()">
                    Borrar firma
                </button>

                <button type="button"
                        class="btn-cancelar"
                        onclick="cerrarModalFirma()">
                    Cancelar
                </button>

                <button type="submit" class="btn-primario">
                    Guardar firma
                </button>
            </div>
        </form>
    </div>
</div>

<%@ include file="fragmentos/layout_fin.jspf" %>

<c:if test="${sessionScope.tipoUsuario eq 'Rector'}">
<!-- MODAL DEVOLVER TÍTULO (Rector) -->
<div id="modalDevolver" class="modal">
    <div class="modal-content">
        <span class="close" onclick="cerrarModalDevolver()">&times;</span>
        <h2>Devolver título al Secretario</h2>
        <form action="${pageContext.request.contextPath}/titulos/devolver" method="post">
            <input type="hidden" id="devolverIdTitulo" name="idTitulo">
            <div class="form-grupo">
                <label for="motivoDevolucion">Motivo de la devolución *</label>
                <textarea id="motivoDevolucion" name="motivo" rows="4" maxlength="500" required
                          placeholder="Indique qué debe corregirse (por ejemplo, el nombre de la carrera)"></textarea>
            </div>
            <div class="form-botones">
                <button type="button" class="btn-cancelar" onclick="cerrarModalDevolver()">Cancelar</button>
                <button type="submit" class="btn-primario">Devolver</button>
            </div>
        </form>
    </div>
</div>
<script>
    function abrirModalDevolver(id) {
        document.getElementById("devolverIdTitulo").value = id;
        document.getElementById("motivoDevolucion").value = "";
        document.getElementById("modalDevolver").style.display = "flex";
    }
    function cerrarModalDevolver() {
        document.getElementById("modalDevolver").style.display = "none";
    }
</script>
</c:if>

<script>
    const contextPath = "${pageContext.request.contextPath}";
</script>

<script src="${pageContext.request.contextPath}/js/titulos.js"></script>

</body>
</html>