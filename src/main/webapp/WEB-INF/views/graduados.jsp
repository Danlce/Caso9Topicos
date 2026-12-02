<%@ page contentType="text/html; charset=UTF-8" language="java" %>
<%@ page import="java.sql.*" %>
<%@ page import="java.util.List, java.util.ArrayList" %>
<%@ page import="java.util.Calendar" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="esc" uri="/WEB-INF/tlds/escape.tld" %>
<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Graduados - Equipo Maravilla</title>
    <%@ include file="fragmentos/head.jspf" %>

</head>

<body>
    <!-- ENCABEZADO -->
<c:set var="tituloPagina" value="Graduados"/>
<%@ include file="fragmentos/layout_inicio.jspf" %>

    <!-- CONTENIDO PRINCIPAL -->
    <main class="container">
	    <section class="seccion">
	        <h2 class="titulo-seccion">Gestión de Graduados</h2>
	        <c:if test="${not empty mensaje}">
	            <p role="status" style="background:#e3f6e8;color:#1b5e20;padding:10px 14px;border-radius:8px;margin-bottom:12px;"><c:out value="${mensaje}"/></p>
	        </c:if>
	        <c:if test="${not empty error}">
	            <p role="alert" style="background:#fbe3e3;color:#9b1c1c;padding:10px 14px;border-radius:8px;margin-bottom:12px;"><c:out value="${error}"/></p>
	        </c:if>
	
	        <div class="controles">
	            <div>
	                <button class="btn-primario" onclick="abrirModal()"><i class="bi bi-plus-lg" aria-hidden="true"></i> Agregar Graduado</button>
	                <c:if test="${sessionScope.tipoUsuario eq 'Secretario'}">
	                    <a class="btn-primario" style="text-decoration:none; display:inline-block;"
	                       href="${pageContext.request.contextPath}/graduados/carga-masiva">Carga masiva (CSV / Excel)</a>
	                </c:if>
	            </div>
	            <div class="filtros">
	                <select id="filtroColumna">
				        <option value="">Seleccionar columna</option>
				        <option value="0">ID</option>
				        <option value="1">Nombre</option>
				        <option value="2">Documento</option>
				        <option value="3">Carrera</option>
				        <option value="4">Fecha de Graduación</option>
				        <option value="5">Universidad</option>
				        <option value="6">Correo</option>
				    </select>
				    
				    <input type="text"
			           id="buscarGraduado"
			           placeholder="Escribe para buscar..."
			           style="width: 400px;">
	            </div>
	        </div>
	
	        <div class="tabla-container">
	            <table class="tabla-clientes" id="tablaClientes">
				    <thead>
				        <tr>
				            <th>ID</th>
				            <th>Nombre</th>
				            <th>Documento</th>
				            <th>Carrera</th>
				            <th>Fecha Graduacion</th>
				            <th>Nombre de a universidad</th>
				            <th>Correo</th>
				            <th>Opciones</th>
				        </tr>
				    </thead>
				    <tbody>
					    <c:forEach var="graduado" items="${graduados}">
						    <tr>
						        <td><c:out value="${graduado.idGraduado}"/></td>
						        <td><c:out value="${graduado.nombre}"/></td>
						        <td><c:out value="${graduado.documento}"/></td>
						        <td><c:out value="${graduado.carrera}"/></td>
						        <td><c:out value="${graduado.fecha_graduacion}"/></td>
						        <td><c:out value="${graduado.universidad.nombre}"/></td>
						        <td><c:out value="${correos[graduado.idGraduado]}" default="Sin cuenta"/></td>
						        <td>
					                <button class="logout"
					                    onclick="abrirModalEditar('${esc:js(graduado.idGraduado)}','${esc:js(graduado.documento)}', '${esc:js(graduado.nombre)}', '${esc:js(graduado.carrera)}', '${esc:js(graduado.universidad.idUniversidad)}', '${esc:js(graduado.fecha_graduacion)}')">
					                    <i class="bi bi-pencil-square" aria-hidden="true"></i> Editar
					                </button>
					
					                <button class="logout btn-peligro"
					                    onclick="eliminarGraduado('${esc:js(graduado.idGraduado)}', '${esc:js(graduado.nombre)}','${esc:js(graduado.documento)}')">
					                    <i class="bi bi-trash3" aria-hidden="true"></i> Eliminar
					                </button>
					            </td>
						    </tr>			
						</c:forEach>
					</tbody>
				</table>
	        </div>
	    </section>
	</main>
	
    <!-- MODAL NUEVO GRADUADO -->
	<div id="modalGraduado" class="modal">
	    <div class="modal-content">
	
	        <span class="close" onclick="cerrarModal()">&times;</span>
	
	        <h2 id="tituloModal">Nuevo Graduado</h2>
	
	        <form id="formGraduado"
	              action="${pageContext.request.contextPath}/graduados"
	              method="post">
	
	            <div class="form-row">
	
	                <div class="form-grupo">
	                    <label for="documento">Documento *</label>
	                    <input type="text"
	                           id="documento"
	                           name="documento"
	                           required>
	                </div>
	
	                <div class="form-grupo">
	                    <label for="carrera">Carrera *</label>
	                    <select id="carrera" name="carrera" required disabled>
	                        <option value="">Primero seleccione una universidad</option>
	                        <c:forEach var="carrera" items="${carreras}">
	                            <option value="${carrera.nombre}"
	                                    data-universidad="${carrera.facultad.universidad.idUniversidad}">
	                                <c:out value="${carrera.nombre}"/>
	                            </option>
	                        </c:forEach>
	                    </select>
	                </div>
	
	            </div>
	
	            <div class="form-row">
	
	                <div class="form-grupo">
	                    <label for="nombre">Nombre completo *</label>
	                    <input type="text"
	                           id="nombre"
	                           name="nombre"
	                           required>
	                </div>
	
	                <div class="form-grupo">
	                    <label for="fechaGraduacion">
	                        Fecha de graduación *
	                    </label>
	
	                    <input type="date"
	                           id="fecha_graduacion"
	                           name="fecha_graduacion"
	                           required>
	                </div>
	
	            </div>
	
	            <div class="form-grupo">
	                <label for="idUniversidad">
	                    ID de la Universidad *
	                </label>	                
	                <select id="idUniversidad" name="idUniversidad" required>
						<c:forEach var="universidad" items="${universidades}">
						     <option value="${universidad.idUniversidad}">
						     	<c:out value="${universidad.nombre}"/>
						     </option>
						</c:forEach>
					</select>
	            </div>
	
	            <div class="form-botones">
	
	                <button type="button"
	                        class="btn-cancelar"
	                        onclick="cerrarModal()">
	                    Cancelar
	                </button>
	
	                <button type="submit"
	                        class="btn-primario">
	                    Guardar Graduado
	                </button>
	
	            </div>
	
	        </form>
	
	    </div>
	</div>

    
    <!-- MODAL PARA EDITAR -->
    <div id="modalEditar" class="modal">
	    <div class="modal-content">
	    	<span class="close" onclick="cerrarModalEditar()">&times;</span>
	        <h2>Editar Graduado</h2>
	        <form id="formEdit"  action="${pageContext.request.contextPath}/graduados/editar" method="post">            
				<input type="hidden"
			       id="edit-id"
			       name="idGraduado">
				<div class="form-row">
					<div class="form-grupo">
			            <label>Documento *:</label>
			            <input type="text" id="edit-documento" name="documento" required>
			        </div>
			        
			        <div class="form-grupo">
			            <label>Nombre *:</label>
			            <input type="text" id="edit-nombre" name="nombre" required>
			        </div>
			    </div>
		        
		        
			    <div class="form-grupo">
				   	<label for="edit-carrera">Carrera *:</label>
				    <select id="edit-carrera" name="carrera" required disabled>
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
					<label for="edit-universidad">
				        Universidad *
				    </label>
					<select id="edit-universidad" name="idUniversidad" required>
						<c:forEach var="universidad" items="${universidades}">
						     <option value="${universidad.idUniversidad}">
						     	<c:out value="${universidad.nombre}"/>
						     </option>
						</c:forEach>
					</select>
				</div>
				
			    <div class="form-grupo">
			    	<label>fecha De Graduacion*:</label>
			    	<input type="date" id="edit-fecha" name="fecha_graduacion" required>
			    </div>
	
	            <button type="submit" class="btn-primario">Guardar Cambios</button>
	            <button type="button" class="btn-cancelar" onclick="cerrarModalEditar()">Cancelar</button>
	        </form>
	    </div>
	</div>
	

    <!-- PIE DE PÁGINA -->
<%@ include file="fragmentos/layout_fin.jspf" %>
    
    <script>
	    const contextPath = "${pageContext.request.contextPath}";
	</script>
    <script src="${pageContext.request.contextPath}/js/graduados.js"></script>
</body>
</html>