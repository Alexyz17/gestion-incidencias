package com.alexvillar.incidencias.exception;

public class IncidenciaCerradaException extends RuntimeException {

    public IncidenciaCerradaException(Long id) {
        super("La incidencia " + id + " está cerrada y no admite cambios de estado");
    }
}
