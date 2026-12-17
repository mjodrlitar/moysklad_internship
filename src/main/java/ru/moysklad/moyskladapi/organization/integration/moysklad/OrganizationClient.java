package ru.moysklad.moyskladapi.organization.integration.moysklad;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import ru.moysklad.moyskladapi.integration.moysklad.dto.MoySkladListResponse;
import ru.moysklad.moyskladapi.organization.integration.moysklad.dto.MoySkladApiOrganizationRequest;

import java.util.List;
import java.util.UUID;

@Component
public class OrganizationClient {
    private final RestClient moySkladClient;
    String entityPath = "/entity/organization";

    public OrganizationClient(RestClient r) { this.moySkladClient = r; }

    public List<MoySkladApiOrganizationRequest>  getAllOrganizations() {

        MoySkladListResponse<MoySkladApiOrganizationRequest> response = moySkladClient.get()
                .uri(entityPath)
                .retrieve()
                .body(new ParameterizedTypeReference<MoySkladListResponse<MoySkladApiOrganizationRequest>>() {});
        return response != null && response.rows() != null ? response.rows() : List.of();
    }

    public MoySkladApiOrganizationRequest getOrganizationById(UUID id) {
        return moySkladClient.get()
                .uri(entityPath +"/{id}", id)
                .retrieve()
                .body(MoySkladApiOrganizationRequest.class);
    }
}
