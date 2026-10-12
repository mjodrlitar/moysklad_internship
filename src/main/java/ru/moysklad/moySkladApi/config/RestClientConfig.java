package ru.moysklad.moySkladApi.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class RestClientConfig {

    @Bean
    public RestClient moySkladRestClient(RestClient.Builder builder,
                                         @Value("${moysklad.apiToken}") String bearerToken,
                                         @Value("${moysklad.apiBaseUrl}") String apiBaseUrl) {

        return builder
                .baseUrl(apiBaseUrl)
                .requestInterceptor((request, body, execution) -> {
                    request.getHeaders().setBearerAuth(bearerToken);
                    return execution.execute(request, body);
                })
                .build();
    }
}
