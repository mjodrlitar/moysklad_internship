package ru.moysklad.moyskladapi.organization.application;

import org.springframework.stereotype.Service;
import ru.moysklad.moyskladapi.organization.api.dto.OrganizationResponse;
import ru.moysklad.moyskladapi.organization.integration.moysklad.OrganizationClient;
import ru.moysklad.moyskladapi.organization.integration.moysklad.dto.MoySkladApiOrganizationRequest;

import java.util.List;
import java.util.UUID;

@Service
public class OrganizationService {
    private final OrganizationClient organizationClient;

    public OrganizationService(OrganizationClient c) {
        this.organizationClient = c;
    }

    public List<OrganizationResponse> getAll() {
        return organizationClient.getAllOrganizations().stream()
                .map(this::toResponse)
                .toList();
    }

    public OrganizationResponse getById(UUID id) {
        return toResponse(organizationClient.getOrganizationById(id));
    }

    public OrganizationResponse toResponse(MoySkladApiOrganizationRequest dto) {
        return new OrganizationResponse(
                dto.id(),
                dto.shared(),
                dto.name(),
                dto.legalTitle(),
                dto.archived(),
                dto.email()
        );
    }
}
