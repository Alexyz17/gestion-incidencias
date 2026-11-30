'use strict';

const API = '/api/incidencias';
const TEXTO = {
    ABIERTA: 'Abierta', EN_CURSO: 'En curso', CERRADA: 'Cerrada',
    BAJA: 'Baja', MEDIA: 'Media', ALTA: 'Alta'
};
const formatoFecha = new Intl.DateTimeFormat('es-ES', { dateStyle: 'short', timeStyle: 'short' });

const filtro = document.getElementById('filtro-estado');
const filas = document.getElementById('filas');
const errorListado = document.getElementById('error-listado');
const estadoListado = document.getElementById('estado-listado');
const form = document.getElementById('form-incidencia');
const errorForm = document.getElementById('error-form');

let peticionEnCurso;

/** Pide las incidencias a la API (el filtro lo aplica el servidor) y las pinta. */
async function cargarIncidencias() {
    // Si se cambia el filtro rápido, cancela la petición anterior para que no llegue tarde y la pise
    peticionEnCurso?.abort();
    peticionEnCurso = new AbortController();

    const url = filtro.value ? `${API}?estado=${encodeURIComponent(filtro.value)}` : API;
    mostrar(errorListado, '');
    estadoListado.textContent = 'Cargando…';

    try {
        const respuesta = await fetch(url, { signal: peticionEnCurso.signal });
        if (!respuesta.ok) {
            throw new Error((await leerProblema(respuesta))?.detail ?? `Error ${respuesta.status}`);
        }
        pintar(await respuesta.json());
    } catch (e) {
        if (e.name === 'AbortError') return;
        filas.replaceChildren();
        estadoListado.textContent = '';
        mostrar(errorListado, `No se han podido cargar las incidencias. ${textoDeError(e)}`);
    }
}

function pintar(incidencias) {
    // textContent y no innerHTML: lo que escribe el usuario nunca se interpreta como HTML (XSS)
    filas.replaceChildren(...incidencias.map(i => {
        const tr = document.createElement('tr');
        tr.append(
            celda(i.id),
            celda(i.titulo),
            celda(etiqueta(i.prioridad)),
            celda(etiqueta(i.estado)),
            celda(i.usuario ? i.usuario.nombre : '—'),
            celda(formatoFecha.format(new Date(i.fechaCreacion)))
        );
        return tr;
    }));
    estadoListado.textContent = incidencias.length === 0 ? 'No hay incidencias con este filtro.' : '';
}

function celda(contenido) {
    const td = document.createElement('td');
    td.append(contenido instanceof Node ? contenido : String(contenido));
    return td;
}

function etiqueta(valor) {
    const span = document.createElement('span');
    span.className = `etiqueta ${valor}`;
    span.textContent = TEXTO[valor] ?? valor;
    return span;
}

async function crearIncidencia(evento) {
    evento.preventDefault();
    limpiarErroresForm();
    if (!form.checkValidity()) {
        form.querySelectorAll(':invalid').forEach(campo => marcarCampo(campo.name, campo.validationMessage));
        return;
    }

    const datos = Object.fromEntries(new FormData(form));
    const boton = form.querySelector('button');
    boton.disabled = true;
    try {
        const respuesta = await fetch(API, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ ...datos, descripcion: datos.descripcion.trim() || null })
        });
        if (!respuesta.ok) {
            const problema = await leerProblema(respuesta);
            // Errores por campo del 400 de la API (validación del servidor)
            Object.entries(problema?.errores ?? {}).forEach(([campo, mensaje]) => marcarCampo(campo, mensaje));
            throw new Error(problema?.detail ?? `Error ${respuesta.status}`);
        }
        form.reset();
        filtro.value = ''; // con un filtro activo, la nueva podría no verse
        await cargarIncidencias();
    } catch (e) {
        mostrar(errorForm, `No se ha podido crear la incidencia. ${textoDeError(e)}`);
    } finally {
        boton.disabled = false;
    }
}

function marcarCampo(nombre, mensaje) {
    form.elements[nombre]?.setAttribute('aria-invalid', 'true');
    const p = form.querySelector(`[data-campo="${nombre}"]`);
    if (p) p.textContent = mensaje;
}

function limpiarErroresForm() {
    mostrar(errorForm, '');
    form.querySelectorAll('[aria-invalid]').forEach(campo => campo.removeAttribute('aria-invalid'));
    form.querySelectorAll('.error-campo').forEach(p => { p.textContent = ''; });
}

/** Los errores de la API llegan como ProblemDetail: { title, status, detail, errores? } */
async function leerProblema(respuesta) {
    try {
        return await respuesta.json();
    } catch {
        return null;
    }
}

function textoDeError(e) {
    // fetch lanza TypeError cuando no llega a haber respuesta (servidor caído, sin red)
    return e instanceof TypeError ? 'No hay conexión con el servidor.' : e.message;
}

function mostrar(elemento, texto) {
    elemento.textContent = texto;
    elemento.hidden = !texto;
}

filtro.addEventListener('change', cargarIncidencias);
form.addEventListener('submit', crearIncidencia);
cargarIncidencias();
