package com.task4;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;

import com.task4.config.AppConstants;
import com.task4.indexing.DocumentProcessor;
import com.task4.indexing.FileHasher;
import com.task4.indexing.IndexReport;
import com.task4.indexing.Indexer;
import com.task4.indexing.InvertedIndex;
import com.task4.search.SearchService;
import com.task4.search.SearchServiceV2;
import com.task4.search.Searcher;
import com.task4.storage.IndexStore;
import com.task4.storage.ManifestStore;
import com.task4.storage.TokenStore;
import com.task4.text.Tokenizer;

public class Benchmark {

    private interface Task {
        void run() throws Exception;
    }

    private static Runnable wrap(Task task) {
        return () -> {
            try {
                task.run();
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        };
    }

    public static void main(String[] args) throws Exception {
        Tokenizer tokenizer = new Tokenizer();
        TokenStore tokenStore = new TokenStore();
        IndexStore indexStore = new IndexStore(tokenStore);

        long t = System.nanoTime();
        InvertedIndex index = indexStore.loadOrRebuild();
        line("Startup (load saved index)", millis(t) + " ms");

        Indexer indexer = new Indexer(new DocumentProcessor(tokenizer), tokenStore,
                new ManifestStore(), new FileHasher(), index, indexStore);
        t = System.nanoTime();
        IndexReport report = indexer.index();
        line("index run", millis(t) + " ms  (" + report.added() + " new, "
                + report.updated() + " updated, " + report.unchanged() + " unchanged)");

        line("Documents / unique words", index.documentLengths().size()
                + " / " + index.allPostings().size());

        Searcher v1 = new SearchService(tokenizer, tokenStore); // opens token files
        Searcher v2 = new SearchServiceV2(tokenizer, index); // uses the index

        String rare = "zebrafish";
        String common = "word0";
        String multi = "word0 word5 word50";
        String phrase = "quantum computing";

        System.out.println();
        System.out.println("V2 (index), median of 200 runs, microseconds:");
        micros("  rare word", median(50, 200, wrap(() -> v2.search(rare))));
        micros("  common word", median(50, 200, wrap(() -> v2.search(common))));
        micros("  multiple words", median(50, 200, wrap(() -> v2.search(multi))));
        micros("  phrase", median(50, 200, wrap(() -> v2.searchPhrase(phrase))));

        System.out.println();
        System.out.println("V1 (open every token file), median of 5 runs, microseconds:");
        micros("  rare word", median(1, 5, wrap(() -> v1.search(rare))));
        micros("  common word", median(1, 5, wrap(() -> v1.search(common))));
        micros("  multiple words", median(1, 5, wrap(() -> v1.search(multi))));
        micros("  phrase", median(1, 5, wrap(() -> v1.searchPhrase(phrase))));

        System.gc();
        Runtime rt = Runtime.getRuntime();
        System.out.println();
        line("Heap in use after GC", (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024) + " MB");
        line("Size of data folder", dirSize(Path.of(AppConstants.DATA_DIR)) / 1024 + " KB");
        line("Size of documents folder", dirSize(Path.of(AppConstants.DOCUMENTS_DIR)) / 1024 + " KB");
    }

    private static long median(int warmUp, int runs, Runnable task) {
        for (int i = 0; i < warmUp; i++) {
            task.run();
        }
        long[] times = new long[runs];
        for (int i = 0; i < runs; i++) {
            long start = System.nanoTime();
            task.run();
            times[i] = System.nanoTime() - start;
        }
        Arrays.sort(times);
        return times[runs / 2] / 1000;
    }

    private static long dirSize(Path dir) throws IOException {
        try (var files = Files.walk(dir)) {
            return files.filter(Files::isRegularFile).mapToLong(p -> {
                try {
                    return Files.size(p);
                } catch (IOException e) {
                    return 0;
                }
            }).sum();
        }
    }

    private static long millis(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000;
    }

    private static void line(String label, Object value) {
        System.out.println(String.format(Locale.ROOT, "%-32s %s", label, value));
    }

    private static void micros(String label, long value) {
        line(label, value + " us");
    }
}