package com.alexvillar.incidencias.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.hibernate.Hibernate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import com.alexvillar.incidencias.model.Estado;
import com.alexvillar.incidencias.model.Incidencia;

/** Ejecuta la consulta contra el schema.sql real (H2), con sus 4 incidencias de ejemplo. */
@DataJpaTest
class IncidenciaRepositoryTest {

    @Autowired
    private IncidenciaRepository repository;

    @Test
    void sinEstadoDevuelveTodasDeLaMasRecienteALaMasAntigua() {
        List<Incidencia> todas = repository.buscar(null);

        assertThat(todas).hasSize(4);
        assertThat(todas).extracting(Incidencia::getFechaCreacion)
                .isSortedAccordingTo((a, b) -> b.compareTo(a));
    }

    @Test
    void conEstadoFiltraYTraeElUsuarioEnLaMismaConsulta() {
        List<Incidencia> abiertas = repository.buscar(Estado.ABIERTA);

        assertThat(abiertas).hasSize(2).allMatch(i -> i.getEstado() == Estado.ABIERTA);
        // Si no hubiera JOIN FETCH, el usuario sería un proxy LAZY sin inicializar (N+1 al serializar)
        assertThat(abiertas).filteredOn(i -> i.getUsuario() != null)
                .isNotEmpty()
                .allMatch(i -> Hibernate.isInitialized(i.getUsuario()));
    }
}
