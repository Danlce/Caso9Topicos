<%@ page contentType="text/html; charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Mis títulos</title>
    <%@ include file="fragmentos/head.jspf" %>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/mi_portal.css?v=4">
</head>
<body>
<c:set var="tituloPagina" value="Mis títulos"/>
<%@ include file="fragmentos/layout_inicio.jspf" %>

<main class="v-contenedor">
    <div class="mp-cabecera">
        <div>
            <h1>Mis títulos</h1>
            <p class="v-intro">Hola, <strong><c:out value="${graduado.nombre}"/></strong>.
                Aquí están los títulos emitidos a su nombre. Puede descargar el PDF oficial de los
                títulos firmados y compartir su enlace de verificación.</p>
        </div>
    </div>

    <c:choose>
        <c:when test="${empty titulos}">
            <section class="v-tarjeta mp-vacio" id="sinTitulos">
                <h2>Todavía no tiene títulos registrados</h2>
                <p>Cuando su universidad registre su título aparecerá aquí. Si cree que es un error,
                    comuníquese con la secretaría de su universidad.</p>
            </section>
        </c:when>
        <c:otherwise>
            <div class="mp-lista" id="listaTitulos">
                <c:forEach var="t" items="${titulos}">
                    <c:set var="descargable" value="${estadosDescargables.contains(t.estado)}"/>
                    <article class="v-tarjeta mp-titulo" data-estado="${t.estado}">
                        <div class="mp-fila">
                            <h2><c:out value="${t.carrera}"/></h2>
                            <span class="mp-estado mp-${t.estado}"><c:out value="${t.estado}"/></span>
                        </div>
                        <table class="v-datos">
                            <tr><th>Universidad</th><td><c:out value="${t.universidad.nombre}"/></td></tr>
                            <tr><th>Fecha de emisión</th><td><c:out value="${t.fecha_emision}"/></td></tr>
                            <tr><th>Código</th><td class="v-codigo"><c:out value="${t.codigo_verificacion}"/></td></tr>
                        </table>
                        <p class="mp-nota">
                            <c:choose>
                                <c:when test="${descargable}">Título válido. Puede descargarlo y compartirlo.</c:when>
                                <c:when test="${t.estado == 'Pendiente'}">En proceso: falta la firma del Rector. El PDF estará disponible cuando se firme.</c:when>
                                <c:when test="${t.estado == 'Devuelto'}">En corrección: la universidad está revisando los datos antes de la firma.</c:when>
                                <c:when test="${t.estado == 'Anulado'}">Este título fue anulado y no es válido. Consulte con su universidad.</c:when>
                                <c:otherwise>No disponible para descarga.</c:otherwise>
                            </c:choose>
                        </p>
                        <c:if test="${descargable}">
                            <div class="mp-acciones">
                                <button type="button" class="mp-boton mp-ver"
                                        data-url="${pageContext.request.contextPath}/mi-portal/titulos/${t.idTitulo}/ver"
                                        data-carrera="<c:out value='${t.carrera}'/>">Ver título</button>
                                <a class="mp-boton" href="${pageContext.request.contextPath}/mi-portal/titulos/${t.idTitulo}/pdf">Descargar PDF</a>
                                <button type="button" class="mp-boton mp-secundario mp-compartir"
                                        data-id="${t.idTitulo}">Compartir título</button>
                            </div>
                            <%-- Enlace público: se llena al pulsar «Compartir título» --%>
                            <div class="mp-enlace" id="enlace-${t.idTitulo}" hidden>
                                <label for="url-${t.idTitulo}">Enlace público (no requiere iniciar sesión):</label>
                                <input type="text" id="url-${t.idTitulo}" readonly>
                                <button type="button" class="mp-boton mp-copiar" data-id="${t.idTitulo}">Copiar enlace</button>
                                <span class="mp-copiado" id="copiado-${t.idTitulo}" hidden>Copiado</span>
                            </div>
                        </c:if>
                    </article>
                </c:forEach>
            </div>
        </c:otherwise>
    </c:choose>

    <p class="v-nota">Su cuenta es de solo consulta: los títulos solo los modifica y firma su universidad.
        Si un dato está mal, solicite la corrección a la secretaría.</p>
</main>

<%-- Visor del título firmado, sin salir del sitio --%>
<div id="modalVerTitulo" class="modal" role="dialog" aria-modal="true" aria-labelledby="tituloVisor">
    <div class="modal-content mp-visor">
        <span class="close" id="cerrarVisor" role="button" aria-label="Cerrar">&times;</span>
        <h2 id="tituloVisor">Título</h2>
        <iframe id="marcoTitulo" title="Título firmado" src="about:blank"></iframe>
    </div>
</div>

<%@ include file="fragmentos/layout_fin.jspf" %>
<script>
    // «Ver título»: muestra el PDF firmado en una ventana dentro de la página
    (function () {
        const modal = document.getElementById("modalVerTitulo");
        const marco = document.getElementById("marcoTitulo");
        function cerrar() { modal.style.display = "none"; marco.src = "about:blank"; }
        document.querySelectorAll(".mp-ver").forEach(function (b) {
            b.addEventListener("click", function () {
                document.getElementById("tituloVisor").textContent = b.dataset.carrera;
                marco.src = b.dataset.url;
                modal.style.display = "flex";
            });
        });
        document.getElementById("cerrarVisor").addEventListener("click", cerrar);
        modal.addEventListener("click", function (e) { if (e.target === modal) cerrar(); });
        document.addEventListener("keydown", function (e) { if (e.key === "Escape" && modal.style.display === "flex") cerrar(); });
    })();
</script>
<script>
    // «Compartir título»: el servidor comprueba que el título sea suyo y esté firmado, y devuelve el enlace público
    document.querySelectorAll(".mp-compartir").forEach(function (b) {
        b.addEventListener("click", function () {
            const id = b.dataset.id;
            fetch("${pageContext.request.contextPath}/mi-portal/titulos/" + id + "/compartir", {method: "POST"})
                .then(function (r) { return r.json().then(function (d) { return {ok: r.ok, d: d}; }); })
                .then(function (x) {
                    if (!x.ok) { alert(x.d.error || "No se pudo generar el enlace."); return; }
                    document.getElementById("url-" + id).value = x.d.enlace;
                    document.getElementById("enlace-" + id).hidden = false;
                })
                .catch(function () { alert("No se pudo conectar con el servidor."); });
        });
    });
    document.querySelectorAll(".mp-copiar").forEach(function (b) {
        b.addEventListener("click", function () {
            const campo = document.getElementById("url-" + b.dataset.id);
            campo.select();
            (navigator.clipboard ? navigator.clipboard.writeText(campo.value) : Promise.reject())
                .catch(function () { document.execCommand("copy"); })
                .finally(function () { document.getElementById("copiado-" + b.dataset.id).hidden = false; });
        });
    });
</script>
</body>
</html>
