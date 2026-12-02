// Administrador Local, Secretario y Rector pertenecen a una universidad (obligatoria); solo el Rector tiene facultad.
function camposUniversidad(rol, idContenedor, idUniversidad, idFacultad, limpiar) {
    const contenedor = document.getElementById(idContenedor);
    const universidad = document.getElementById(idUniversidad);
    const facultad = document.getElementById(idFacultad);
    if (!contenedor || !universidad || !facultad) return;
    const conUniversidad = rol === "Administrador Local" || rol === "Secretario" || rol === "Rector";
    const esRector = rol === "Rector";
    contenedor.style.display = conUniversidad ? "block" : "none";
    universidad.required = conUniversidad;
    facultad.required = esRector;
    facultad.closest(".form-grupo").style.display = esRector ? "" : "none";
    if (limpiar) {
        if (!conUniversidad) universidad.value = "";
        if (!esRector) facultad.value = "";
    }
}

document.addEventListener("DOMContentLoaded", function () {

    console.log("usuarios.js cargado");


    // =====================================================
    // MODAL NUEVO USUARIO
    // =====================================================

    const modalUsuario =
        document.getElementById("modalUsuario");

    window.abrirModal = function () {

        if (modalUsuario) {
            modalUsuario.style.display = "flex";
        }

    };


    window.cerrarModal = function () {

        if (modalUsuario) {
            modalUsuario.style.display = "none";
        }

        const form =
            document.getElementById("formUsuario");

        if (form) {
            form.reset();
        }

        mostrarDatosGraduado("rol", "datosGraduado", "documentoGraduado");

    };


    // =====================================================
    // MODAL EDITAR USUARIO
    // =====================================================

    const modalEditar =
        document.getElementById("modalEditar");

		window.abrirModalEditar = function (
		    idUsuario,
		    nombre,
		    correo,
		    password,
		    rol,
		    estado,
		    idUniversidad,
		    facultad,
		    documentoGraduado
		) {

		    document.getElementById("edit-id").value =
		        idUsuario;

		    document.getElementById("edit-nombre").value =
		        nombre;

		    document.getElementById("edit-correo").value =
		        correo;

		    // La contraseña nueva se deja vacía (vacía = se conserva la actual)
		    const campoClave = document.getElementById("edit-password");
		    if (campoClave) campoClave.value = "";

		    document.getElementById("edit-rol").value =
		        rol;

		    document.getElementById("edit-estado").value =
		        estado;


		    // Universidad
		    document.getElementById("edit-universidad").value =
		        idUniversidad || "";


		    // Facultad
		    document.getElementById("edit-facultad").value =
		        facultad || "";


		    // Universidad (Rector y Funcionario) y facultad (solo Rector)
		    camposUniversidad(rol, "datosRectorEdit", "edit-universidad", "edit-facultad", false);


		    // Graduado: documento del graduado vinculado
		    document.getElementById("edit-documentoGraduado").value =
		        documentoGraduado || "";
		    mostrarDatosGraduado("edit-rol", "datosGraduadoEdit", "edit-documentoGraduado");

		    modalEditar.style.display = "flex";
		};

	// =====================================================
	// CAMPO DEL GRADUADO (portal del graduado)
	// =====================================================

	function mostrarDatosGraduado(idRol, idBloque, idCampo) {
	    const esGraduado = document.getElementById(idRol).value === "Graduado";
	    document.getElementById(idBloque).style.display = esGraduado ? "block" : "none";
	    const campo = document.getElementById(idCampo);
	    campo.required = esGraduado;
	    if (!esGraduado) {
	        campo.value = "";
	    }
	}

	["rol", "edit-rol"].forEach(function (idRol) {
	    const select = document.getElementById(idRol);
	    if (select) {
	        select.addEventListener("change", function () {
	            if (idRol === "rol") {
	                mostrarDatosGraduado("rol", "datosGraduado", "documentoGraduado");
	            } else {
	                mostrarDatosGraduado("edit-rol", "datosGraduadoEdit", "edit-documentoGraduado");
	            }
	        });
	    }
	});

    window.cerrarModalEdit = function () {

        if (modalEditar) {
            modalEditar.style.display = "none";
        }

        const form =
            document.getElementById("formEdit");

        if (form) {
            form.reset();
        }

    };


    // =====================================================
    // ELIMINAR USUARIO
    // =====================================================

    window.eliminarUsuario = function (nombre, id) {

        if (
            confirm(
                "¿Seguro que deseas eliminar el usuario "
                + nombre
                + "?"
            )
        ) {

            window.location.href =
                contextPath
                + "/usuarios/eliminar?id="
                + id;

        }

    };
	// =====================================================
	// FILTROS
	// =====================================================

	const filtroColumna = document.getElementById("filtroColumna");
	const buscarUsuario = document.getElementById("buscarUsuario");
	const filtroEstado = document.getElementById("filtroEstado");
	const tabla = document.getElementById("tablaUsuarios");

	// Verificar que existan los elementos
	if (filtroColumna && buscarUsuario && filtroEstado && tabla) {

	    // =====================================================
	    // CAMBIO DE COLUMNA
	    // =====================================================

	    filtroColumna.addEventListener("change", function () {

	        if (filtroColumna.value === "5") {

	            // Estamos filtrando por ESTADO
	            buscarUsuario.style.display = "none";
	            filtroEstado.style.display = "inline-block";

	            // Limpiar búsqueda de texto
	            buscarUsuario.value = "";

	        } else {

	            // Estamos filtrando por cualquier otra columna
	            buscarUsuario.style.display = "inline-block";
	            filtroEstado.style.display = "none";

	            // Limpiar estado seleccionado
	            filtroEstado.value = "";
	        }

	        filtrarUsuarios();
	    });


	    // =====================================================
	    // BUSCAR TEXTO
	    // =====================================================

	    buscarUsuario.addEventListener("input", function () {
	        filtrarUsuarios();
	    });


	    // =====================================================
	    // CAMBIAR ESTADO
	    // =====================================================

	    filtroEstado.addEventListener("change", function () {
	        filtrarUsuarios();
	    });


	    // =====================================================
	    // FUNCIÓN FILTRAR
	    // =====================================================

	    function filtrarUsuarios() {

	        const columna = filtroColumna.value;

	        let texto = "";

	        // Si seleccionó Estado
	        if (columna === "5") {

	            texto = filtroEstado.value
	                .toLowerCase()
	                .trim();

	        } else {

	            texto = buscarUsuario.value
	                .toLowerCase()
	                .trim();
	        }


	        // Obtener las filas del tbody
	        const filas = tabla.querySelectorAll("tbody tr");


	        filas.forEach(function (fila) {

	            // Si no seleccionó columna
	            if (columna === "") {
	                fila.style.display = "";
	                return;
	            }


	            const indice = Number(columna);

	            const celda = fila.cells[indice];


	            if (!celda) {
	                fila.style.display = "none";
	                return;
	            }


	            const contenido = celda.textContent
	                .toLowerCase()
	                .trim();


	            // Si no escribió nada
	            if (texto === "") {
	                fila.style.display = "";
	                return;
	            }


	            // Comparar
	            if (contenido.includes(texto)) {
	                fila.style.display = "";
	            } else {
	                fila.style.display = "none";
	            }

	        });
	    }
	}
	// =====================================================
	// CAMPOS DEL RECTOR - NUEVO USUARIO
	// =====================================================

	const rol = document.getElementById("rol");
	const datosRector = document.getElementById("datosRector");

	const universidad = document.getElementById("universidad");
	const facultad = document.getElementById("facultad");

	if (rol && datosRector) {

	    rol.addEventListener("change", function () {
	        camposUniversidad(rol.value, "datosRector", "universidad", "facultad", true);
	    });

	}


	// =====================================================
	// CAMPOS DEL RECTOR - EDITAR USUARIO
	// =====================================================

	const editRol = document.getElementById("edit-rol");
	const datosRectorEdit = document.getElementById("datosRectorEdit");

	const editUniversidad =
	    document.getElementById("edit-universidad");

	const editFacultad =
	    document.getElementById("edit-facultad");


	if (editRol && datosRectorEdit) {

	    editRol.addEventListener("change", function () {
	        camposUniversidad(editRol.value, "datosRectorEdit", "edit-universidad", "edit-facultad", true);
	    });

	}
});