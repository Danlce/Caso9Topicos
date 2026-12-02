// Sprint 7 - TASK-06 / TASK-07: pantalla de carga masiva con progreso y resumen.
// Dos pasos: 1) validar y ver la vista previa (no guarda nada); 2) confirmar la importación.
(function () {
    const MAX_BYTES = 5 * 1024 * 1024;
    const EXTENSIONES = ['csv', 'xlsx'];

    const form = document.getElementById('formCarga');
    const input = document.getElementById('archivo');
    const zona = document.getElementById('zonaArchivo');
    const nombreArchivo = document.getElementById('nombreArchivo');
    const btn = document.getElementById('btnCargar');
    const btnConfirmar = document.getElementById('btnConfirmar');
    const progreso = document.getElementById('progreso');
    const barra = document.getElementById('barra');
    const textoProgreso = document.getElementById('textoProgreso');
    const mensaje = document.getElementById('mensajeGeneral');
    const resumen = document.getElementById('resumen');
    const contenedorErrores = document.getElementById('contenedorErrores');
    const cuerpoErrores = document.querySelector('#tablaErrores tbody');
    const contenedorPrevia = document.getElementById('contenedorPrevia');
    const cuerpoPrevia = document.querySelector('#tablaPrevia tbody');

    function extension(nombre) {
        const i = nombre.lastIndexOf('.');
        return i < 0 ? '' : nombre.substring(i + 1).toLowerCase();
    }

    function mostrarMensaje(texto, tipo) {
        mensaje.textContent = texto;
        mensaje.className = 'cm-mensaje ' + (tipo === 'ok' ? 'cm-mensaje-ok' : 'cm-mensaje-error');
        mensaje.hidden = false;
    }

    function limpiarResultados() {
        mensaje.hidden = true;
        resumen.hidden = true;
        contenedorErrores.hidden = true;
        cuerpoErrores.innerHTML = '';
        contenedorPrevia.hidden = true;
        cuerpoPrevia.innerHTML = '';
        btnConfirmar.hidden = true;
    }

    // Validación previa en el navegador (el servidor vuelve a validar todo)
    function elegir(archivo) {
        limpiarResultados();
        if (!archivo) {
            btn.disabled = true;
            nombreArchivo.textContent = 'Arrastre el archivo aquí o haga clic para elegirlo';
            return;
        }
        nombreArchivo.textContent = archivo.name + ' (' + Math.ceil(archivo.size / 1024) + ' KB)';
        if (!EXTENSIONES.includes(extension(archivo.name))) {
            mostrarMensaje('Formato no permitido. Solo se aceptan archivos .csv y .xlsx.', 'error');
            btn.disabled = true;
        } else if (archivo.size > MAX_BYTES) {
            mostrarMensaje('El archivo supera el tamaño máximo de 5 MB.', 'error');
            btn.disabled = true;
        } else {
            btn.disabled = false;
        }
    }

    input.addEventListener('change', () => elegir(input.files[0]));

    ['dragenter', 'dragover'].forEach(ev => zona.addEventListener(ev, e => {
        e.preventDefault();
        zona.classList.add('cm-zona-activa');
    }));
    ['dragleave', 'drop'].forEach(ev => zona.addEventListener(ev, e => {
        e.preventDefault();
        zona.classList.remove('cm-zona-activa');
    }));
    zona.addEventListener('drop', e => {
        if (e.dataTransfer.files.length) {
            input.files = e.dataTransfer.files;
            elegir(input.files[0]);
        }
    });

    function enviar(modo) {
        const archivo = input.files[0];
        if (!archivo) return;

        limpiarResultados();
        btn.disabled = true;
        progreso.hidden = false;
        barra.style.width = '0%';
        textoProgreso.textContent = 'Subiendo... 0%';

        const datos = new FormData();
        datos.append('archivo', archivo);
        datos.append('modo', modo);

        // XMLHttpRequest permite medir el progreso de subida
        const xhr = new XMLHttpRequest();
        xhr.open('POST', form.action);
        xhr.responseType = 'json';

        xhr.upload.onprogress = ev => {
            if (ev.lengthComputable) {
                const pct = Math.round(ev.loaded / ev.total * 100);
                barra.style.width = pct + '%';
                textoProgreso.textContent = pct < 100 ? 'Subiendo... ' + pct + '%'
                    : (modo === 'validar' ? 'Validando filas...' : 'Validando e insertando filas...');
            }
        };

        xhr.onload = () => {
            progreso.hidden = true;
            btn.disabled = false;
            const r = xhr.response || {};
            if (xhr.status === 401) {
                window.location.href = '/';
                return;
            }
            pintarResultado(r, xhr.status);
        };

        xhr.onerror = () => {
            progreso.hidden = true;
            btn.disabled = false;
            mostrarMensaje('No se pudo conectar con el servidor.', 'error');
        };

        xhr.send(datos);
    }

    form.addEventListener('submit', e => {
        e.preventDefault();
        enviar('validar');
    });

    btnConfirmar.addEventListener('click', () => {
        if (confirm('Se importarán las filas válidas de la vista previa. ¿Confirmar?')) {
            enviar('importar');
        }
    });

    function fila(tbody, valores) {
        const tr = document.createElement('tr');
        // textContent: los datos del archivo nunca se insertan como HTML
        valores.forEach(v => {
            const td = document.createElement('td');
            td.textContent = v;
            tr.appendChild(td);
        });
        tbody.appendChild(tr);
    }

    function pintarResultado(r, status) {
        const previa = r.simulacion === true;
        if (r.errorGeneral) {
            mostrarMensaje(r.errorGeneral, 'error');
        } else if (status === 200 && previa) {
            if (r.validas > 0) {
                mostrarMensaje('Vista previa lista: ' + r.validas + ' filas válidas'
                    + (r.rechazadas > 0 ? ' y ' + r.rechazadas + ' rechazadas (no se importarán).' : '.')
                    + ' Revise y pulse «Confirmar importación».', r.rechazadas > 0 ? 'error' : 'ok');
                btnConfirmar.hidden = false;
            } else {
                mostrarMensaje('Ninguna fila es válida: corrija el archivo y vuelva a validarlo.', 'error');
            }
        } else if (status === 200) {
            const t = r.rechazadas > 0
                ? 'Importación completada con observaciones: revise las filas rechazadas.'
                : 'Importación completada: todos los graduados se guardaron.';
            mostrarMensaje(t, r.rechazadas > 0 ? 'error' : 'ok');
        }

        if (typeof r.totalFilas === 'number' && r.totalFilas > 0) {
            document.getElementById('rTotal').textContent = r.totalFilas;
            document.getElementById('rInsertadas').textContent = previa ? r.validas : r.insertadas;
            document.getElementById('rInsertadasTexto').textContent = previa ? 'Válidas' : 'Insertadas';
            document.getElementById('rRechazadas').textContent = r.rechazadas;
            document.getElementById('rTiempo').textContent = (r.duracionMs / 1000).toFixed(2);
            resumen.hidden = false;
        }

        if (previa && Array.isArray(r.vistaPrevia) && r.vistaPrevia.length) {
            r.vistaPrevia.forEach(f => fila(cuerpoPrevia, [f.fila, f.documento, f.nombre, f.carrera, f.fechaGraduacion, f.correo]));
            contenedorPrevia.hidden = false;
        }

        if (Array.isArray(r.errores) && r.errores.length) {
            r.errores.forEach(err => fila(cuerpoErrores, [err.fila, err.documento || '—', err.motivo]));
            contenedorErrores.hidden = false;
        }
    }
})();
