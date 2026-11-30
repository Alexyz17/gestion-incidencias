package com.alexvillar.incidencias.exception;

public class IncidenciaNoEncontradaException extends RuntimeException {

    public IncidenciaNoEncontradaException(Long id) {
        super("No existe la incidencia " + id);
    }
}
