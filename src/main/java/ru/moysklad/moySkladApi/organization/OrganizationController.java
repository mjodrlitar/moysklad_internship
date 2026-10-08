package ru.moysklad.moySkladApi.organization;


import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;

@RestController
public class OrganizationController {

    private final OrganizationService organizationService;

    public OrganizationController(OrganizationService srv) {
        this.organizationService = srv;
    }

    @GetMapping("/api/organizations")
    public List<OrganizationResponse> getAll() {
        return organizationService.getAll();
    }
}