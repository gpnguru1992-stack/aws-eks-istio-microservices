package com.platform.order.config;

import com.platform.common.security.JwtTokenProvider;
import com.platform.common.web.MeshTracingFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;

@Configuration
public class OrderConfig {

    @Bean
    public JwtTokenProvider jwtTokenProvider(
            @Value("${app.jwt.secret}") String secret,
            @Value("${app.jwt.issuer}") String issuer,
            @Value("${app.jwt.access-token-ttl-seconds:3600}") long ttlSeconds
    ) {
        return new JwtTokenProvider(secret, issuer, ttlSeconds);
    }

    @Bean
    public RestClient productRestClient(@Value("${app.clients.product-service-url}") String baseUrl) {
        return buildMeshRestClient(baseUrl);
    }

    @Bean
    public RestClient inventoryRestClient(@Value("${app.clients.inventory-service-url}") String baseUrl) {
        return buildMeshRestClient(baseUrl);
    }

    private RestClient buildMeshRestClient(String baseUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(2));
        factory.setReadTimeout(Duration.ofSeconds(5));

        ClientHttpRequestInterceptor meshHeaderInterceptor = (request, body, execution) -> {
            MeshTracingFilter.currentPropagationHeaders()
                    .forEach((k, v) -> request.getHeaders().set(k, v));
            return execution.execute(request, body);
        };

        return RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .requestInterceptor(meshHeaderInterceptor)
                .build();
    }
}
