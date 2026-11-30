package com.alexvillar.incidencias.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.alexvillar.incidencias.dto.IncidenciaRequest;
import com.alexvillar.incidencias.dto.IncidenciaResponse;
import com.alexvillar.incidencias.exception.IncidenciaCerradaException;
import com.alexvillar.incidencias.exception.IncidenciaNoEncontradaException;
import com.alexvillar.incidencias.exception.UsuarioNoEncontradoException;
import com.alexvillar.incidencias.model.Estado;
import com.alexvillar.incidencias.model.Prioridad;
import com.alexvillar.incidencias.service.IncidenciaService;

@WebMvcTest(IncidenciaController.class)
class IncidenciaControllerTest {

    private static final String PROBLEM_JSON = "application/problem+json";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private IncidenciaService service;

    @Test
    void crearDevuelve201ConLocation() throws Exception {
        when(service.crear(any(IncidenciaRequest.class))).thenReturn(new IncidenciaResponse(
                7L, "VPN caída", null, Prioridad.ALTA, Estado.ABIERTA, LocalDateTime.now(), null));

        mvc.perform(post("/api/incidencias").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"titulo": "VPN caída", "prioridad": "ALTA"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/incidencias/7"))
                .andExpect(jsonPath("$.estado").value("ABIERTA"));
    }

    @Test
    void crearSinTituloYConTituloLargoDevuelve400ConErroresPorCampo() throws Exception {
        mvc.perform(post("/api/incidencias").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"titulo": "  ", "prioridad": null}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(header().string("Content-Type", PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errores.titulo").exists())
                .andExpect(jsonPath("$.errores.prioridad").exists());

        mvc.perform(post("/api/incidencias").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"titulo\": \"" + "x".repeat(101) + "\", \"prioridad\": \"BAJA\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.titulo").exists());

        verifyNoInteractions(service);
    }

    @Test
    void listarConEstadoDesconocidoDevuelve400() throws Exception {
        mvc.perform(get("/api/incidencias").param("estado", "FOO"))
                .andExpect(status().isBadRequest())
                .andExpect(header().string("Content-Type", PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Valor no válido para 'estado'. Valores permitidos: [ABIERTA, EN_CURSO, CERRADA]"));
    }

    @Test
    void cambiarEstadoDeUnaCerradaDevuelve409() throws Exception {
        when(service.cambiarEstado(eq(1L), any())).thenThrow(new IncidenciaCerradaException(1L));

        mvc.perform(patch("/api/incidencias/1/estado").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"estado": "ABIERTA"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(header().string("Content-Type", PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Incidencia cerrada"));
    }

    @Test
    void cambiarEstadoDeUnaInexistenteDevuelve404() throws Exception {
        when(service.cambiarEstado(eq(99L), any())).thenThrow(new IncidenciaNoEncontradaException(99L));

        mvc.perform(patch("/api/incidencias/99/estado").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"estado": "CERRADA"}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void cambiarEstadoConValorDesconocidoDevuelve400() throws Exception {
        mvc.perform(patch("/api/incidencias/1/estado").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"estado": "REABIERTA"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Cuerpo no válido"));
    }

    @Test
    void losEnumsNoAdmitenSuPosicionNumerica() throws Exception {
        for (String valor : new String[] {"0", "\"0\""}) {
            mvc.perform(patch("/api/incidencias/1/estado").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"estado\": " + valor + "}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.title").value("Cuerpo no válido"));
        }
        verifyNoInteractions(service);
    }

    @Test
    void unCambioConcurrenteDevuelve409() throws Exception {
        when(service.cambiarEstado(eq(1L), any())).thenThrow(new OptimisticLockingFailureException("versión"));

        mvc.perform(patch("/api/incidencias/1/estado").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"estado": "EN_CURSO"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(header().string("Content-Type", PROBLEM_JSON));
    }

    @Test
    void crearConUsuarioInexistenteDevuelve400() throws Exception {
        when(service.crear(any())).thenThrow(new UsuarioNoEncontradoException(999L));

        mvc.perform(post("/api/incidencias").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"titulo": "VPN caída", "prioridad": "ALTA", "usuarioId": 999}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("No existe el usuario 999"));
    }
}
