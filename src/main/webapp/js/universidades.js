document.addEventListener("DOMContentLoaded", function () {

    console.log("universidades.js cargado");

    // ==========================================
    // MODAL NUEVA UNIVERSIDAD
    // ==========================================

    const modalUniversidad = document.getElementById("modalUniversidad");

    window.abrirModal = function () {
        if (modalUniversidad) {
            modalUniversidad.style.display = "flex";
        }
    };

    window.cerrarModal = function () {
        if (modalUniversidad) {
            modalUniversidad.style.display = "none";
        }

        const form = document.getElementById("formUniversidad");

        if (form) {
            form.reset();
        }
    };


    // ==========================================
    // MODAL EDITAR UNIVERSIDAD
    // ==========================================

    const modalEditar = document.getElementById("modalEditar");

    window.abrirModalEditar = function (
        idUniversidad,
        nombre,
        tipo,
        direccion,
        telefono,
        correo,
        estado
    ) {

        document.getElementById("edit-id").value = idUniversidad;
        document.getElementById("edit-nombre").value = nombre;
        document.getElementById("edit-tipo").value = tipo;
        document.getElementById("edit-direccion").value = direccion;
        document.getElementById("edit-telefono").value = telefono;
        document.getElementById("edit-correo").value = correo;
        document.getElementById("edit-estado").value = estado;

        modalEditar.style.display = "flex";
    };


    window.cerrarModalEditar = function () {

        if (modalEditar) {
            modalEditar.style.display = "none";
        }

        const form = document.getElementById("formEdit");

        if (form) {
            form.reset();
        }
    };


    // ==========================================
    // ELIMINAR UNIVERSIDAD
    // ==========================================

    window.eliminarUniversidad = function (nombre, id) {

        if (confirm(
            "¿Seguro que deseas eliminar la universidad " + nombre + "?"
        )) {

            window.location.href =
                contextPath + "/universidades/eliminar?id=" + id;
        }
    };


    // ==========================================
    // FILTRO DE UNIVERSIDADES
    // ==========================================

	const filtroColumna = document.getElementById("filtroColumna");
	const buscarUniversidad = document.getElementById("buscarUniversidad");
	const filtroEstado = document.getElementById("filtroEstado");
	const tabla = document.getElementById("tablaUniversidades");


	filtroColumna.addEventListener("change", function () {

	    if (filtroColumna.value === "6") {

	        // Ocultar input
	        buscarUniversidad.classList.add("oculto");

	        // Mostrar select
	        filtroEstado.classList.remove("oculto");

	    } else {

	        // Mostrar input
	        buscarUniversidad.classList.remove("oculto");

	        // Ocultar select
	        filtroEstado.classList.add("oculto");

	        // Limpiar estado
	        filtroEstado.value = "";
	    }

	    filtrarUniversidades();
	});


	buscarUniversidad.addEventListener("input", filtrarUniversidades);

	filtroEstado.addEventListener("change", filtrarUniversidades);


	function filtrarUniversidades() {

	    const columna = filtroColumna.value;

	    let texto = "";

	    // Si estamos filtrando por estado
	    if (columna === "6") {
	        texto = filtroEstado.value.toLowerCase().trim();
	    } else {
	        texto = buscarUniversidad.value.toLowerCase().trim();
	    }

	    const filas = tabla.querySelectorAll("tbody tr");

	    filas.forEach(function (fila) {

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

	        if (contenido.includes(texto)) {
	            fila.style.display = "";
	        } else {
	            fila.style.display = "none";
	        }
	    });
	}
});