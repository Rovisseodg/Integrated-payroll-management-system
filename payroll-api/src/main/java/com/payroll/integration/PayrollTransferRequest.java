package com.payroll.integration;

import java.math.BigDecimal;
import java.util.List;

public record PayrollTransferRequest(
        Integer dossierId,
        Employe employe,
        String periode,
        List<Element> elements,
        BigDecimal salaireBase) {

    public record Employe(String matricule, String nom, String prenom) {
    }

    // montant pour une prime ou une retenue ; duree (et tauxHoraire) pour des heures ou des jours
    public record Element(String type, BigDecimal montant, BigDecimal duree, BigDecimal tauxHoraire) {
    }
}