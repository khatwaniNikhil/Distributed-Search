package com.nikhil.distributedsearch.common.config;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.transport.rest_client.RestClientTransport;
import co.elastic.clients.json.jackson.JacksonJsonpMapper;

import com.nikhil.distributedsearch.common.service.ElasticsearchClientProvider;
import org.apache.http.HttpHost;
import org.elasticsearch.client.RestClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.HashMap;
import java.util.Map;

@Configuration
public class MultiElasticsearchConfig {

    @Bean
    public ElasticsearchClientProvider elasticsearchClientProvider() {
        HttpHost tenant1Host = new HttpHost("localhost", 9201);
        HttpHost tenant2Host = new HttpHost("localhost", 9202);

        Map<String, ElasticsearchClient> clients = new HashMap<>();
        clients.put("tenant1", createElasticSearchClient(tenant1Host));
        clients.put("tenant2", createElasticSearchClient(tenant2Host));
        return new ElasticsearchClientProvider(clients);
    }

    private ElasticsearchClient createElasticSearchClient(HttpHost httpHost) {
        RestClient restClient = RestClient.builder(httpHost).build();
        return new ElasticsearchClient(
                new RestClientTransport(restClient, new JacksonJsonpMapper())
        );
    }
}
