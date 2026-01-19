package com.nikhil.distributedsearch.common.config;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.transport.rest_client.RestClientTransport;
import co.elastic.clients.json.jackson.JacksonJsonpMapper;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.nikhil.distributedsearch.common.service.ElasticsearchClientProvider;
import org.apache.http.HttpHost;
import org.elasticsearch.client.RestClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.net.URI;
import java.util.HashMap;
import java.util.Map;

@Configuration
public class MultiElasticsearchConfig {

    @Autowired
    private EsClusterTenantOneProperties tenantOneProperties;

    @Autowired
    private EsClusterTenantTwoProperties tenantTwoProperties;

    @Bean(destroyMethod = "")
    public ElasticsearchClientProvider elasticsearchClientProvider() {
        HttpHost tenant1Host = parseHttpHost(tenantOneProperties.getUris());
        HttpHost tenant2Host = parseHttpHost(tenantTwoProperties.getUris());

        Map<String, ElasticsearchClient> clients = new HashMap<>();
        clients.put("tenant1", createElasticSearchClient(tenant1Host));
        clients.put("tenant2", createElasticSearchClient(tenant2Host));
        return new ElasticsearchClientProvider(clients);
    }

    private HttpHost parseHttpHost(String uriString) {
        URI uri = URI.create(uriString);
        return new HttpHost(uri.getHost(), uri.getPort(), uri.getScheme());
    }

    private ElasticsearchClient createElasticSearchClient(HttpHost httpHost) {
        RestClient restClient = RestClient.builder(httpHost).build();
        
        // Configure ObjectMapper to handle enum deserialization properly
        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.configure(DeserializationFeature.READ_ENUMS_USING_TO_STRING, false);
        objectMapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        
        return new ElasticsearchClient(
                new RestClientTransport(restClient, new JacksonJsonpMapper(objectMapper))
        );
    }
}
