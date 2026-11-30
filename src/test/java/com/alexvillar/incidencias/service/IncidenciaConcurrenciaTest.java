package com.alexvillar.incidencias.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import com.alexvillar.incidencias.model.Estado;
import com.alexvillar.incidencias.repository.IncidenciaRepository;

@SpringBootTest
class IncidenciaConcurrenciaTest {

    @Autowired
    private IncidenciaService service;

    @Autowired
    private IncidenciaRepository repository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void siOtraPeticionLaCierraMientrasTantoNoSeReabre() {
        TransactionTemplate primera = new TransactionTemplate(transactionManager);
        TransactionTemplate segunda = new TransactionTemplate(transactionManager);
        segunda.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        assertThatThrownBy(() -> primera.executeWithoutResult(tx -> {
            repository.findById(3L).orElseThrow(); // la primera ya la ha leído EN_CURSO
            segunda.executeWithoutResult(tx2 -> service.cambiarEstado(3L, Estado.CERRADA));
            service.cambiarEstado(3L, Estado.ABIERTA);
        })).isInstanceOf(OptimisticLockingFailureException.class);

        assertThat(service.obtener(3L).estado()).isEqualTo(Estado.CERRADA);
    }
}
