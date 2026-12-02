document.addEventListener("DOMContentLoaded", function () {

    console.log("graduados.js cargado");

    // =========================
    // MODAL
    // =========================

    const modalGraduado = document.getElementById("modalGraduado");
	const modalEditar = document.getElementById("modalEditar");

    // =========================
    // CARRERA: LISTA DE LAS CARRERAS DE LA UNIVERSIDAD
    // =========================

    function configurarCarreras(idUniversidad, idCarrera) {
        const universidadSelect = document.getElementById(idUniversidad);
        const carreraSelect = document.getElementById(idCarrera);

        if (!universidadSelect || !carreraSelect) {
            return null;
        }

        const opcionInicial = carreraSelect.options[0];
        const opciones = Array.from(carreraSelect.options)
            .filter(opcion => opcion.dataset.universidad);

        function filtrar(carreraSeleccionada = "") {
            const universidadId = universidadSelect.value;
            let hayCarreras = false;

            // Quita la opción temporal de una carrera que ya no está en la lista
            Array.from(carreraSelect.options)
                .filter(opcion => opcion.dataset.temporal)
                .forEach(opcion => opcion.remove());

            opciones.forEach(function (opcion) {
                const coincide = universidadId !== ""
                    && opcion.dataset.universidad === universidadId;

                opcion.hidden = !coincide;
                opcion.disabled = !coincide;

                if (coincide) {
                    hayCarreras = true;
                }
            });

            carreraSelect.value = "";

            opcionInicial.textContent = !universidadId
                ? "Primero seleccione una universidad"
                : hayCarreras
                    ? "Seleccione una carrera"
                    : "No hay carreras registradas para esta universidad";

            carreraSelect.disabled = !universidadId || !hayCarreras;

            if (carreraSeleccionada) {
                const encontrada = opciones.find(opcion =>
                    opcion.value === carreraSeleccionada
                    && opcion.dataset.universidad === universidadId);

                if (encontrada) {
                    carreraSelect.value = encontrada.value;
                } else if (universidadId) {
                    // Carrera guardada antes que ya no figura entre las activas: se conserva para no perderla
                    const temporal = new Option(carreraSeleccionada, carreraSeleccionada, true, true);
                    temporal.dataset.temporal = "1";
                    carreraSelect.add(temporal);
                    carreraSelect.disabled = false;
                }
            }
        }

        universidadSelect.addEventListener("change", function () {
            filtrar();
        });

        filtrar();

        return { filtrar: filtrar };
    }

    const carrerasNuevo = configurarCarreras("idUniversidad", "carrera");
    const carrerasEditar = configurarCarreras("edit-universidad", "edit-carrera");

    // =========================
    // MODAL
    // =========================

    window.abrirModal = function () {
        document.getElementById('formGraduado').reset();
        if (carrerasNuevo) {
            carrerasNuevo.filtrar();
        }
        modalGraduado.style.display = "flex";
    };

    window.cerrarModal = function () {
        modalGraduado.style.display = "none";
		document.getElementById('formGraduado').reset();
        if (carrerasNuevo) {
            carrerasNuevo.filtrar();
        }
    };
	
	window.abrirModalEditar = function (idGraduado,documento,nombre,carrera, universidad, fecha) {
		document.getElementById("edit-id").value = idGraduado;
		document.getElementById("edit-documento").value = documento;
		document.getElementById("edit-nombre").value = nombre;
		document.getElementById("edit-universidad").value = universidad;
		if (carrerasEditar) {
			carrerasEditar.filtrar(carrera);
		}
		document.getElementById("edit-fecha").value = fecha;
		
	    modalEditar.style.display = "flex";
	};
	
	window.cerrarModalEditar = function () {
	    modalEditar.style.display = "none";
		document.getElementById('formEdit').reset();
		if (carrerasEditar) {
			carrerasEditar.filtrar();
		}
	};
	
	window.eliminarGraduado = function(id, nombre,documento) {

	    if (confirm("¿Seguro que deseas eliminar al graduado " + nombre +" con documento de identidad "+documento+"?")) {

	        window.location.href =
	           contextPath + "/graduados/eliminar?id=" + id;
	    }
	}


    // =========================
    // FILTRO
    // =========================

    const filtroColumna = document.getElementById("filtroColumna");
    const buscarGraduado = document.getElementById("buscarGraduado");
    const tabla = document.getElementById("tablaClientes");

    console.log("Select:", filtroColumna);
    console.log("Input:", buscarGraduado);
    console.log("Tabla:", tabla);

    if (!filtroColumna || !buscarGraduado || !tabla) {
        console.error("No se encontraron los elementos del filtro.");
        return;
    }

    function filtrarGraduados() {

        const columna = filtroColumna.value;
        const texto = buscarGraduado.value.toLowerCase().trim();

        console.log("Columna:", columna);
        console.log("Texto:", texto);

        const filas = tabla.querySelectorAll("tbody tr");

        console.log("Filas encontradas:", filas.length);

        filas.forEach(function (fila) {

            // Si no seleccionó columna,
            // mostrar todas las filas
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

            console.log(
                "Contenido:",
                contenido,
                "Buscando:",
                texto
            );

            if (contenido.includes(texto)) {
                fila.style.display = "";
            } else {
                fila.style.display = "none";
            }
        });
    }

    filtroColumna.addEventListener("change", filtrarGraduados);
    buscarGraduado.addEventListener("input", filtrarGraduados);
});