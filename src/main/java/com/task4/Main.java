package com.task4;

import java.io.IOException;

import com.task4.cli.Cli;
import com.task4.cli.CommandParser;
import com.task4.indexing.DocumentProcessor;
import com.task4.indexing.FileHasher;
import com.task4.indexing.Indexer;
import com.task4.indexing.InvertedIndex;
import com.task4.search.SearchService;
import com.task4.search.SearchServiceV2;
import com.task4.search.Searcher;
import com.task4.search.StatsService;
import com.task4.storage.IndexStore;
import com.task4.storage.ManifestStore;
import com.task4.storage.TokenStore;
import com.task4.text.Tokenizer;

public class Main {

    public static void main(String[] args) throws IOException {

        Tokenizer tokenizer = new Tokenizer();
        TokenStore tokenStore = new TokenStore();
        IndexStore indexStore = new IndexStore(tokenStore); // V2

        // V2
        InvertedIndex index;
        try {
            index = indexStore.loadOrRebuild();
        } catch (IOException e) {
            System.err.println("Could not load the index: " + e.getMessage());
            return;
        }

        Searcher searcher = "v1".equals(System.getProperty("engine"))
                ? new SearchService(tokenizer, tokenStore)
                : new SearchServiceV2(tokenizer, index);

        DocumentProcessor processor = new DocumentProcessor(tokenizer);
        Indexer indexer = new Indexer(processor, tokenStore, new ManifestStore(),
                new FileHasher(), index, indexStore); // V2

        // Indexer indexer = new Indexer(processor, tokenStore, new ManifestStore(), new
        // FileHasher()); V1

        StatsService statsService = new StatsService(tokenStore);

        new Cli(indexer, new CommandParser(), searcher, statsService, tokenStore).run();

    }
}
