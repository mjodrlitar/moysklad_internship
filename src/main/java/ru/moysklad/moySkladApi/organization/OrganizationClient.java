package ru.moysklad.moySkladApi.organization;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.UUID;

@Component
public class OrganizationClient {
    private final RestClient restClient;

    public OrganizationClient(RestClient.Builder builder,
                              @Value("${moysklad.token}") String bearerToken) {
        String moySkladApiBaseUrl = "https://api.moysklad.ru/api/remap/1.2";
        this.restClient = builder
                .baseUrl(moySkladApiBaseUrl)
                .requestInterceptor((request, body, execution) -> {
                    request.getHeaders().setBearerAuth(bearerToken);
                    return execution.execute(request, body);
                })
                .build();

    }

    public List<MoySkladApiOrganizationDto>  getAllOrganizations() {
        MoySkladListResponse<MoySkladApiOrganizationDto> response = restClient.get()
                .uri("/entity/organization")
                .retrieve()
                .body(new ParameterizedTypeReference<MoySkladListResponse<MoySkladApiOrganizationDto>>() {});
        return response != null && response.rows() != null ? response.rows() : List.of();
    }

    public MoySkladApiOrganizationDto getOrganizationById(UUID id) {
        return restClient.get()
                .uri("/entity/organization/{id}", id)
                .retrieve()
                .body(MoySkladApiOrganizationDto.class);
    }
}
