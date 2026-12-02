<%@ page contentType="text/html; charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>

<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Iniciar sesión - SIVETU</title>
    <%@ include file="fragmentos/head.jspf" %>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/login.css?v=3">
</head>
<body class="login-fondo">
    <main class="login-contenedor">
        <aside class="login-panel" aria-hidden="true">
            <span class="marca-logo"><i class="bi bi-mortarboard-fill"></i></span>
            <h2>SIVETU</h2>
            <p>Sistema Digital de Títulos Universitarios</p>
            <ul>
                <li><i class="bi bi-file-earmark-check"></i> Emisión digital de títulos con firma electrónica</li>
                <li><i class="bi bi-bullseye"></i> Datos validados y operaciones registradas</li>
                <li><i class="bi bi-patch-check"></i> Verificación pública del título</li>
            </ul>
        </aside>

        <section class="login-container">
            <div class="login-header">
                <a href="${pageContext.request.contextPath}/" class="login-logo" aria-label="Ir al inicio de SIVETU"><span class="marca-logo"><i class="bi bi-mortarboard-fill"></i></span></a>
                <h1 class="login-title">Iniciar sesión</h1>
                <p class="login-subtitle">Ingresa tus credenciales para continuar</p>
            </div>

            <c:if test="${param.error ne null}">
                <div class="aviso-error" role="alert"><i class="bi bi-exclamation-triangle-fill"></i> Correo o contraseña incorrectos.</div>
            </c:if>

            <form id="loginForm" action="${pageContext.request.contextPath}/login" method="post">
                <div class="form-group">
                    <label for="correo">Correo</label>
                    <input type="text" id="correo" name="correo" autocomplete="username" placeholder="nombre@universidad.edu" required>
                </div>

                <div class="form-group">
                    <label for="password">Contraseña</label>
                    <input type="password" id="password" name="password" autocomplete="current-password" required>
                </div>

                <button type="submit" class="login-btn"><i class="bi bi-box-arrow-in-right"></i> Iniciar sesión</button>
            </form>

            <p class="login-enlaces">
                <a href="${pageContext.request.contextPath}/verificar"><i class="bi bi-search"></i> Verificar un título</a>
                <a href="${pageContext.request.contextPath}/"><i class="bi bi-arrow-left"></i> Volver al inicio</a>
            </p>
        </section>
    </main>
<script src="${pageContext.request.contextPath}/js/ver_clave.js"></script>
</body>
</html>
