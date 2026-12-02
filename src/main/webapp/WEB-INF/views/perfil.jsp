<%@ page contentType="text/html; charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Perfil - Títulos Universitarios</title>
    <%@ include file="fragmentos/head.jspf" %>
</head>
<body>
<c:set var="tituloPagina" value="Perfil"/>
<%@ include file="fragmentos/layout_inicio.jspf" %>

<main class="pf-contenedor">
    <c:if test="${debeCambiarClave}">
        <p class="pf-aviso" role="alert">Su cuenta tiene una contraseña temporal. Elija su contraseña personal para continuar.</p>
    </c:if>

    <section class="pf-tarjeta">
        <h2>Información de la cuenta</h2>
        <dl class="pf-datos">
            <dt>Nombre</dt><dd><c:out value="${cuenta.nombre}"/></dd>
            <dt>Correo electrónico</dt><dd><c:out value="${cuenta.correo}"/></dd>
            <dt>Rol</dt><dd><c:out value="${cuenta.rol}"/></dd>
            <c:if test="${not empty cuenta.universidad}">
                <dt>Universidad</dt><dd><c:out value="${cuenta.universidad.nombre}"/></dd>
            </c:if>
            <c:if test="${not empty cuenta.facultad}">
                <dt>Facultad</dt><dd><c:out value="${cuenta.facultad}"/></dd>
            </c:if>
            <dt>Estado</dt><dd><c:out value="${cuenta.estado}"/></dd>
        </dl>
    </section>

    <section class="pf-tarjeta">
        <h2>Cambiar contraseña</h2>
        <c:if test="${not empty mensajeClave}"><p class="pf-ok" role="status"><c:out value="${mensajeClave}"/></p></c:if>
        <c:if test="${not empty errorClave}"><p class="pf-error" role="alert"><c:out value="${errorClave}"/></p></c:if>
        <form class="pf-form" action="${pageContext.request.contextPath}/perfil/clave" method="post" id="formClave">
            <label for="actual">Contraseña actual</label>
            <input type="password" id="actual" name="actual" autocomplete="current-password" required>

            <label for="nueva">Nueva contraseña</label>
            <input type="password" id="nueva" name="nueva" autocomplete="new-password" minlength="${largoMinimo}" maxlength="72" pattern="(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[^A-Za-z0-9\s]).{8,72}" title="Al menos 8 caracteres, con una mayúscula, una minúscula, un número y un carácter especial" required>
            <p class="pf-ayuda">Al menos ${largoMinimo} caracteres, con una mayúscula, una minúscula, un número y un carácter especial.</p>

            <label for="confirmacion">Confirmar nueva contraseña</label>
            <input type="password" id="confirmacion" name="confirmacion" autocomplete="new-password" required>

            <button type="submit" class="pf-boton">Guardar contraseña</button>
        </form>
    </section>

    <section class="pf-tarjeta" id="cerrar-sesion">
        <h2>Cerrar sesión</h2>
        <form action="${pageContext.request.contextPath}/logout" method="post">
            <button type="submit" class="pf-boton pf-salir" id="btnCerrarSesion">Cerrar sesión</button>
        </form>
    </section>
</main>

<%@ include file="fragmentos/layout_fin.jspf" %>

<script>
    // La confirmación también se valida en el servidor
    document.getElementById("formClave").addEventListener("submit", function (e) {
        if (document.getElementById("nueva").value !== document.getElementById("confirmacion").value) {
            e.preventDefault();
            alert("La nueva contraseña y su confirmación no coinciden.");
        }
    });
</script>
<script src="${pageContext.request.contextPath}/js/ver_clave.js"></script>
</body>
</html>
