package com.nikhil.distributedsearch.write.service.impl;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.json.jackson.JacksonJsonpMapper;
import co.elastic.clients.transport.rest_client.RestClientTransport;
import com.nikhil.distributedsearch.common.service.ElasticsearchClientProvider;
import org.apache.http.HttpHost;
import org.elasticsearch.client.RestClient;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.DynamicPropertyRegistry;

import java.util.HashMap;
import java.util.Map;

@TestConfiguration
public class TestElasticsearchConfig {

    @Bean
    @Primary
    public ElasticsearchClientProvider testElasticsearchClientProvider() {
        // This will be called after @DynamicPropertySource sets the properties
        // Get the URLs from system properties which are set by @DynamicPropertySource
        String esUrl = System.getProperty("test.es.url", "http://localhost:9200");
        
        HttpHost httpHost = HttpHost.create(esUrl);
        
        Map<String, ElasticsearchClient> clients = new HashMap<>();
        clients.put("tenant1", createElasticSearchClient(httpHost));
        clients.put("tenant2", createElasticSearchClient(httpHost));
        
        return new ElasticsearchClientProvider(clients);
    }

    private ElasticsearchClient createElasticSearchClient(HttpHost httpHost) {
        RestClient restClient = RestClient.builder(httpHost).build();
        return new ElasticsearchClient(
                new RestClientTransport(restClient, new JacksonJsonpMapper())
        );
    }
}
