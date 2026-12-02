<%@ page contentType="text/html; charset=UTF-8" language="java" %>
<%@ page import="java.util.List, java.util.ArrayList" %>
<%@ page import="java.util.Calendar" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="esc" uri="/WEB-INF/tlds/escape.tld" %>

<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Gestiono de usuarios - ELITE FASHION</title>
    <%@ include file="fragmentos/head.jspf" %>

</head>

<body>

    <!-- ENCABEZADO -->
<c:set var="tituloPagina" value="Usuarios"/>
<%@ include file="fragmentos/layout_inicio.jspf" %>

    <!-- CONTENIDO PRINCIPAL -->
    <main class="container">
	    <section class="seccion">
	        <h2 class="titulo-seccion">Gestión de Usuarios</h2>
	        <c:if test="${not empty errorUsuario}">
	            <p id="errorUsuario" role="alert" style="background:#fbe3e3;color:#9b1c1c;padding:10px 14px;border-radius:8px;margin-bottom:12px;">
	                <c:out value="${errorUsuario}"/>
	            </p>
	        </c:if>
	        <c:if test="${not empty mensajeUsuario}">
	            <p id="mensajeUsuario" role="status" style="background:#e3f6e8;color:#1b5e20;padding:10px 14px;border-radius:8px;margin-bottom:12px;">
	                <c:out value="${mensajeUsuario}"/>
	            </p>
	        </c:if>
	
	        <div class="controles">
	            <button class="btn-primario" onclick="abrirModal()"><i class="bi bi-plus-lg" aria-hidden="true"></i> Nuevo Usuario</button>            
	            <div class="filtros"> 
	            	<select id="filtroColumna"> 
	            		<option value="">Seleccionar columna</option> 
	            		<option value="0">ID</option> 
	            		<option value="1">Nombre</option> 
	            		<option value="2">Correo</option> 
	            		<option value="3">Contraseña</option> 
	            		<option value="4">Rol</option> 
	            		<option value="5">Estado</option> 
	            	</select> 
	            	<input type="text" id="buscarUsuario" placeholder="Escribe para buscar..." style="width: 400px;"> 
	            	<select id="filtroEstado" style="width: 400px; display: none;"> 
		            	<option value="">Seleccionar estado</option> 
		            	<option value="Activo">Activo</option> 
		            	<option value="Inactivo">Inactivo</option> 
		            </select> 
	            </div>
	        </div>
	
	        <div class="tabla-container">
	            <table class="tabla-clientes" id="tablaUsuarios">
				    <thead>
				        <tr>
				            <th>ID</th>
				            <th>Nombre</th>
				            <th>Correo</th>
				            <th>Contraseña</th>
				            <th>Rol</th>
				            <th>Estado</th>
				            <th>Universidad</th>
				            <th>Opciones</th>
				        </tr>
				    </thead>
				    <tbody>
					    <c:forEach var="usuario" items="${usuarios}">
						    <tr>
						        <td><c:out value="${usuario.idUsuario}"/></td>
						        <td><c:out value="${usuario.nombre}"/></td>
						        <td><c:out value="${usuario.correo}"/></td>
						        <td><c:out value="${usuario.debeCambiarClave ? 'Temporal (por cambiar)' : 'Personal'}"/></td>
						        <td><span class="sv-badge" data-rol="${usuario.rol}"><c:out value="${usuario.rol}"/></span></td>
						        <td><span class="sv-badge" data-estado="${usuario.estado}"><c:out value="${usuario.estado}"/></span></td>
						        <td><c:out value="${usuario.universidad.nombre}" default="Todas"/></td>
						        <td> 
						        	<button type="button" class="logout" onclick="abrirModalEditar(
										    '${esc:js(usuario.idUsuario)}',
										    '${esc:js(usuario.nombre)}',
										    '${esc:js(usuario.correo)}',
										    '',
										    '${esc:js(usuario.rol)}',
										    '${esc:js(usuario.estado)}',
										    '${esc:js(usuario.universidad.idUniversidad)}',
										    '${esc:js(usuario.facultad)}',
										    '${esc:js(usuario.graduado.documento)}'
										)"> <i class="bi bi-pencil-square" aria-hidden="true"></i> Editar 
									</button>
						        	<button type="button" class="logout btn-peligro" onclick="eliminarUsuario( '${esc:js(usuario.nombre)}', '${esc:js(usuario.idUsuario)}' )"> <i class="bi bi-trash3" aria-hidden="true"></i> Eliminar </button> 
						        </td>
						    </tr>			
						</c:forEach>
					</tbody>
				</table>
	        </div>
	    </section>
	</main>
	
	<!-- MODAL NUEVO USUARIO -->
	<div id="modalUsuario" class="modal">
	    <div class="modal-content">
	
	        <span class="close"
	              onclick="cerrarModal()">
	            &times;
	        </span>
	
	        <h2 id="tituloModal">
	            Nuevo Usuario
	        </h2>
	
	        <form id="formUsuario"
	              method="post"
	              action="${pageContext.request.contextPath}/usuarios">
	            <input type="hidden"
	                   name="accion"
	                   value="insertar">
	            <!-- CORREO Y CONTRASEÑA -->
	            <div class="form-row">
	                <div class="form-grupo">
	                    <label for="correo">
	                        Correo *
	                    </label>
	                    <input type="email"
	                           id="correo"
	                           name="correo"
	                           required>
	                </div>
	
	                <div class="form-grupo">
	                    <label for="password">
	                        Contraseña inicial *
	                    </label>
	                    <input type="password"
	                           id="password"
	                           name="password"
	                           autocomplete="new-password"
	                           minlength="8"
	                           maxlength="72"
	                           title="Al menos 8 caracteres, con una mayúscula, una minúscula, un número y un carácter especial" pattern="(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[^A-Za-z0-9\s]).{8,72}"
	                           required>
	                    <small class="nota-clave">Al menos 8 caracteres, con una mayúscula, una minúscula, un número y un carácter especial. El usuario deberá cambiarla en su primer inicio de sesión.</small>
	                </div>	
	            </div>
	            <!-- NOMBRE -->
	            <div class="form-row">
	                <div class="form-grupo">
	                    <label for="nombre">
	                        Nombre Completo *
	                    </label>
	                    <input type="text"
	                           id="nombre"
	                           name="nombre"
	                           required>
	                </div>
	            </div>
				<!-- ROL Y ESTADO -->
				<div class="form-row">	
				    <div class="form-grupo">
				        <label for="rol">
				            Rol *
				        </label>			
				        <select id="rol"
				                name="rol"
				                required>			
				            <option value="">
				                Seleccionar Rol
				            </option>
				            <c:forEach var="r" items="${rolesAsignables}">
				                <option value="${r}"><c:out value="${r}"/></option>
				            </c:forEach>
				        </select>
				    </div>			
				    <div class="form-grupo">
				        <label for="estado">
				            Estado *
				        </label>			
				        <select id="estado"
				                name="estado"
				                required>			
				            <option value="Activo" selected>
				                Activo
				            </option>			
				            <option value="Inactivo">
				                Inactivo
				            </option>
				        </select>
				    </div>				
				</div>		
				<!-- UNIVERSIDAD Y FACULTAD -->
				<div id="datosRector" style="display: none;">		
				    <div class="form-row">			
				        <!-- UNIVERSIDAD -->
				        <div class="form-grupo">			
				            <label for="universidad">
				                Universidad *
				            </label>			
				            <select id="universidad"
				                    name="id_universidad">			
				                <option value="">
				                    Seleccionar Universidad
				                </option>		
				                <c:forEach var="universidad"
				                           items="${universidades}">			
				                    <option value="${universidad.idUniversidad}">
				                        <c:out value="${universidad.nombre}"/>
				                    </option>			
				                </c:forEach>			
				            </select>			
				        </div>			
				        <!-- FACULTAD -->
				        <div class="form-grupo">			
				            <label for="facultad">
				                Facultad *
				            </label>		
				            <input type="text"
				                   id="facultad"
				                   name="facultad"
				                   placeholder="Escribe la facultad">			
				        </div>			
				    </div>			
				</div>
				<!-- DOCUMENTO DEL GRADUADO (portal del graduado) -->
				<div id="datosGraduado" style="display: none;">
				    <div class="form-row">
				        <div class="form-grupo">
				            <label for="documentoGraduado">Documento del graduado *</label>
				            <input type="text" id="documentoGraduado" name="documentoGraduado"
				                   maxlength="30" placeholder="Ej.: 8-1032-41">
				            <small>La cuenta queda vinculada a ese graduado: solo verá sus propios títulos.</small>
				        </div>
				    </div>
				</div>
	            <!-- BOTONES -->
	            <div class="form-botones">
	                <button type="button"
	                        class="btn-cancelar"
	                        onclick="cerrarModal()">
	                    Cancelar
	                </button>
	                <button type="submit"
	                        class="btn-primario">
	                    Guardar Usuario
	                </button>
	            </div>
	        </form>
	    </div>
	</div>
	<!-- MODAL PARA EDITAR USUARIO -->
	<div id="modalEditar" class="modal">
	    <div class="modal-content">
	
	        <span class="close"
	              onclick="cerrarModalEdit()">
	            &times;
	        </span>
	
	        <h2>
	            Editar Usuario
	        </h2>
	
	        <form id="formEdit"
	              action="${pageContext.request.contextPath}/usuarios/editar"
	              method="post">
	            <!-- ID DEL USUARIO -->
	            <input type="hidden"
	                   id="edit-id"
	                   name="idUsuario">
	            <!-- CORREO Y CONTRASEÑA -->
	            <div class="form-row">
	                <div class="form-grupo">
	                    <label for="edit-correo">
	                        Correo *
	                    </label>
	                    <input type="email"
	                           id="edit-correo"
	                           name="correo"
	                           required>
	                </div>
	                <div class="form-grupo">
	                    <label for="edit-password">
	                        Nueva contraseña
	                    </label>
	                    <input type="password"
	                           id="edit-password"
	                           name="password"
	                           autocomplete="new-password"
	                           minlength="8"
	                           maxlength="72"
	                           pattern="(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[^A-Za-z0-9\s]).{8,72}"
	                           title="Al menos 8 caracteres, con una mayúscula, una minúscula, un número y un carácter especial"
	                           placeholder="Déjelo vacío para no cambiarla">
	                </div>
	            </div>
	            <!-- NOMBRE -->
	            <div class="form-row">
	                <div class="form-grupo">
	                    <label for="edit-nombre">
	                        Nombre Completo *
	                    </label>
	                    <input type="text"
	                           id="edit-nombre"
	                           name="nombre"
	                           required>
	                </div>
	            </div>
	            <!-- ROL Y ESTADO -->
	            <div class="form-row">
	                <div class="form-grupo">
	                    <label for="edit-rol">
	                        Rol *
	                    </label>
	                    <select id="edit-rol"
	                            name="rol"
	                            required>
	                        <c:forEach var="r" items="${rolesAsignables}">
				                <option value="${r}"><c:out value="${r}"/></option>
				            </c:forEach>
	                    </select>
	                </div>
	                <div class="form-grupo">
	                    <label for="edit-estado">
	                        Estado *
	                    </label>
	                    <select id="edit-estado"
	                            name="estado"
	                            required>
	                        <option value="Activo">
	                            Activo
	                        </option>
	                        <option value="Inactivo">
	                            Inactivo
	                        </option>
	                    </select>
	                </div>
	            </div>
				<!-- UNIVERSIDAD Y FACULTAD PARA RECTOR -->
				<div id="datosRectorEdit" style="display: none;">		
				    <div class="form-row">		
				        <!-- UNIVERSIDAD -->
				        <div class="form-grupo">	
				            <label for="edit-universidad">
				                Universidad *
				            </label>	
				            <select id="edit-universidad"
				                    name="id_universidad">		
				                <option value="">
				                    Seleccionar Universidad
				                </option>		
				                <c:forEach var="universidad"
				                           items="${universidades}">
				
				                    <option value="${universidad.idUniversidad}">
				                        <c:out value="${universidad.nombre}"/>
				                    </option>		
				                </c:forEach>		
				            </select>			
				        </div>			
				        <!-- FACULTAD -->
				        <div class="form-grupo">			
				            <label for="edit-facultad">
				                Facultad *
				            </label>			
				            <input type="text"
				                   id="edit-facultad"
				                   name="facultad"
				                   placeholder="Escribe la facultad">			
				        </div>			
				    </div>			
				</div>         
				<!-- DOCUMENTO DEL GRADUADO (portal del graduado) -->
				<div id="datosGraduadoEdit" style="display: none;">
				    <div class="form-row">
				        <div class="form-grupo">
				            <label for="edit-documentoGraduado">Documento del graduado *</label>
				            <input type="text" id="edit-documentoGraduado" name="documentoGraduado" maxlength="30">
				        </div>
				    </div>
				</div>
	            <!-- BOTONES -->
	            <div class="form-botones">
	                <button type="submit"
	                        class="btn-primario">
	                    Guardar Cambios
	                </button>
	                <button type="button"
	                        class="btn-cancelar"
	                        onclick="cerrarModalEdit()">
	                    Cancelar
	                </button>
	            </div>
	        </form>
	    </div>
	</div>
    <!-- PIE DE PÁGINA -->
<%@ include file="fragmentos/layout_fin.jspf" %>
    
<script>
    const contextPath = "${pageContext.request.contextPath}";
</script>

<script src="${pageContext.request.contextPath}/js/usuarios.js?v=4"></script>
<script src="${pageContext.request.contextPath}/js/ver_clave.js"></script>
</body>
</html>