// Mi universidad (Administrador Local): facultades y carreras de su universidad en una sola pantalla.
// No hay selector de universidad: el servidor siempre usa la universidad de la cuenta.

function mostrarModal(id) {
    const m = document.getElementById(id);
    if (m) m.style.display = "flex";
}

function ocultarModal(id) {
    const m = document.getElementById(id);
    if (m) m.style.display = "none";
}

// ==========================================
// FACULTAD NUEVA
// ==========================================

function abrirModalFacultad() {
    const form = document.getElementById("formFacultad");
    if (form) form.reset();
    actualizarNuevoRector();
    mostrarModal("modalFacultad");
}

function cerrarModalFacultad() {
    ocultarModal("modalFacultad");
    const form = document.getElementById("formFacultad");
    if (form) form.reset();
    actualizarNuevoRector();
}

// Si se elige «+ Crear nuevo rector», se piden sus datos en el mismo formulario
function actualizarNuevoRector() {
    const sel = document.getElementById("rectorFacultad");
    const bloque = document.getElementById("nuevoRector");
    if (!sel || !bloque) return;
    const nuevo = sel.value === "nuevo";
    bloque.style.display = nuevo ? "block" : "none";
    ["rectorNombre", "rectorCorreo", "rectorClave"].forEach(function (id) {
        const campo = document.getElementById(id);
        if (!campo) return;
        campo.required = nuevo;
        if (!nuevo) campo.value = "";
    });
}

// ==========================================
// FACULTAD: EDITAR Y ELIMINAR
// ==========================================

function abrirModalEditarFacultad(id, nombre, idRector) {
    document.getElementById("editarIdFacultad").value = id;
    document.getElementById("editarNombreFacultad").value = nombre;
    document.getElementById("editarRectorFacultad").value = idRector;
    mostrarModal("modalEditarFacultad");
}

function cerrarModalEditarFacultad() {
    ocultarModal("modalEditarFacultad");
}

function eliminarFacultad(nombre, id) {
    if (confirm('¿Está seguro de eliminar la facultad "' + nombre + '"?')) {
        window.location.href = contextPath + "/facultades/eliminar?id=" + encodeURIComponent(id);
    }
}

// ==========================================
// CARRERA NUEVA (se abre desde su facultad)
// ==========================================

function abrirModalCarrera(idFacultad, nombreFacultad) {
    const form = document.getElementById("formCarrera");
    if (form) form.reset();
    document.getElementById("facultadCarrera").value = idFacultad;
    document.getElementById("nombreFacultadCarrera").textContent = nombreFacultad;
    mostrarModal("modalCarrera");
}

function cerrarModalCarrera() {
    ocultarModal("modalCarrera");
    const form = document.getElementById("formCarrera");
    if (form) form.reset();
}

// ==========================================
// CARRERA: EDITAR Y ELIMINAR
// ==========================================

// Selecciona la opción; si el valor guardado no está en la lista, la agrega para no perderlo
function elegirOpcion(select, valor) {
    const existe = Array.prototype.some.call(select.options, function (o) { return o.value === valor; });
    if (!existe && valor) {
        const o = document.createElement("option");
        o.value = valor;
        o.textContent = valor;
        select.appendChild(o);
    }
    select.value = valor;
}

function abrirModalEditarCarrera(idCarrera, nombre, duracionAnos, grado, modalidad, estado, idFacultad) {
    document.getElementById("editarIdCarrera").value = idCarrera;
    document.getElementById("editarNombreCarrera").value = nombre;
    document.getElementById("editarDuracionAnos").value = duracionAnos;
    elegirOpcion(document.getElementById("editarGrado"), grado);
    elegirOpcion(document.getElementById("editarModalidad"), modalidad);
    elegirOpcion(document.getElementById("editarEstadoCarrera"), estado);
    document.getElementById("editarFacultadCarrera").value = idFacultad;
    mostrarModal("modalEditarCarrera");
}

function cerrarModalEditarCarrera() {
    ocultarModal("modalEditarCarrera");
}

function eliminarCarrera(idCarrera, nombre) {
    if (confirm('¿Está seguro de eliminar la carrera "' + nombre + '"?')) {
        window.location.href = contextPath + "/carreras/eliminar?id=" + encodeURIComponent(idCarrera);
    }
}

// ==========================================
// BÚSQUEDA: facultades y carreras
// ==========================================

document.addEventListener("DOMContentLoaded", function () {

    const selRector = document.getElementById("rectorFacultad");
    if (selRector) selRector.addEventListener("change", actualizarNuevoRector);

    const buscar = document.getElementById("buscarOferta");
    if (!buscar) return;

    buscar.addEventListener("input", function () {
        const texto = buscar.value.toLowerCase().trim();
        let visibles = 0;

        document.querySelectorAll(".mu-facultad").forEach(function (fac) {
            const nombre = fac.querySelector(".mu-fac-nombre").textContent.toLowerCase();
            const coincideFacultad = texto === "" || nombre.includes(texto);
            const filas = fac.querySelectorAll(".mu-fila-carrera");
            let carrerasVisibles = 0;

            filas.forEach(function (fila) {
                const coincide = texto === "" || coincideFacultad
                    || fila.querySelector(".mu-carrera-nombre").textContent.toLowerCase().includes(texto);
                fila.style.display = coincide ? "" : "none";
                if (coincide) carrerasVisibles++;
            });

            const mostrar = coincideFacultad || carrerasVisibles > 0;
            fac.style.display = mostrar ? "" : "none";
            if (mostrar) visibles++;
        });

        const aviso = document.getElementById("sinResultadosOferta");
        if (aviso) aviso.classList.toggle("oculto", visibles > 0 || texto === "");
    });
});
