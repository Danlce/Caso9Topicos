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
<c:set var="tituloPagina" value="Estadísticas"/>
<%@ include file="fragmentos/layout_inicio.jspf" %>

<main class="container">
    <div class="es-encabezado">
        <h2 class="titulo-seccion">Estadísticas de la plataforma</h2>
        <p class="es-nota"><i class="bi bi-shield-lock"></i> Solo totales por universidad: no se muestran registros individuales ni información de títulos.</p>
    </div>

    <div class="es-fila">
        <%-- 1. Resumen de la plataforma --%>
        <section class="es-bloque">
            <div class="es-bloque-cab">
                <h3><i class="bi bi-diagram-3"></i> Resumen de la plataforma</h3>
            </div>
            <div class="es-cifras">
                <div class="es-cifra"><i class="bi bi-building-check"></i><strong>${universidadesActivas}</strong><span>Universidades activas</span></div>
                <div class="es-cifra"><i class="bi bi-building-slash"></i><strong>${universidadesInactivas}</strong><span>Universidades inactivas</span></div>
                <div class="es-cifra"><i class="bi bi-person-vcard"></i><strong>${total.graduados}</strong><span>Graduados</span></div>
                <div class="es-cifra"><i class="bi bi-people"></i><strong>${total.usuarios}</strong><span>Usuarios</span></div>
                <div class="es-cifra"><i class="bi bi-collection"></i><strong>${total.facultades}</strong><span>Facultades</span></div>
                <div class="es-cifra"><i class="bi bi-mortarboard"></i><strong>${total.carreras}</strong><span>Carreras</span></div>
            </div>
        </section>

        <%-- 2. Usuarios por rol --%>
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

    <%-- 3. Detalle por universidad --%>
    <section class="es-bloque">
        <div class="es-bloque-cab">
            <h3><i class="bi bi-bank"></i> Detalle por universidad</h3>
            <p>Totales de cada universidad registrada en la plataforma.</p>
        </div>
        <div class="tabla-container">
            <table class="tabla-clientes" id="tablaEstadisticas">
                <thead>
                <tr>
                    <th>Universidad</th>
                    <th class="num">Facultades</th>
                    <th class="num">Carreras</th>
                    <th class="num">Graduados</th>
                    <th class="num">Usuarios</th>
                </tr>
                </thead>
                <tbody>
                <c:forEach var="f" items="${filas}">
                    <tr>
                        <td class="es-uni"><strong><c:out value="${f.universidad}"/></strong><span class="sv-badge" data-estado="${f.estado}"><c:out value="${f.estado}"/></span></td>
                        <td class="num">${f.facultades}</td>
                        <td class="num">${f.carreras}</td>
                        <td class="num">${f.graduados}</td>
                        <td class="num">${f.usuarios}</td>
                    </tr>
                </c:forEach>
                </tbody>
                <tfoot>
                <tr class="es-total-fila">
                    <td>Total de la plataforma</td>
                    <td class="num">${total.facultades}</td>
                    <td class="num">${total.carreras}</td>
                    <td class="num">${total.graduados}</td>
                    <td class="num">${total.usuarios}</td>
                </tr>
                </tfoot>
            </table>
        </div>
    </section>
</main>

<%@ include file="fragmentos/layout_fin.jspf" %>
</body>
</html>
