package com.nikhil.distributedsearch.common.dto;

import co.elastic.clients.elasticsearch._types.FieldValue;
import lombok.*;
import org.springframework.util.CollectionUtils;

import java.util.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SearchDTO {

    private String text;

    private int size = 15;

    //Represents the relevance score of the last document in the current result set.
    private Object searchAfterScore;

    // Represents a unique identifier (often _id) of the last document in the current result set.
    private Long searchAfterCode;

    @Singular
    private List<String> ratings;

    @Singular
    private List<String> genres;


    public List<FieldValue> getSearchAfter() {
        return Objects.nonNull(searchAfterCode) && Objects.nonNull(searchAfterScore) ? List.of(FieldValue.of(searchAfterScore.toString()), FieldValue.of(searchAfterCode.toString())) :
                Collections.emptyList();
    }

    public Map<String, List<String>> getMapFilters() {
        return new HashMap<>() {{
            put("genres", CollectionUtils.isEmpty(genres) ? Collections.emptyList() : genres);
            put("certificates", CollectionUtils.isEmpty(ratings) ? Collections.emptyList() : ratings);
        }};
    }
}
