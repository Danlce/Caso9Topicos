<%@ page contentType="text/html; charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Verificación de Títulos Universitarios</title>
    <%@ include file="fragmentos/head.jspf" %>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/verificar.css?v=4">
</head>
<body>
<header class="v-encabezado">
    <div class="v-barra">
        <a class="v-marca" href="${pageContext.request.contextPath}/">
            <span class="marca-logo"><i class="bi bi-mortarboard-fill"></i></span>
            <span><strong>SIVETU</strong><small>Sistema Digital de Títulos Universitarios</small></span>
        </a>
        <nav class="v-nav" aria-label="Navegación pública">
            <a href="${pageContext.request.contextPath}/"><i class="bi bi-house"></i> Inicio</a>
            <a class="v-nav-login" href="${pageContext.request.contextPath}/login"><i class="bi bi-box-arrow-in-right"></i> Iniciar sesión</a>
        </nav>
    </div>
    <div class="v-hero">
        <div class="v-sub"><i class="bi bi-shield-check"></i> Portal público de verificación</div>
    </div>
</header>

<main class="v-contenedor">
    <h1>Verifique la validez de un título</h1>
    <p class="v-intro">
        Cualquier persona o entidad puede comprobar si un título universitario es auténtico,
        sin crear una cuenta. Escanee el código QR del título, escriba su código de verificación
        o suba el PDF que le entregaron.
    </p>

    <div class="v-opciones">
        <form class="v-tarjeta" action="${pageContext.request.contextPath}/verificar" method="get">
            <h2><i class="bi bi-upc-scan"></i> Por código de verificación</h2>
            <label for="codigo">Código impreso en el título</label>
            <input id="codigo" name="codigo" type="text" maxlength="100" autocomplete="off"
                   placeholder="Ej.: 3F2A9C...  (32 caracteres)" value="<c:out value='${codigoConsultado}'/>" required>
            <button type="submit"><i class="bi bi-search"></i> Verificar código</button>
        </form>

        <form class="v-tarjeta" action="${pageContext.request.contextPath}/verificar/pdf" method="post"
              enctype="multipart/form-data">
            <h2><i class="bi bi-file-earmark-pdf"></i> Subiendo el PDF</h2>
            <label for="archivo">PDF del título (máx. 5 MB)</label>
            <input id="archivo" name="archivo" type="file" accept="application/pdf,.pdf" required>
            <button type="submit"><i class="bi bi-patch-check"></i> Verificar documento</button>
            <small>Se compara la huella digital (SHA-256) del archivo con la del documento emitido:
                cualquier cambio en el PDF se detecta.</small>
        </form>
    </div>

    <c:if test="${not empty resultado}">
        <section id="resultado" class="v-resultado v-${resultado.resultado}" role="status">
            <div class="v-icono">
                <c:choose>
                    <c:when test="${resultado.resultado == 'VALIDO'}">&#10004;</c:when>
                    <c:when test="${resultado.resultado == 'NO_ENCONTRADO' || resultado.resultado == 'NO_RECONOCIDO'}">?</c:when>
                    <c:otherwise>&#10006;</c:otherwise>
                </c:choose>
            </div>
            <div>
                <h2 id="tituloResultado">
                    <c:choose>
                        <c:when test="${resultado.resultado == 'VALIDO'}">Título válido</c:when>
                        <c:when test="${resultado.resultado == 'NO_VALIDO'}">Título no válido</c:when>
                        <c:when test="${resultado.resultado == 'ALTERADO'}">Documento alterado</c:when>
                        <c:when test="${resultado.resultado == 'NO_RECONOCIDO'}">Documento no reconocido</c:when>
                        <c:otherwise>Título no encontrado</c:otherwise>
                    </c:choose>
                </h2>
                <p><c:out value="${resultado.mensaje}"/></p>

                <c:if test="${not empty resultado.graduado}">
                    <table class="v-datos">
                        <tr><th>Graduado</th><td><c:out value="${resultado.graduado}"/></td></tr>
                        <tr><th>Universidad</th><td><c:out value="${resultado.universidad}"/></td></tr>
                        <tr><th>Carrera</th><td><c:out value="${resultado.carrera}"/></td></tr>
                        <tr><th>Fecha de emisión</th><td><c:out value="${resultado.fechaEmision}"/></td></tr>
                        <tr><th>Estado</th><td><c:out value="${resultado.estado}"/></td></tr>
                        <tr><th>Firma del Rector</th><td>${resultado.firmadoPorRector ? 'Registrada' : 'No registrada'}</td></tr>
                        <tr><th>Código</th><td class="v-codigo"><c:out value="${resultado.codigo}"/></td></tr>
                    </table>
                    <%-- Enlace compartido / QR: el PDF firmado que guardó el sistema, sin modificar --%>
                    <c:if test="${resultado.resultado == 'VALIDO' and not desdePdf}">
                        <p class="v-acciones">
                            <a class="v-boton" id="verTituloFirmado"
                               href="${pageContext.request.contextPath}/verificar/<c:out value='${resultado.codigo}'/>/pdf">Ver título</a>
                            <a class="v-boton" id="descargarPdfFirmado"
                               href="${pageContext.request.contextPath}/verificar/<c:out value='${resultado.codigo}'/>/pdf?descargar=true"
                               download>Descargar PDF</a>
                        </p>
                    </c:if>
                </c:if>

                <c:if test="${not empty resultado.firmaDigital}">
                    <div id="firmaDigital" class="v-firma v-firma-${resultado.firmaDigital.estado}">
                        <strong>Firma digital:</strong>
                        <c:choose>
                            <c:when test="${resultado.firmaDigital.estado == 'VALIDA'}">&#10004; Válida</c:when>
                            <c:when test="${resultado.firmaDigital.estado == 'SIN_FIRMA'}">No tiene</c:when>
                            <c:otherwise>&#10006; No válida</c:otherwise>
                        </c:choose>
                        <p><c:out value="${resultado.firmaDigital.mensaje}"/></p>
                        <c:if test="${not empty resultado.firmaDigital.firmante}">
                            <p>Firmado por: <c:out value="${resultado.firmaDigital.firmante}"/>
                                <c:if test="${not empty resultado.firmaDigital.fecha}"> · <c:out value="${resultado.firmaDigital.fecha}"/></c:if></p>
                        </c:if>
                        <c:if test="${not empty resultado.firmaDigital.certificado}">
                            <p>Certificado: <c:out value="${resultado.firmaDigital.certificado}"/></p>
                        </c:if>
                    </div>
                </c:if>
            </div>
        </section>
    </c:if>

    <p class="v-nota">
        Por privacidad, este portal solo muestra los datos mínimos del título y no muestra el documento de
        identidad del graduado (sí aparece dentro del PDF oficial, como en el título impreso). Consulta de solo lectura.
    </p>
    <c:if test="${not empty certificadoNombre}">
        <p class="v-nota" id="notaCertificado">
            Los títulos se firman digitalmente con el certificado
            <strong><c:out value="${certificadoNombre}"/></strong>.
            Huella SHA-256: <span class="v-codigo"><c:out value="${certificadoHuella}"/></span>.
            <a href="${pageContext.request.contextPath}/verificar/certificado.cer">Descargar certificado público</a>.
            Es un certificado de prueba autofirmado: Adobe Reader mostrará la firma como "identidad desconocida"
            hasta que se marque como confiable.
        </p>
    </c:if>
</main>
<footer class="v-pie">
    <p>&copy; 2026 SIVETU &middot; Equipo Maravilla. Todos los derechos reservados.</p>
</footer>
</body>
</html>
