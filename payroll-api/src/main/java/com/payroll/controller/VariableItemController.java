package com.payroll.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.payroll.dto.ItemDecisionRequest;
import com.payroll.dto.VariableItemDto;
import com.payroll.dto.VariableItemRequest;
import com.payroll.security.CurrentUser;
import com.payroll.service.VariableItemService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/elements-variables")
public class VariableItemController {

    private final VariableItemService service;

    public VariableItemController(VariableItemService service) {
        this.service = service;
    }

    @GetMapping
    public List<VariableItemDto> listByFile(@RequestParam Integer payrollFileId,
                                            @AuthenticationPrincipal Jwt jwt) {
        return service.findByFile(payrollFileId, CurrentUser.id(jwt));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public VariableItemDto create(@Valid @RequestBody VariableItemRequest request) {
        return service.create(request);
    }

    @PutMapping("/{id}")
    public VariableItemDto update(@PathVariable Integer id, @Valid @RequestBody VariableItemRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Integer id) {
        service.delete(id);
    }

    @PatchMapping("/{id}/statut")
    public VariableItemDto decide(@PathVariable Integer id,
                                  @Valid @RequestBody ItemDecisionRequest request,
                                  @AuthenticationPrincipal Jwt jwt) {
        return service.decide(id, request, CurrentUser.id(jwt));
    }
}