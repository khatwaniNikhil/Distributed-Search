package com.nikhil.distributedsearch.common.dto;

public final class FieldAttr {

    private FieldAttr() {
    }

    public static class Book {

        private Book() {
        }

        public static final String TITLE_FIELD = "title";
        public static final String TITLE_SUGGEST = "title.suggest";
        public static final String AUTHOR_FIELD = "authorName";
        public static final String GENRE_FIELD = "genre.keyword";
        public static final String RATINGS_FIELD = "ratings.keyword";
    }

    public static class Suggest {

        private Suggest() {
        }

        public static final String TITLE_SUGGEST = "title_suggest";
        public static final String TITLE_SUGGEST_NAME = "title-suggest";
        public static final String DID_YOU_MEAN = "did_you_mean";
    }

    public static class Aggregations {

        private Aggregations() {
        }

        public static final String FACET_GENRE_NAME = "agg_genre";
        public static final String FACET_RATINGS_NAME = "agg_ratings";
        public static final String FACET_GENRE = "genre";
        public static final String FACET_RATINGS = "ratings";
    }
}
