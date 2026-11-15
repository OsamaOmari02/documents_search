package com.task4.search;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

public interface Searcher {
    List<SearchResult> search(String query) throws IOException;

    Optional<SearchResult> searchInDocument(String document, String query) throws IOException;

    List<SearchResult> searchPhrase(String phrase) throws IOException;

    Optional<SearchResult> searchPhraseInDocument(String document, String phrase) throws IOException;
}