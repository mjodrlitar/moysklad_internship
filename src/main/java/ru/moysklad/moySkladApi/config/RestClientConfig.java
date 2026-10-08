package ru.moysklad.moySkladApi.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class RestClientConfig {

    @Bean
    public RestClient moySkladRestClient(RestClient.Builder builder,
                                         @Value("${moysklad.token") String bearerToken) {

        final String moySkladApiBaseUrl = "https://api.moysklad.ru/api/remap/1.2";
        return builder
                .baseUrl(moySkladApiBaseUrl)
                .defaultHeaders(h ->h.setBearerAuth(bearerToken))
                .build();
    }
}
