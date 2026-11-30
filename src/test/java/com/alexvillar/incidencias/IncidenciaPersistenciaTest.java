package com.alexvillar.incidencias;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.alexvillar.incidencias.model.Incidencia;
import com.alexvillar.incidencias.model.Prioridad;
import com.alexvillar.incidencias.repository.IncidenciaRepository;

/**
 * Sin @Transactional a propósito: el servicio se uniría a la transacción del test y el GET leería
 * de la caché de primer nivel, así que pasaría aunque el cambio no se guardara. Por eso limpia a mano.
 */
@SpringBootTest
@AutoConfigureMockMvc
class IncidenciaPersistenciaTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private IncidenciaRepository repository;

    private Long id;

    @BeforeEach
    void crearIncidencia() {
        id = repository.save(new Incidencia("Persistencia", null, Prioridad.BAJA, null)).getId();
    }

    @AfterEach
    void limpiar() {
        repository.deleteById(id);
    }

    @Test
    void elCambioDeEstadoSeGuardaEnLaBaseDeDatos() throws Exception {
        mvc.perform(patch("/api/incidencias/{id}/estado", id).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"estado": "EN_CURSO"}
                                """))
                .andExpect(status().isOk());

        // La respuesta del PATCH no demuestra que se haya guardado
        mvc.perform(get("/api/incidencias/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("EN_CURSO"));
    }
}
