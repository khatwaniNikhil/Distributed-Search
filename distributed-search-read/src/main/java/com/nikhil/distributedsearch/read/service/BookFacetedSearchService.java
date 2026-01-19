package com.nikhil.distributedsearch.read.service;

import com.nikhil.distributedsearch.common.dto.FacetsDTO;
import com.nikhil.distributedsearch.common.dto.SearchDTO;

import java.io.IOException;
import java.util.List;
import java.util.Map;

public interface BookFacetedSearchService {
    Map<String, List<FacetsDTO>> getFacets(SearchDTO searchDTO) throws IOException;
}
