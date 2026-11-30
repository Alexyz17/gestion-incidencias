package com.alexvillar.incidencias.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.alexvillar.incidencias.model.Estado;
import com.alexvillar.incidencias.model.Incidencia;

public interface IncidenciaRepository extends JpaRepository<Incidencia, Long> {

    // LEFT JOIN FETCH: trae el usuario en la misma consulta (evita N+1) sin perder las no asignadas
    @Query("""
            SELECT i FROM Incidencia i LEFT JOIN FETCH i.usuario
            WHERE :estado IS NULL OR i.estado = :estado
            ORDER BY i.fechaCreacion DESC, i.id DESC
            """)
    List<Incidencia> buscar(@Param("estado") Estado estado);
}
