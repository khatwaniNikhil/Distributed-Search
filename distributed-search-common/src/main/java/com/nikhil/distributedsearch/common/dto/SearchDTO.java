package com.nikhil.distributedsearch.common.dto;

import lombok.*;
import org.springframework.util.CollectionUtils;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SearchDTO {

    private String text;

    private int size = 15;
    
    private boolean useFuzzy = false;

    @Singular
    private List<String> ratings;

    @Singular
    private List<String> genres;

    public Map<String, List<String>> getMapFilters() {
        return new HashMap<>() {{
            put("genres", CollectionUtils.isEmpty(genres) ? Collections.emptyList() : genres);
            put("ratings", CollectionUtils.isEmpty(ratings) ? Collections.emptyList() : ratings);
        }};
    }
}
