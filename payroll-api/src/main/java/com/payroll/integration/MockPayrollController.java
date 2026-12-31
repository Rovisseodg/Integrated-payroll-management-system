package com.payroll.integration;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

// Simulateur du système de paie externe : à ne pas exposer en dehors du développement
@RestController
@RequestMapping("/paie-simulee/api/v1")
public class MockPayrollController {

    private static final Logger log = LoggerFactory.getLogger(MockPayrollController.class);

    private final AtomicInteger failuresToSimulate = new AtomicInteger(0);

    @PostMapping("/reception-dossier")
    public PayrollTransferResponse receive(@RequestBody PayrollTransferRequest request) {
        if (failuresToSimulate.getAndUpdate(n -> n > 0 ? n - 1 : 0) > 0) {
            log.warn("[PAIE SIMULEE] panne simulée pour le dossier {}", request.dossierId());
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Panne simulée");
        }
        log.info("[PAIE SIMULEE] dossier reçu : {}", request);
        return new PayrollTransferResponse("ACCEPTE",
                "PAY-" + request.periode() + "-" + request.dossierId(),
                Instant.now().toString());
    }

    // Les N prochains appels échoueront (pour tester les tentatives et l'échec)
    @PostMapping("/simulation-panne")
    public Map<String, Integer> simulateFailures(@RequestParam int count) {
        failuresToSimulate.set(count);
        return Map.of("pannesSimulees", count);
    }
}