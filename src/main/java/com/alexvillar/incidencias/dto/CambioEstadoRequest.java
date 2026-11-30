package com.alexvillar.incidencias.dto;

import com.alexvillar.incidencias.model.Estado;

import jakarta.validation.constraints.NotNull;

public record CambioEstadoRequest(@NotNull Estado estado) {
}
