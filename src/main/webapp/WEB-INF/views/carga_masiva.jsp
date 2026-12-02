<%@ page contentType="text/html; charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Carga Masiva de Graduados</title>
    <%@ include file="fragmentos/head.jspf" %>


</head>

<body>
<c:set var="tituloPagina" value="Carga masiva de graduados"/>
<%@ include file="fragmentos/layout_inicio.jspf" %>

    <main class="container">
        <section class="seccion">
            <h2 class="titulo-seccion">Carga Masiva de Graduados</h2>

            <p class="cm-ayuda">
                Suba un archivo <strong>.csv</strong> o <strong>.xlsx</strong> (máx. 5 MB, 5,000 filas) con las columnas
                <code>documento, nombre, universidad, carrera, fecha_graduacion</code>.
                Primero se valida el archivo y se muestra una <strong>vista previa</strong>; nada se guarda hasta
                que confirme la importación. Solo se aceptan graduados de su universidad y carreras registradas en ella.
                A cada graduado se le crea una cuenta con el correo <code>nombre.apellido@gmail.com</code> (con un número si ya existe)
                y como contraseña inicial su nombre junto en minúsculas más <code>.9</code>; debe cambiarla en su primer inicio de sesión.
            </p>

            <div class="cm-plantillas">
                <span>Descargar plantilla:</span>
                <a id="plantillaCsv" class="logout" href="${pageContext.request.contextPath}/graduados/carga-masiva/plantilla.csv"><i class="bi bi-filetype-csv" aria-hidden="true"></i> CSV</a>
                <a id="plantillaXlsx" class="logout" href="${pageContext.request.contextPath}/graduados/carga-masiva/plantilla.xlsx"><i class="bi bi-file-earmark-excel" aria-hidden="true"></i> Excel</a>
            </div>

            <form id="formCarga" class="cm-form" enctype="multipart/form-data"
                  action="${pageContext.request.contextPath}/graduados/carga-masiva" method="post">

                <label id="zonaArchivo" class="cm-zona" for="archivo">
                    <input type="file" id="archivo" name="archivo" accept=".csv,.xlsx">
                    <span class="cm-zona-icono">&#8682;</span>
                    <span id="nombreArchivo" class="cm-zona-texto">Arrastre el archivo aquí o haga clic para elegirlo</span>
                </label>

                <button type="submit" id="btnCargar" class="btn-primario" disabled>Validar y ver vista previa</button>
                <button type="button" id="btnConfirmar" class="btn-primario" hidden>Confirmar importación</button>
            </form>

            <div id="progreso" class="cm-progreso" hidden>
                <div class="cm-barra"><div id="barra" class="cm-barra-relleno"></div></div>
                <span id="textoProgreso">Subiendo...</span>
            </div>

            <div id="mensajeGeneral" class="cm-mensaje" role="alert" hidden></div>

            <div id="resumen" class="cm-resumen" hidden>
                <div class="cm-tarjeta"><span id="rTotal">0</span><small>Filas en el archivo</small></div>
                <div class="cm-tarjeta cm-ok"><span id="rInsertadas">0</span><small id="rInsertadasTexto">Insertadas</small></div>
                <div class="cm-tarjeta cm-error"><span id="rRechazadas">0</span><small>Rechazadas</small></div>
                <div class="cm-tarjeta"><span id="rTiempo">0</span><small>Segundos</small></div>
            </div>

            <div id="contenedorPrevia" class="tabla-container" hidden>
                <h3 class="cm-subtitulo">Vista previa: filas válidas que se importarán</h3>
                <table class="tabla-clientes" id="tablaPrevia">
                    <thead>
                        <tr><th>Fila</th><th>Documento</th><th>Nombre</th><th>Carrera</th><th>Fecha de graduación</th><th>Correo de la cuenta</th></tr>
                    </thead>
                    <tbody></tbody>
                </table>
            </div>

            <div id="contenedorErrores" class="tabla-container" hidden>
                <h3 class="cm-subtitulo">Filas rechazadas</h3>
                <table class="tabla-clientes" id="tablaErrores">
                    <thead>
                        <tr><th>Fila</th><th>Documento</th><th>Motivo</th></tr>
                    </thead>
                    <tbody></tbody>
                </table>
            </div>
        </section>
    </main>

<%@ include file="fragmentos/layout_fin.jspf" %>

    <script src="${pageContext.request.contextPath}/js/carga_masiva.js?v=2"></script>
</body>
</html>
