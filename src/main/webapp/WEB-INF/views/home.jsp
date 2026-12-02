<%@ page contentType="text/html; charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>

<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Inicio - SIVETU</title>
    <%@ include file="fragmentos/head.jspf" %>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/home.css?v=3">
</head>
<body>
<c:set var="tituloPagina" value="Inicio"/>
<%@ include file="fragmentos/layout_inicio.jspf" %>

    <%-- Resumen de lo que hace cada rol (los permisos se validan en el servidor).
         Solo se muestran accesos a los módulos de cada rol; no hay cifras inventadas. --%>
    <main class="container">
        <section class="bienvenida">
            <div>
                <p class="bienvenida-etiqueta">Panel de SIVETU</p>
                <h2>Bienvenido(a)</h2>
                <p class="bienvenida-correo"><c:out value="${sessionScope.correo}"/></p>
                <p>Rol: <span class="sv-badge" data-rol="${sessionScope.tipoUsuario}"><c:out value="${sessionScope.tipoUsuario}"/></span></p>
                <c:choose>
                    <c:when test="${sessionScope.tipoUsuario eq 'Administrador General'}">
                        <p>Registre universidades y sus Administradores Locales, consulte las estadísticas de la plataforma y la auditoría general.</p>
                    </c:when>
                    <c:when test="${sessionScope.tipoUsuario eq 'Administrador Local'}">
                        <p>Configure las facultades y carreras de su universidad, cree las cuentas de sus usuarios y supervise la emisión de títulos.</p>
                    </c:when>
                    <c:when test="${sessionScope.tipoUsuario eq 'Secretario'}">
                        <p>Registre o importe los graduados, prepare los títulos y corrija los que el Rector le devuelva.</p>
                    </c:when>
                    <c:when test="${sessionScope.tipoUsuario eq 'Rector'}">
                        <p>Revise los títulos pendientes de su universidad: fírmelos o devuélvalos indicando el motivo.</p>
                    </c:when>
                </c:choose>
            </div>
            <i class="bi bi-mortarboard-fill bienvenida-icono" aria-hidden="true"></i>
        </section>

        <h3 class="accesos-titulo">Accesos rápidos</h3>
        <div class="accesos">
            <c:if test="${sessionScope.tipoUsuario eq 'Administrador General'}">
                <a class="acceso" href="${pageContext.request.contextPath}/universidades"><i class="bi bi-bank"></i><strong>Universidades</strong><span>Registre universidades y sus Administradores Locales.</span></a>
                <a class="acceso" href="${pageContext.request.contextPath}/usuarios"><i class="bi bi-people"></i><strong>Usuarios</strong><span>Gestione las cuentas de administración.</span></a>
                <a class="acceso" href="${pageContext.request.contextPath}/estadisticas"><i class="bi bi-bar-chart-line"></i><strong>Estadísticas</strong><span>Totales de la plataforma.</span></a>
                <a class="acceso" href="${pageContext.request.contextPath}/auditoria"><i class="bi bi-journal-text"></i><strong>Auditoría</strong><span>Historial de operaciones del sistema.</span></a>
            </c:if>
            <c:if test="${sessionScope.tipoUsuario eq 'Administrador Local'}">
                <a class="acceso" href="${pageContext.request.contextPath}/universidades"><i class="bi bi-building"></i><strong>Mi universidad</strong><span>Datos de su universidad, sus facultades y carreras.</span></a>
                <a class="acceso" href="${pageContext.request.contextPath}/usuarios"><i class="bi bi-people"></i><strong>Usuarios</strong><span>Cree las cuentas de su universidad.</span></a>
                <a class="acceso" href="${pageContext.request.contextPath}/titulos"><i class="bi bi-patch-check"></i><strong>Títulos</strong><span>Supervise la emisión de títulos.</span></a>
                <a class="acceso" href="${pageContext.request.contextPath}/estadisticas"><i class="bi bi-bar-chart-line"></i><strong>Estadísticas</strong><span>Cifras y emisión de títulos de su universidad.</span></a>
                <a class="acceso" href="${pageContext.request.contextPath}/auditoria"><i class="bi bi-journal-text"></i><strong>Auditoría</strong><span>Historial de su universidad.</span></a>
            </c:if>
            <c:if test="${sessionScope.tipoUsuario eq 'Secretario'}">
                <a class="acceso" href="${pageContext.request.contextPath}/graduados"><i class="bi bi-person-vcard"></i><strong>Graduados</strong><span>Registre y edite graduados.</span></a>
                <a class="acceso" href="${pageContext.request.contextPath}/graduados/carga-masiva"><i class="bi bi-cloud-arrow-up"></i><strong>Carga masiva</strong><span>Importe graduados desde CSV o Excel.</span></a>
                <a class="acceso" href="${pageContext.request.contextPath}/titulos"><i class="bi bi-patch-check"></i><strong>Títulos</strong><span>Prepare los títulos y corrija los devueltos.</span></a>
            </c:if>
            <c:if test="${sessionScope.tipoUsuario eq 'Rector'}">
                <a class="acceso" href="${pageContext.request.contextPath}/titulos"><i class="bi bi-patch-check"></i><strong>Títulos</strong><span>Revise, firme o devuelva títulos.</span></a>
            </c:if>
            <a class="acceso" href="${pageContext.request.contextPath}/perfil"><i class="bi bi-person-circle"></i><strong>Perfil</strong><span>Su cuenta, cambio de contraseña y cierre de sesión.</span></a>
        </div>
    </main>

<%@ include file="fragmentos/layout_fin.jspf" %>
</body>
</html>
