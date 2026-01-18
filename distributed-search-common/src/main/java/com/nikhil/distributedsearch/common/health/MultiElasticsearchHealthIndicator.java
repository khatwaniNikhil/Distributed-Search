package com.nikhil.distributedsearch.common.health;

import com.nikhil.distributedsearch.common.service.ElasticsearchClientProvider;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

@Component
public class MultiElasticsearchHealthIndicator implements HealthIndicator {

    private final ElasticsearchClientProvider clientProvider;

    public MultiElasticsearchHealthIndicator(ElasticsearchClientProvider clientProvider) {
        this.clientProvider = clientProvider;
    }

    @Override
    public Health health() {
        Health.Builder healthBuilder = Health.up();

        clientProvider.getAllClients().forEach((tenant, client) -> {
            try {
                var response = client.ping();
                if (response.value()) {
                    healthBuilder.withDetail(tenant, "UP");
                } else {
                    healthBuilder.down().withDetail(tenant, "Ping failed");
                }
            } catch (Exception ex) {
                healthBuilder.down()
                        .withDetail(tenant, "DOWN")
                        .withDetail(tenant + "_error", ex.getMessage());
            }
        });

        return healthBuilder.build();
    }
}
