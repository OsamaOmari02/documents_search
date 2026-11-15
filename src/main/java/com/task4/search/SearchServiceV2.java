package com.task4.search;

import java.nio.file.NoSuchFileException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import com.task4.indexing.InvertedIndex;
import com.task4.text.Tokenizer;

public class SearchServiceV2 implements Searcher {

    private final Tokenizer tokenizer;
    private final InvertedIndex index;

    public SearchServiceV2(Tokenizer tokenizer, InvertedIndex index) {
        this.tokenizer = tokenizer;
        this.index = index;
    }

    @Override
    public List<SearchResult> search(String query) {
        Set<String> words = new LinkedHashSet<>(tokenizer.tokenize(query));
        if (words.isEmpty()) {
            return List.of();
        }

        Map<String, int[]> totals = new HashMap<>(); // document -> {matchedWords, occurrences}
        for (String word : words) {
            for (Map.Entry<String, int[]> e : index.postingsFor(word).entrySet()) {
                int[] t = totals.computeIfAbsent(e.getKey(), k -> new int[2]);
                t[0]++;
                t[1] += e.getValue().length;
            }
        }

        List<SearchResult> results = new ArrayList<>();
        for (Map.Entry<String, int[]> e : totals.entrySet()) {
            int matched = e.getValue()[0];
            int occurrences = e.getValue()[1];
            results.add(new SearchResult(e.getKey(), matched, occurrences, score(matched, occurrences)));
        }
        results.sort(BY_RELEVANCE);
        return results;
    }

    @Override
    public Optional<SearchResult> searchInDocument(String document, String query)
            throws NoSuchFileException {
        if (!index.contains(document)) {
            throw new NoSuchFileException(document);
        }
        Set<String> words = new LinkedHashSet<>(tokenizer.tokenize(query));
        int matched = 0;
        int occurrences = 0;
        for (String word : words) {
            int[] positions = index.postingsFor(word).get(document);
            if (positions != null) {
                matched++;
                occurrences += positions.length;
            }
        }
        if (matched == 0) {
            return Optional.empty();
        }
        return Optional.of(new SearchResult(document, matched, occurrences, score(matched, occurrences)));
    }

    @Override
    public List<SearchResult> searchPhrase(String phrase) {
        List<String> words = tokenizer.tokenize(phrase); // a List: order and repeats matter
        if (words.isEmpty()) {
            return List.of();
        }
        List<SearchResult> results = new ArrayList<>();
        for (String document : index.postingsFor(words.get(0)).keySet()) {
            evaluatePhrase(document, words).ifPresent(results::add);
        }
        results.sort(BY_RELEVANCE);
        return results;
    }

    @Override
    public Optional<SearchResult> searchPhraseInDocument(String document, String phrase)
            throws NoSuchFileException {
        if (!index.contains(document)) {
            throw new NoSuchFileException(document);
        }
        List<String> words = tokenizer.tokenize(phrase);
        if (words.isEmpty()) {
            return Optional.empty();
        }
        return evaluatePhrase(document, words);
    }

    private Optional<SearchResult> evaluatePhrase(String document, List<String> words) {
        int n = words.size();
        List<int[]> lists = new ArrayList<>();
        for (String word : words) {
            int[] positions = index.postingsFor(word).get(document);
            if (positions == null) {
                return Optional.empty(); // one word is missing: no phrase possible
            }
            lists.add(positions);
        }

        int occurrences = 0;
        for (int start : lists.get(0)) {
            boolean all = true;
            for (int k = 1; k < n && all; k++) {
                all = Arrays.binarySearch(lists.get(k), start + k) >= 0;
            }
            if (all) {
                occurrences++;
            }
        }
        if (occurrences == 0) {
            return Optional.empty();
        }
        return Optional.of(new SearchResult(document, n, occurrences, score(n, occurrences)));
    }

    private static final Comparator<SearchResult> BY_RELEVANCE = Comparator.comparingDouble(SearchResult::score)
            .reversed()
            .thenComparing(Comparator.comparingInt(SearchResult::matchedWords).reversed())
            .thenComparing(SearchResult::document);

    private double score(int matchedWords, int occurrences) {
        return matchedWords * 100.0 + 50.0 * occurrences / (occurrences + 5.0);
    }
}