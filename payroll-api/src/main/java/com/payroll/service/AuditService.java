package com.payroll.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.payroll.dto.AuditLogDto;
import com.payroll.repository.AuditLogRepository;

@Service
public class AuditService {

    private final AuditLogRepository audit;

    public AuditService(AuditLogRepository audit) {
        this.audit = audit;
    }

    // Le journal d'un dossier (changements de statut, soumission, consolidation, transfert...)
    @Transactional(readOnly = true)
    public List<AuditLogDto> forFile(Integer fileId) {
        return audit.findByTargetOrderByIdAsc("payroll_file:" + fileId).stream()
                .map(AuditLogDto::from).toList();
    }

    // Les 500 dernières entrées, de la plus récente à la plus ancienne
    @Transactional(readOnly = true)
    public List<AuditLogDto> latest() {
        return audit.findTop500ByOrderByIdDesc().stream().map(AuditLogDto::from).toList();
    }
}