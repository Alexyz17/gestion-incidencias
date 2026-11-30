package com.alexvillar.incidencias.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.temporal.ChronoUnit;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.alexvillar.incidencias.dto.IncidenciaRequest;
import com.alexvillar.incidencias.dto.IncidenciaResponse;
import com.alexvillar.incidencias.exception.IncidenciaCerradaException;
import com.alexvillar.incidencias.exception.IncidenciaNoEncontradaException;
import com.alexvillar.incidencias.model.Estado;
import com.alexvillar.incidencias.model.Incidencia;
import com.alexvillar.incidencias.model.Prioridad;
import com.alexvillar.incidencias.repository.IncidenciaRepository;
import com.alexvillar.incidencias.repository.UsuarioRepository;

@ExtendWith(MockitoExtension.class)
class IncidenciaServiceTest {

    @Mock
    private IncidenciaRepository incidenciaRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @InjectMocks
    private IncidenciaService service;

    @Test
    void crearDejaLaIncidenciaAbiertaConFechaYSinUsuario() {
        when(incidenciaRepository.save(any(Incidencia.class))).thenAnswer(inv -> inv.getArgument(0));

        IncidenciaResponse creada = service.crear(
                new IncidenciaRequest("VPN caída", null, Prioridad.ALTA, null));

        assertThat(creada.estado()).isEqualTo(Estado.ABIERTA);
        assertThat(creada.fechaCreacion()).isNotNull();
        // TIMESTAMP guarda microsegundos: con más precisión, el POST y el GET devolverían fechas distintas
        assertThat(creada.fechaCreacion()).isEqualTo(creada.fechaCreacion().truncatedTo(ChronoUnit.MICROS));
        assertThat(creada.usuario()).isNull();
        verifyNoInteractions(usuarioRepository);
    }

    @Test
    void cambiarEstadoDeUnaCerradaLanzaExcepcionYNoLaModifica() {
        Incidencia cerrada = incidencia(Estado.CERRADA);
        when(incidenciaRepository.findById(1L)).thenReturn(Optional.of(cerrada));

        assertThatThrownBy(() -> service.cambiarEstado(1L, Estado.ABIERTA))
                .isInstanceOf(IncidenciaCerradaException.class);
        assertThat(cerrada.getEstado()).isEqualTo(Estado.CERRADA);
        verify(incidenciaRepository, never()).save(any());
    }

    @Test
    void cambiarEstadoDeUnaAbiertaLaActualiza() {
        Incidencia abierta = incidencia(Estado.ABIERTA);
        when(incidenciaRepository.findById(1L)).thenReturn(Optional.of(abierta));

        IncidenciaResponse respuesta = service.cambiarEstado(1L, Estado.EN_CURSO);

        assertThat(respuesta.estado()).isEqualTo(Estado.EN_CURSO);
        assertThat(abierta.getEstado()).isEqualTo(Estado.EN_CURSO);
    }

    @Test
    void cambiarEstadoDeUnaInexistenteLanzaNoEncontrada() {
        when(incidenciaRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.cambiarEstado(99L, Estado.CERRADA))
                .isInstanceOf(IncidenciaNoEncontradaException.class);
    }

    private static Incidencia incidencia(Estado estado) {
        Incidencia incidencia = new Incidencia("Impresora sin tóner", null, Prioridad.BAJA, null);
        incidencia.setEstado(estado);
        return incidencia;
    }
}
