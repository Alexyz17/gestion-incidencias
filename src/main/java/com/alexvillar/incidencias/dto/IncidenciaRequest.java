package com.alexvillar.incidencias.dto;

import com.alexvillar.incidencias.model.Prioridad;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record IncidenciaRequest(
        @NotBlank @Size(max = 100) String titulo,
        @Size(max = 2000) String descripcion,
        @NotNull Prioridad prioridad,
        Long usuarioId) {
}
