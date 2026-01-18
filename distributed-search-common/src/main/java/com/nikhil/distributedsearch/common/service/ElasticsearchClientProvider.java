package com.nikhil.distributedsearch.common.service;

import co.elastic.clients.elasticsearch.ElasticsearchClient;

import java.util.Collections;
import java.util.Map;

public class ElasticsearchClientProvider {

    private final Map<String, ElasticsearchClient> clientMap;

    public ElasticsearchClientProvider(Map<String, ElasticsearchClient> clients) {
        this.clientMap = Collections.unmodifiableMap(clients);
    }

    public ElasticsearchClient getClient(String key) {
        ElasticsearchClient client = clientMap.get(key);
        if (client == null) {
            throw new IllegalArgumentException("No ElasticsearchClient found for key: " + key);
        }
        return client;
    }

    public Map<String, ElasticsearchClient> getAllClients() {
        return clientMap;
    }
}
