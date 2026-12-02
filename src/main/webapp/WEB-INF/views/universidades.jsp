<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="esc" uri="/WEB-INF/tlds/escape.tld" %>
<%@ page contentType="text/html; charset=UTF-8" language="java" %>

<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Universidades - Equipo Maravilla</title>
    <%@ include file="fragmentos/head.jspf" %>

</head>
	<!-- ENCABEZADO -->
<c:set var="tituloPagina" value="Universidades"/>
<%@ include file="fragmentos/layout_inicio.jspf" %>
	
	<!-- CONTENIDO PRINCIPAL -->
    <main class="container">
	    <section class="seccion">
	        <h2 class="titulo-seccion">Gestión de Universidades</h2>
	        <c:if test="${not empty mensaje}">
	            <p role="status" style="background:#e3f6e8;color:#1b5e20;padding:10px 14px;border-radius:8px;margin-bottom:12px;"><c:out value="${mensaje}"/></p>
	        </c:if>
	        <c:if test="${not empty error}">
	            <p role="alert" style="background:#fbe3e3;color:#9b1c1c;padding:10px 14px;border-radius:8px;margin-bottom:12px;"><c:out value="${error}"/></p>
	        </c:if>

	        <div class="controles">
	            <%-- Esta pantalla es del Administrador General; el Administrador Local usa «Mi universidad» (mi_universidad.jsp) --%>
	            <button class="btn-primario" onclick="abrirModal()"><i class="bi bi-plus-lg" aria-hidden="true"></i> Agregar Universidades</button>
	            <div class="filtros">
	                <select id="filtroColumna">
				        <option value="">Seleccionar columna</option>
				        <option value="0">ID</option>
				        <option value="1">Nombre</option>
				        <option value="2">Tipo</option>
				        <option value="3">Direccion</option>
				        <option value="4">Telefono</option>
				        <option value="5">Correo</option>
				        <option value="6">Estado</option>
				    </select>
				    
				    <input type="text"
			           id="buscarUniversidad"
			           placeholder="Escribe para buscar..."
			           style="width: 400px;">
			        <select id="filtroEstado"  class="oculto" style="width: 400px;">
					    <option value="">Seleccionar estado</option>
					    <option value="Activa">Activa</option>
					    <option value="Inactiva">Inactiva</option>	
					</select>
	            </div>
	        </div>
	
	        <div class="tabla-container">
	            <table class="tabla-clientes" id="tablaUniversidades">
				    <thead>
				        <tr>
				            <th>ID</th>
				            <th>Nombre</th>
				            <th>Tipo</th>
				            <th>Direccion</th>
				            <th>Telefono</th>
				            <th>Correo</th>
				            <th>Estado</th>
				            <th>Opciones</th>
				        </tr>
				    </thead>
				    <tbody>
					    <c:forEach var="universidad" items="${universidades}">
						    <tr>
						        <td><c:out value="${universidad.idUniversidad}"/></td>
						        <td><c:out value="${universidad.nombre}"/></td>
						        <td><c:out value="${universidad.tipo}"/></td>
						        <td><c:out value="${universidad.direccion}"/></td>
						        <td><c:out value="${universidad.telefono}"/></td>
						        <td><c:out value="${universidad.correo}"/></td>
						        <td><span class="sv-badge" data-estado="${universidad.estado}"><c:out value="${universidad.estado}"/></span></td>
						        <td>
					                <c:if test="${sessionScope.tipoUsuario eq 'Administrador General'}">
					                <button class="logout"
					                    onclick="abrirModalEditar('${esc:js(universidad.idUniversidad)}','${esc:js(universidad.nombre)}', '${esc:js(universidad.tipo)}', '${esc:js(universidad.direccion)}', '${esc:js(universidad.telefono)}', '${esc:js(universidad.correo)}','${esc:js(universidad.estado)}')">
					                    <i class="bi bi-pencil-square" aria-hidden="true"></i> Editar
					                </button>
					                <button class="logout btn-peligro"
					                    onclick="eliminarUniversidad('${esc:js(universidad.nombre)}','${esc:js(universidad.idUniversidad)}')">
					                    <i class="bi bi-trash3" aria-hidden="true"></i> Eliminar
					                </button>
					                </c:if>
					            </td>
						    </tr>			
						</c:forEach>
					</tbody>
				</table>
	        </div>
	    </section>
	</main>
	
	<!-- MODAL NUEVA UNIVERSIDAD -->
	<div id="modalUniversidad" class="modal">
	    <div class="modal-content">
	
	        <span class="close" onclick="cerrarModal()">&times;</span>
	
	        <h2 id="tituloModal">Nueva Universidad</h2>
	
	        <form id="formUniversidad"
	              action="${pageContext.request.contextPath}/universidades"
	              method="post">
	
	            <div class="form-row">
	                <div class="form-grupo">
	                    <label for="Nombre">Nombre *</label>
	                    <input type="text"
	                           id="nombre"
	                           name="nombre"
	                           required>
	                </div>
	
	                <div class="form-grupo">
	                	<label for="tipo">Tipo *</label>
	                    <select id="tipo" name="tipo">
					        <option value="">Seleccionar Tipo</option>
					        <option value="Pública">Pública</option>
					        <option value="Privada">Privada</option>
					    </select>
	                </div>
	            </div>
	
	            <div class="form-row">
	
	                <div class="form-grupo">
	                    <label for="Direccion">Direccion *</label>
	                    <input type="text"
	                           id="direccion"
	                           name="direccion"
	                           required>
	                </div>
	
	                <div class="form-grupo">
	                    <label for="telefono">
	                        Telefono *
	                    </label>
	                    <input type="text"
	                           id="telefono"
	                           name="telefono"
	                           required>
	                </div>
	
	            </div>
	
	            <div class="form-grupo">
	
	                <label for="correo">
	                    Correo *
	                </label>
	
	                <input type="text" id="correo" name="correo" required>

	            </div>

	            <%-- Se crea la primera cuenta de Administrador Local; deberá cambiar la contraseña en su primer inicio --%>
	            <h3 style="margin:14px 0 6px;">Administrador Local de la universidad</h3>
	            <div class="form-grupo">
	                <label for="adminNombre">Nombre completo *</label>
	                <input type="text" id="adminNombre" name="adminNombre" required>
	            </div>
	            <div class="form-grupo">
	                <label for="adminCorreo">Correo *</label>
	                <input type="email" id="adminCorreo" name="adminCorreo" required>
	            </div>
	            <div class="form-grupo">
	                <label for="adminClave">Contraseña inicial *</label>
	                <input type="password" id="adminClave" name="adminClave" autocomplete="new-password"
	                       minlength="8" maxlength="72" title="Al menos 8 caracteres, con una mayúscula, una minúscula, un número y un carácter especial" pattern="(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[^A-Za-z0-9\s]).{8,72}" required>
	            </div>

	            <div class="form-botones">

	                <button type="button"
	                        class="btn-cancelar"
	                        onclick="cerrarModal()">
	                    Cancelar
	                </button>
	
	                <button type="submit"
	                        class="btn-primario">
	                    Guardar Universidad
	                </button>
	
	            </div>
	
	        </form>
	
	    </div>
	</div>
	
	<!-- MODAL PARA EDITAR UNIVERSIDAD -->
	<div id="modalEditar" class="modal">
	
	    <div class="modal-content">
	
	        <span class="close" onclick="cerrarModalEditar()">&times;</span>
	
	        <h2>Editar Universidad</h2>
	
	        <form id="formEdit"
	              action="${pageContext.request.contextPath}/universidades/editar"
	              method="post">
	
	            <!-- ID oculto -->
	            <input type="hidden"
	                   id="edit-id"
	                   name="idUniversidad">
	
	            <div class="form-row">
	                <div class="form-grupo">
	                    <label>Nombre *:</label>
	                    <input type="text"
	                           id="edit-nombre"
	                           name="nombre"
	                           required>
	                </div>
	
	                <div class="form-grupo">
	                    <label>Tipo *:</label>
	                    <select id="edit-tipo"
	                            name="tipo"
	                            required>
	                        <option value="Pública">Pública</option>
	                        <option value="Privada">Privada</option>
	                    </select>
	                </div>
	            </div>
	
	
	            <div class="form-grupo">
	                <label>Dirección *:</label>
	
	                <input type="text"
	                       id="edit-direccion"
	                       name="direccion"
	                       required>
	            </div>
	
	
	            <div class="form-row">
	                <div class="form-grupo">
	
	                    <label>Teléfono *:</label>
	
	                    <input type="text"
	                           id="edit-telefono"
	                           name="telefono"
	                           required>
	                </div>
	
	                <div class="form-grupo">
	                    <label>Correo *:</label>
	
	                    <input type="text"
	                           id="edit-correo"
	                           name="correo"
	                           required>
	                </div>
	            </div>
	
	
	            <div class="form-grupo">
	                <label>Estado *:</label>
	                <select id="edit-estado"
	                        name="estado"
	                        required>
	
	                    <option value="Activa">Activa</option>
	                    <option value="Inactiva">Inactiva</option>
	                </select>
	            </div>
	
	            <button type="submit"
	                    class="btn-primario">
	                Guardar Cambios
	            </button>
	
	            <button type="button"
	                    class="btn-cancelar"
	                    onclick="cerrarModalEditar()">
	                Cancelar
	            </button>
	
	        </form>
	
	    </div>
	
	</div>
	
	<!-- PIE DE PÁGINA -->
<%@ include file="fragmentos/layout_fin.jspf" %>
	
	<script>
	    const contextPath = "${pageContext.request.contextPath}";
	</script>
    <script src="${pageContext.request.contextPath}/js/universidades.js"></script>
<script src="${pageContext.request.contextPath}/js/ver_clave.js"></script>
</body>
</html>