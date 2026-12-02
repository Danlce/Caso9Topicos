
document.addEventListener("DOMContentLoaded", function () {

    // =========================
    // FILTRO DE TITULOS
    // =========================

    const filtroColumna = document.getElementById("filtroColumna");
    const buscarTitulo = document.getElementById("buscarTitulo");
    const tabla = document.getElementById("tablaTitulos");

    if (filtroColumna && buscarTitulo && tabla) {
        function filtrarTitulos() {
            const columna = filtroColumna.value;
            const texto = buscarTitulo.value.toLowerCase().trim();
            const filas = tabla.querySelectorAll("tbody tr");

            filas.forEach(function (fila) {
                if (columna === "") {
                    fila.style.display = "";
                    return;
                }

                const celda = fila.cells[Number(columna)];

                if (!celda) {
                    fila.style.display = "none";
                    return;
                }

                fila.style.display = celda.textContent
                    .toLowerCase()
                    .trim()
                    .includes(texto) ? "" : "none";
            });
        }

        filtroColumna.addEventListener("change", filtrarTitulos);
        buscarTitulo.addEventListener("input", filtrarTitulos);
    }

    // =========================
    // CARRERAS POR UNIVERSIDAD
    // =========================

    function configurarCarreras(idUniversidad, idCarrera) {
        const universidadSelect = document.getElementById(idUniversidad);
        const carreraSelect = document.getElementById(idCarrera);

        if (!universidadSelect || !carreraSelect) {
            return null;
        }

        const opcionInicial = carreraSelect.options[0];

        const opcionesOriginales = Array.from(carreraSelect.options)
            .filter(opcion => opcion.dataset.universidad);

        function filtrarCarreras(carreraSeleccionada = "") {
            const universidadId = universidadSelect.value;
            let hayCarreras = false;

            opcionesOriginales.forEach(function (opcion) {
                const coincide =
                    universidadId !== "" &&
                    opcion.dataset.universidad === universidadId;

                opcion.hidden = !coincide;
                opcion.disabled = !coincide;

                if (coincide) {
                    hayCarreras = true;
                }
            });

            carreraSelect.value = "";

            if (opcionInicial) {
                opcionInicial.textContent = !universidadId
                    ? "Primero seleccione una universidad"
                    : hayCarreras
                        ? "Seleccione una carrera"
                        : "No hay carreras registradas para esta universidad";
            }

            carreraSelect.disabled = !universidadId || !hayCarreras;

            if (carreraSeleccionada && hayCarreras) {
                const opcionEncontrada = opcionesOriginales.find(
                    opcion =>
                        opcion.value === String(carreraSeleccionada) &&
                        opcion.dataset.universidad === universidadId
                );

                if (opcionEncontrada) {
                    carreraSelect.value = opcionEncontrada.value;
                }
            }
        }

        universidadSelect.addEventListener("change", function () {
            filtrarCarreras();
        });

        filtrarCarreras();

        return {
            filtrar: filtrarCarreras
        };
    }

    // IMPORTANTE: estos IDs coinciden con tu JSP.
    const carrerasNuevo = configurarCarreras(
        "universidadNuevo",
        "carreraNuevo"
    );

    const carrerasEditar = configurarCarreras(
        "universidadEditar",
        "carreraEditar"
    );

    // =========================
    // NUEVO TITULO: AUTOCOMPLETAR CON LOS DATOS DEL GRADUADO
    // =========================

    const graduadoNuevo = document.getElementById("graduadoTitulo");
    const universidadNuevo = document.getElementById("universidadNuevo");

    if (graduadoNuevo && universidadNuevo && carrerasNuevo) {
        graduadoNuevo.addEventListener("change", function () {
            const opcion = graduadoNuevo.options[graduadoNuevo.selectedIndex];

            if (!opcion || !opcion.value) {
                return;
            }

            // Primero la universidad (filtra la lista de carreras) y luego la carrera del graduado
            universidadNuevo.value = opcion.dataset.universidad || "";
            carrerasNuevo.filtrar(opcion.dataset.carrera || "");
        });
    }

    // =========================
    // FECHA DE EMISION: BOTON "HOY"
    // =========================

    window.ponerFechaHoy = function () {
        const campo = document.getElementById("fechaEmision");

        if (!campo) return;

        // Fecha local del equipo (toISOString usaría UTC y podría dar el día siguiente)
        const hoy = new Date();
        const mes = String(hoy.getMonth() + 1).padStart(2, "0");
        const dia = String(hoy.getDate()).padStart(2, "0");

        campo.value = hoy.getFullYear() + "-" + mes + "-" + dia;
        campo.dispatchEvent(new Event("input", { bubbles: true }));
        campo.dispatchEvent(new Event("change", { bubbles: true }));
    };

    // =========================
    // MODAL NUEVO TITULO
    // =========================

    window.abrirModalTitulo = function () {
        const formulario = document.getElementById("formTitulo");
        const modal = document.getElementById("modalTitulo");

        if (formulario) {
            formulario.reset();
        }

        if (carrerasNuevo) {
            carrerasNuevo.filtrar();
        }

        if (modal) {
            modal.style.display = "flex";
        }
    };

    window.cerrarModalTitulo = function () {
        const modal = document.getElementById("modalTitulo");
        const formulario = document.getElementById("formTitulo");

        if (modal) {
            modal.style.display = "none";
        }

        if (formulario) {
            formulario.reset();
        }

        if (carrerasNuevo) {
            carrerasNuevo.filtrar();
        }
    };

    // =========================
    // MODAL EDITAR TITULO
    // =========================

    window.abrirModalEditarTitulo = function (boton) {
        if (!boton) return;

        const asignaciones = {
            editarIdTitulo: boton.dataset.id,
            editarGraduadoTitulo: boton.dataset.graduado,
            editarFechaEmision: boton.dataset.fecha,
            editarEstadoTitulo: boton.dataset.estado
        };

        Object.entries(asignaciones).forEach(function ([id, valor]) {
            const campo = document.getElementById(id);

            if (campo) {
                campo.value = valor || "";
            }
        });

        const universidadSelect =
            document.getElementById("universidadEditar");

        const carreraSelect =
            document.getElementById("carreraEditar");

        const universidadId = boton.dataset.universidad || "";
        const carreraNombre = boton.dataset.carrera || "";

        if (universidadSelect && carreraSelect) {
            // Seleccionar la universidad antes de filtrar las carreras.
            universidadSelect.value = universidadId;

            if (carrerasEditar) {
                // Filtra y selecciona la carrera del título.
                carrerasEditar.filtrar(carreraNombre);
            } else {
                universidadSelect.dispatchEvent(new Event("change"));
                carreraSelect.value = carreraNombre;
            }
        }

        const modal = document.getElementById("modalEditarTitulo");

        if (modal) {
            modal.style.display = "flex";
        }
    };

    window.cerrarModalEditarTitulo = function () {
        const modal = document.getElementById("modalEditarTitulo");

        if (modal) {
            modal.style.display = "none";
        }
    };

    // =========================
    // ELIMINAR TITULO MEDIANTE POST
    // =========================

    window.eliminarTitulo = function (idTitulo, nombre) {
        const confirmar = confirm(
            `¿Está seguro de eliminar el título de "${nombre}"?`
        );

        if (!confirmar) return;

        const contextPath =
            typeof window.contextPath === "string"
                ? window.contextPath
                : "";

        const formulario = document.createElement("form");
        formulario.method = "POST";
        formulario.action = contextPath + "/titulos/eliminar";

        const campoId = document.createElement("input");
        campoId.type = "hidden";
        campoId.name = "id";
        campoId.value = idTitulo;

        formulario.appendChild(campoId);

        // Token CSRF de Spring Security, si está disponible.
        const token = document.querySelector('meta[name="_csrf"]');
        const nombreToken = document.querySelector(
            'meta[name="_csrf_parameterName"]'
        );

        if (token) {
            const campoToken = document.createElement("input");
            campoToken.type = "hidden";
            campoToken.name = nombreToken
                ? nombreToken.content
                : "_csrf";
            campoToken.value = token.content;
            formulario.appendChild(campoToken);
        }

        document.body.appendChild(formulario);
        formulario.submit();
    };
	

	/* ==================================
	   FIRMA DIGITALIZADA DE TITULOS
	   ================================== */

	let canvasFirma = null;
	let contextoFirma = null;
	let dibujandoFirma = false;
	let firmaTieneTrazos = false;
	let firmaDpr = 1;

	function inicializarCanvasFirma() {
	    canvasFirma = document.getElementById("canvasFirma");

	    if (!canvasFirma) return;

	    contextoFirma = canvasFirma.getContext("2d");

	    // Configurar el tamaño real del lienzo según la pantalla.
	    const rect = canvasFirma.getBoundingClientRect();
	    firmaDpr = window.devicePixelRatio || 1;

	    canvasFirma.width = Math.round(rect.width * firmaDpr);
	    canvasFirma.height = Math.round(rect.height * firmaDpr);

	    contextoFirma.setTransform(
	        firmaDpr, 0, 0, firmaDpr, 0, 0
	    );

	    contextoFirma.lineWidth = 2.5;
	    contextoFirma.lineCap = "round";
	    contextoFirma.lineJoin = "round";
	    contextoFirma.strokeStyle = "#111827";

	    // Pointer Events: mouse, lápiz táctil o dedo.
	    canvasFirma.onpointerdown = function (evento) {
	        evento.preventDefault();

	        dibujandoFirma = true;
	        firmaTieneTrazos = true;

	        canvasFirma.setPointerCapture(evento.pointerId);

	        const punto = obtenerPuntoFirma(evento);
	        contextoFirma.beginPath();
	        contextoFirma.moveTo(punto.x, punto.y);
	    };

	    canvasFirma.onpointermove = function (evento) {
	        if (!dibujandoFirma) return;

	        evento.preventDefault();

	        const punto = obtenerPuntoFirma(evento);
	        contextoFirma.lineTo(punto.x, punto.y);
	        contextoFirma.stroke();
	    };

	    function terminarTrazo() {
	        if (!dibujandoFirma) return;

	        dibujandoFirma = false;
	        contextoFirma.closePath();
	    }

	    canvasFirma.onpointerup = terminarTrazo;
	    canvasFirma.onpointercancel = terminarTrazo;
	    canvasFirma.onlostpointercapture = terminarTrazo;
	}

	function obtenerPuntoFirma(evento) {
	    const rect = canvasFirma.getBoundingClientRect();

	    return {
	        x: evento.clientX - rect.left,
	        y: evento.clientY - rect.top
	    };
	}

	function abrirModalFirma(idTitulo) {
	    const modal = document.getElementById("modalFirma");
	    const campoId = document.getElementById("firmaIdTitulo");

	    if (!modal || !campoId) return;

	    campoId.value = idTitulo;
	    document.getElementById("firmaBase64").value = "";

	    modal.style.display = "flex";

	    // Esperar a que el modal sea visible antes de medir el canvas.
	    requestAnimationFrame(function () {
	        inicializarCanvasFirma();
	    });
	}

	function limpiarFirma() {
	    if (!canvasFirma || !contextoFirma) return;

	    const rect = canvasFirma.getBoundingClientRect();

	    contextoFirma.clearRect(
	        0, 0, rect.width, rect.height
	    );

	    contextoFirma.beginPath();
	    firmaTieneTrazos = false;
	    dibujandoFirma = false;
	}

	function cerrarModalFirma() {
	    const modal = document.getElementById("modalFirma");

	    if (modal) {
	        modal.style.display = "none";
	    }

	    limpiarFirma();
	}

	// Registrar el envío del formulario de firma.
	const formularioFirma = document.getElementById("formFirma");

	if (formularioFirma) {
	    formularioFirma.addEventListener("submit", function (evento) {
	        evento.preventDefault();

	        const campoFirma = document.getElementById("firmaBase64");
	        const campoId = document.getElementById("firmaIdTitulo");

	        if (!canvasFirma || !contextoFirma || !firmaTieneTrazos) {
	            alert("Debes dibujar una firma antes de guardarla.");
	            return;
	        }

	        if (!campoId || !campoId.value) {
	            alert("No se ha seleccionado un título.");
	            return;
	        }

	        if (!campoFirma) {
	            console.error("No se encontró el campo firmaBase64.");
	            return;
	        }

	        try {
	            campoFirma.value = canvasFirma.toDataURL("image/png");

	            console.log("ID del título:", campoId.value);
	            console.log("Longitud Base64:", campoFirma.value.length);
	            console.log("Prefijo:", campoFirma.value.substring(0, 22));

	            if (campoFirma.value.length <= 22) {
	                alert("La imagen de la firma está vacía.");
	                return;
	            }

	            // Envía el formulario sin volver a disparar este listener.
	            formularioFirma.submit();

	        } catch (error) {
	            console.error("Error al convertir la firma:", error);
	            alert("No se pudo preparar la imagen de la firma.");
	        }
	    });
	}

	window.abrirModalFirma = abrirModalFirma;
	window.cerrarModalFirma = cerrarModalFirma;
	window.limpiarFirma = limpiarFirma;
});