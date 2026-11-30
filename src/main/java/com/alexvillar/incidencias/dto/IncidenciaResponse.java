package com.alexvillar.incidencias.dto;

import java.time.LocalDateTime;

import com.alexvillar.incidencias.model.Estado;
import com.alexvillar.incidencias.model.Incidencia;
import com.alexvillar.incidencias.model.Prioridad;

public record IncidenciaResponse(
        Long id,
        String titulo,
        String descripcion,
        Prioridad prioridad,
        Estado estado,
        LocalDateTime fechaCreacion,
        UsuarioResponse usuario) {

    public static IncidenciaResponse from(Incidencia incidencia) {
        return new IncidenciaResponse(
                incidencia.getId(),
                incidencia.getTitulo(),
                incidencia.getDescripcion(),
                incidencia.getPrioridad(),
                incidencia.getEstado(),
                incidencia.getFechaCreacion(),
                UsuarioResponse.from(incidencia.getUsuario()));
    }
}
