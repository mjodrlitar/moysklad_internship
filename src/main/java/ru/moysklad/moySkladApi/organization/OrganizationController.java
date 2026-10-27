package ru.moysklad.moySkladApi.organization;


import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.moysklad.moySkladApi.organization.dto.OrganizationResponse;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/organizations")
public class OrganizationController {

    private final OrganizationService organizationService;

    public OrganizationController(OrganizationService srv) {
        this.organizationService = srv;
    }

    @GetMapping()
    public List<OrganizationResponse> getAll() {
        return organizationService.getAll();
    }

    @GetMapping("/{id}")
    public OrganizationResponse getById(@PathVariable UUID id) {
        return organizationService.getById(id);
    }
}