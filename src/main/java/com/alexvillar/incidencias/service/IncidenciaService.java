package com.alexvillar.incidencias.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alexvillar.incidencias.dto.IncidenciaRequest;
import com.alexvillar.incidencias.dto.IncidenciaResponse;
import com.alexvillar.incidencias.exception.IncidenciaCerradaException;
import com.alexvillar.incidencias.exception.IncidenciaNoEncontradaException;
import com.alexvillar.incidencias.exception.UsuarioNoEncontradoException;
import com.alexvillar.incidencias.model.Estado;
import com.alexvillar.incidencias.model.Incidencia;
import com.alexvillar.incidencias.model.Usuario;
import com.alexvillar.incidencias.repository.IncidenciaRepository;
import com.alexvillar.incidencias.repository.UsuarioRepository;

@Service
@Transactional(readOnly = true)
public class IncidenciaService {

    private final IncidenciaRepository incidenciaRepository;
    private final UsuarioRepository usuarioRepository;

    public IncidenciaService(IncidenciaRepository incidenciaRepository, UsuarioRepository usuarioRepository) {
        this.incidenciaRepository = incidenciaRepository;
        this.usuarioRepository = usuarioRepository;
    }

    /** Lista las incidencias, más recientes primero. Con estado nulo devuelve todas. */
    public List<IncidenciaResponse> listar(Estado estado) {
        return incidenciaRepository.buscar(estado).stream()
                .map(IncidenciaResponse::from)
                .toList();
    }

    public IncidenciaResponse obtener(Long id) {
        return incidenciaRepository.findById(id)
                .map(IncidenciaResponse::from)
                .orElseThrow(() -> new IncidenciaNoEncontradaException(id));
    }

    @Transactional
    public IncidenciaResponse crear(IncidenciaRequest request) {
        Usuario usuario = request.usuarioId() == null ? null
                : usuarioRepository.findById(request.usuarioId())
                        .orElseThrow(() -> new UsuarioNoEncontradoException(request.usuarioId()));

        Incidencia incidencia = new Incidencia(request.titulo(), request.descripcion(), request.prioridad(), usuario);
        return IncidenciaResponse.from(incidenciaRepository.save(incidencia));
    }

    /** Una incidencia CERRADA es final: no admite ningún cambio de estado. */
    @Transactional
    public IncidenciaResponse cambiarEstado(Long id, Estado nuevoEstado) {
        Incidencia incidencia = incidenciaRepository.findById(id)
                .orElseThrow(() -> new IncidenciaNoEncontradaException(id));

        if (incidencia.getEstado() == Estado.CERRADA) {
            throw new IncidenciaCerradaException(id);
        }

        // Entidad gestionada: el UPDATE se hace al confirmar la transacción, sin save()
        incidencia.setEstado(nuevoEstado);
        return IncidenciaResponse.from(incidencia);
    }
}
