<%@ page contentType="text/html; charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Auditoría - Títulos Universitarios</title>
    <%@ include file="fragmentos/head.jspf" %>


</head>
<body>
<c:set var="tituloPagina" value="Auditoría"/>
<%@ include file="fragmentos/layout_inicio.jspf" %>

<main class="container">
    <section class="seccion">
        <h2 class="titulo-seccion">Auditoría del sistema</h2>
        <p class="au-intro">Historial de quién creó, modificó, firmó, anuló o eliminó cada elemento, y cuándo.
            Es de solo lectura: los registros no se pueden editar ni borrar.</p>

        <form class="au-filtros" method="get" action="${pageContext.request.contextPath}/auditoria">
            <label>Acción
                <select name="accion" id="filtroAccion">
                    <option value="">Todas</option>
                    <c:forEach var="a" items="${acciones}">
                        <option value="${a}" ${fAccion == a.name() ? 'selected' : ''}>${a}</option>
                    </c:forEach>
                </select>
            </label>
            <label>Elemento
                <select name="entidad" id="filtroEntidad">
                    <option value="">Todos</option>
                    <c:forEach var="e" items="${entidades}">
                        <option value="${e}" ${fEntidad == e ? 'selected' : ''}>${e}</option>
                    </c:forEach>
                </select>
            </label>
            <label>ID del elemento
                <input type="number" name="idElemento" min="1" value="${fIdElemento}">
            </label>
            <label>Usuario
                <input type="text" name="usuario" maxlength="100" placeholder="Nombre o correo"
                       value="<c:out value='${fUsuario}'/>">
            </label>
            <label>Desde
                <input type="date" name="desde" value="${fDesde}">
            </label>
            <label>Hasta
                <input type="date" name="hasta" value="${fHasta}">
            </label>
            <div class="au-botones">
                <button type="submit" class="btn-primario">Filtrar</button>
                <a class="au-limpiar" href="${pageContext.request.contextPath}/auditoria">Limpiar</a>
            </div>
        </form>

        <p class="au-total" id="totalRegistros">
            ${registros.size()} registro(s)<c:if test="${registros.size() >= maximo}"> · se muestran los ${maximo} más recientes; use los filtros para acotar</c:if>
        </p>

        <div class="tabla-container">
            <table class="tabla-clientes" id="tablaAuditoria">
                <thead>
                <tr>
                    <th>Fecha y hora</th>
                    <th>Acción</th>
                    <th>Elemento</th>
                    <th>ID</th>
                    <th>Detalle</th>
                    <th>Usuario</th>
                    <th>Rol</th>
                </tr>
                </thead>
                <tbody>
                <c:forEach var="r" items="${registros}">
                    <tr>
                        <td class="au-fecha">${r.fechaTexto}</td>
                        <td><span class="au-accion au-${r.accion}">${r.accion}</span></td>
                        <td><c:out value="${r.entidad}"/></td>
                        <td>${r.idElemento}</td>
                        <td class="au-detalle"><c:out value="${r.detalle}"/></td>
                        <td>
                            <c:choose>
                                <c:when test="${not empty r.usuarioNombre}">
                                    <c:out value="${r.usuarioNombre}"/><br><small><c:out value="${r.usuarioCorreo}"/></small>
                                </c:when>
                                <c:otherwise>—</c:otherwise>
                            </c:choose>
                        </td>
                        <td><c:out value="${r.usuarioRol}"/></td>
                    </tr>
                </c:forEach>
                <c:if test="${empty registros}">
                    <tr><td colspan="7" class="au-vacio">No hay registros con esos filtros.</td></tr>
                </c:if>
                </tbody>
            </table>
        </div>
    </section>
</main>

<%@ include file="fragmentos/layout_fin.jspf" %>
</body>
</html>
