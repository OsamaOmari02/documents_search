package com.task4.indexing;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public class InvertedIndex {

    // word -> (document -> sorted positions)
    private final Map<String, Map<String, int[]>> postings = new HashMap<>();
    // document -> token count (also tells us which documents are indexed)
    private final Map<String, Integer> documentLengths = new TreeMap<>();

    public void addDocument(String document, List<String> tokens) {
        Map<String, List<Integer>> positions = new HashMap<>();
        for (int i = 0; i < tokens.size(); i++) {
            positions.computeIfAbsent(tokens.get(i), k -> new ArrayList<>()).add(i);
        }
        for (Map.Entry<String, List<Integer>> e : positions.entrySet()) {
            int[] array = e.getValue().stream().mapToInt(Integer::intValue).toArray();
            putPosting(e.getKey(), document, array);
        }
        documentLengths.put(document, tokens.size());
    }

    public void removeDocument(String document) {
        postings.values().removeIf(docs -> {
            docs.remove(document);
            return docs.isEmpty();
        });
        documentLengths.remove(document);
    }

    // used when loading from disk
    public void registerDocument(String document, int length) {
        documentLengths.put(document, length);
    }

    public void putPosting(String word, String document, int[] positions) {
        postings.computeIfAbsent(word, k -> new HashMap<>()).put(document, positions);
    }

    public Map<String, int[]> postingsFor(String word) {
        return postings.getOrDefault(word, Map.of());
    }

    public boolean contains(String document) {
        return documentLengths.containsKey(document);
    }

    public Map<String, Integer> documentLengths() {
        return Collections.unmodifiableMap(documentLengths);
    }

    public Map<String, Map<String, int[]>> allPostings() {
        return Collections.unmodifiableMap(postings);
    }
}