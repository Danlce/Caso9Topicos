<%@ page contentType="text/html; charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Estadísticas - Títulos Universitarios</title>
    <%@ include file="fragmentos/head.jspf" %>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/estadisticas.css?v=4">
</head>
<body>
<%-- Administrador Local: solo la información de su universidad, incluida la emisión de títulos --%>
<c:set var="tituloPagina" value="Estadísticas"/>
<%@ include file="fragmentos/layout_inicio.jspf" %>

<main class="container">
    <c:choose>
    <c:when test="${empty universidad}">
        <section class="seccion">
            <h2 class="titulo-seccion">Estadísticas</h2>
            <p class="aviso-error" role="alert">Su cuenta no tiene una universidad asignada. Pida al Administrador General que se la asigne.</p>
        </section>
    </c:when>
    <c:otherwise>

    <div class="es-encabezado">
        <h2 class="titulo-seccion">Estadísticas de <c:out value="${universidad.nombre}"/></h2>
        <p class="es-nota"><i class="bi bi-shield-lock"></i> Solo se muestran totales de su universidad.</p>
    </div>

    <%-- 1. Emisión de títulos: cuántos hay y en qué estado están --%>
    <section class="es-bloque es-titulos">
        <div class="es-bloque-cab">
            <h3><i class="bi bi-patch-check"></i> Emisión de títulos</h3>
            <p>Cuántos títulos tiene su universidad y en qué etapa del proceso se encuentran.</p>
        </div>
        <div class="es-titulos-cuerpo">
            <div class="es-total">
                <strong>${totalTitulos}</strong>
                <span>títulos en total</span>
            </div>
            <div class="es-distribucion">
                <c:choose>
                    <c:when test="${totalTitulos gt 0}">
                        <div class="es-barra" role="img" aria-label="Distribución de títulos por estado">
                            <c:forEach var="e" items="${estados}">
                                <c:if test="${titulosPorEstado[e] gt 0}">
                                    <span class="es-e-${e}" style="width:${titulosPorEstado[e] * 100.0 / totalTitulos}%" title="${e}: ${titulosPorEstado[e]}"></span>
                                </c:if>
                            </c:forEach>
                        </div>
                    </c:when>
                    <c:otherwise><p class="es-vacio">Aún no hay títulos registrados.</p></c:otherwise>
                </c:choose>
                <div class="es-estados">
                    <c:forEach var="e" items="${estados}">
                        <div class="es-estado">
                            <span class="es-punto es-e-${e}"></span>
                            <strong>${titulosPorEstado[e]}</strong>
                            <span><c:out value="${e}"/>s</span>
                        </div>
                    </c:forEach>
                </div>
                <p class="es-ayuda">Pendiente: espera la firma del Rector · Devuelto: el Rector lo devolvió para corregir · Firmado y Emitido: ya se pueden verificar · Anulado: dejó de ser válido.</p>
            </div>
        </div>
        <div class="es-cifras es-cifras-titulos">
            <div class="es-cifra"><i class="bi bi-patch-check-fill"></i><strong>${titulosVigentes}</strong><span>Títulos vigentes (firmados y emitidos)</span></div>
            <div class="es-cifra"><i class="bi bi-hourglass-split"></i><strong>${titulosEnProceso}</strong><span>En proceso (pendientes y devueltos)</span></div>
            <div class="es-cifra"><i class="bi bi-x-octagon"></i><strong>${titulosPorEstado['Anulado']}</strong><span>Anulados</span></div>
        </div>
    </section>

    <div class="es-fila es-fila-pareja">
        <%-- 2. Títulos por carrera --%>
        <section class="es-bloque">
            <div class="es-bloque-cab">
                <h3><i class="bi bi-mortarboard"></i> Títulos por carrera</h3>
                <p>De la carrera con más títulos a la que menos tiene.</p>
            </div>
            <c:choose>
                <c:when test="${empty titulosPorCarrera}"><p class="es-vacio">Aún no hay títulos registrados.</p></c:when>
                <c:otherwise>
                    <ul class="es-barras">
                        <c:forEach var="c" items="${titulosPorCarrera}">
                            <li>
                                <span class="es-barras-etiqueta"><c:out value="${c.key}"/></span>
                                <span class="es-barras-pista"><span class="es-barras-relleno" style="width:${c.value * 100.0 / maxPorCarrera}%"></span></span>
                                <strong>${c.value}</strong>
                            </li>
                        </c:forEach>
                    </ul>
                </c:otherwise>
            </c:choose>
        </section>

        <%-- 3. Títulos por año de emisión --%>
        <section class="es-bloque">
            <div class="es-bloque-cab">
                <h3><i class="bi bi-calendar3"></i> Títulos por año de emisión</h3>
                <p>Según la fecha de emisión de cada título.</p>
            </div>
            <c:choose>
                <c:when test="${empty titulosPorAnio}"><p class="es-vacio">Aún no hay títulos registrados.</p></c:when>
                <c:otherwise>
                    <ul class="es-barras">
                        <c:forEach var="a" items="${titulosPorAnio}">
                            <li>
                                <span class="es-barras-etiqueta"><c:out value="${a.key}"/></span>
                                <span class="es-barras-pista"><span class="es-barras-relleno" style="width:${a.value * 100.0 / maxPorAnio}%"></span></span>
                                <strong>${a.value}</strong>
                            </li>
                        </c:forEach>
                    </ul>
                </c:otherwise>
            </c:choose>
        </section>
    </div>

    <div class="es-fila">
        <%-- 4. Resumen de la universidad --%>
        <section class="es-bloque">
            <div class="es-bloque-cab">
                <h3><i class="bi bi-diagram-3"></i> Resumen de la universidad</h3>
            </div>
            <div class="es-cifras">
                <div class="es-cifra"><i class="bi bi-collection"></i><strong>${totalFacultades}</strong><span>Facultades</span></div>
                <div class="es-cifra"><i class="bi bi-mortarboard"></i><strong>${totalCarreras}</strong><span>Carreras</span></div>
                <div class="es-cifra"><i class="bi bi-check2-circle"></i><strong>${carrerasActivas}</strong><span>Carreras activas</span></div>
                <div class="es-cifra"><i class="bi bi-person-vcard"></i><strong>${totalGraduados}</strong><span>Graduados</span></div>
                <div class="es-cifra"><i class="bi bi-people"></i><strong>${totalUsuarios}</strong><span>Usuarios</span></div>
            </div>
        </section>

        <%-- 5. Usuarios por rol --%>
        <section class="es-bloque">
            <div class="es-bloque-cab">
                <h3><i class="bi bi-person-badge"></i> Usuarios por rol</h3>
            </div>
            <ul class="es-roles">
                <c:forEach var="r" items="${usuariosPorRol}">
                    <li><span class="sv-badge" data-rol="${r.key}"><c:out value="${r.key}"/></span><strong>${r.value}</strong></li>
                </c:forEach>
            </ul>
        </section>
    </div>

    </c:otherwise>
    </c:choose>
</main>

<%@ include file="fragmentos/layout_fin.jspf" %>
</body>
</html>
