package com.technovald.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Ejecuta el envío de un correo después del commit de la transacción.
 */
@Component
@Slf4j
public class EmailNotifier {

    /**
     * Programa el envío para después del commit; si no hay transacción, lo ejecuta ya.
     *
     * @param envio tarea que envía el correo.
     */
    public void trasCommit(Runnable envio) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    ejecutar(envio);
                }
            });
            return;
        }
        ejecutar(envio);
    }

    /** Ejecuta el envío sin propagar el fallo: la transacción ya está confirmada. */
    private void ejecutar(Runnable envio) {
        try {
            envio.run();
        } catch (Exception ex) {
            log.warn("No se pudo enviar el correo: {}", ex.getMessage());
        }
    }
}
