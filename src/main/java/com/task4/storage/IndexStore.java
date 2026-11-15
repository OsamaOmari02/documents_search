package com.task4.storage;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.task4.config.AppConstants;
import com.task4.indexing.InvertedIndex;

public class IndexStore {

    private static final String HEADER = "INDEX-V1";
    private static final String END = "END";

    private final Path file = Path.of(AppConstants.DATA_DIR, "index");
    private final TokenStore tokenStore;

    public IndexStore(TokenStore tokenStore) {
        this.tokenStore = tokenStore;
    }

    /**
     * Loads the saved index; if it is missing or corrupt, rebuilds it from the
     * token files.
     */
    public InvertedIndex loadOrRebuild() throws IOException {
        try {
            return load();
        } catch (NoSuchFileException e) {
            // first run or index deleted: rebuild below
        } catch (CorruptDataException e) {
            System.err.println("Index unreadable (" + e.getMessage() + "); rebuilding.");
        }
        InvertedIndex index = rebuild();
        save(index);
        return index;
    }

    private InvertedIndex rebuild() throws IOException {
        InvertedIndex index = new InvertedIndex();
        for (String document : tokenStore.listDocuments()) {
            try {
                index.addDocument(document, tokenStore.load(document));
            } catch (IOException e) {
                System.err.println("Skipping " + document + " while rebuilding: " + e.getMessage());
            }
        }
        return index;
    }

    public InvertedIndex load() throws IOException {
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            if (!HEADER.equals(reader.readLine())) {
                throw new CorruptDataException("Bad index header: " + file);
            }
            InvertedIndex index = new InvertedIndex();

            int documentCount = parseInt(reader.readLine(), "document count");
            List<String> names = new ArrayList<>();
            for (int i = 0; i < documentCount; i++) {
                String[] parts = split(reader.readLine(), 2);
                names.add(parts[0]);
                index.registerDocument(parts[0], parseInt(parts[1], "token count"));
            }

            int postingCount = parseInt(reader.readLine(), "posting count");
            for (int i = 0; i < postingCount; i++) {
                String[] parts = split(reader.readLine(), 3);
                int docNumber = parseInt(parts[1], "document number");
                if (docNumber < 0 || docNumber >= names.size()) {
                    throw new CorruptDataException("Bad document number in index: " + docNumber);
                }
                String[] raw = parts[2].split(",");
                int[] positions = new int[raw.length];
                for (int j = 0; j < raw.length; j++) {
                    positions[j] = parseInt(raw[j], "position");
                }
                index.putPosting(parts[0], names.get(docNumber), positions);
            }

            if (!END.equals(reader.readLine())) {
                throw new CorruptDataException("Index end marker missing: " + file);
            }
            return index;
        }
    }

    public void save(InvertedIndex index) throws IOException {
        Files.createDirectories(file.getParent());
        Path temp = file.resolveSibling(file.getFileName() + ".tmp");

        try (BufferedWriter writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
            writer.write(HEADER);
            writer.newLine();

            List<String> names = new ArrayList<>(index.documentLengths().keySet());
            writer.write(String.valueOf(names.size()));
            writer.newLine();
            for (String name : names) {
                writer.write(name + "\t" + index.documentLengths().get(name));
                writer.newLine();
            }

            int postingCount = 0;
            for (Map<String, int[]> docs : index.allPostings().values()) {
                postingCount += docs.size();
            }
            writer.write(String.valueOf(postingCount));
            writer.newLine();

            for (Map.Entry<String, Map<String, int[]>> word : index.allPostings().entrySet()) {
                for (Map.Entry<String, int[]> doc : word.getValue().entrySet()) {
                    StringBuilder line = new StringBuilder();
                    line.append(word.getKey()).append('\t')
                            .append(names.indexOf(doc.getKey())).append('\t');
                    int[] positions = doc.getValue();
                    for (int i = 0; i < positions.length; i++) {
                        if (i > 0)
                            line.append(',');
                        line.append(positions[i]);
                    }
                    writer.write(line.toString());
                    writer.newLine();
                }
            }
            writer.write(END);
            writer.newLine();
        } catch (IOException e) {
            Files.deleteIfExists(temp);
            throw e;
        }
        Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE);
    }

    private String[] split(String line, int expected) throws CorruptDataException {
        if (line == null) {
            throw new CorruptDataException("Index is truncated: " + file);
        }
        String[] parts = line.split("\t", -1);
        if (parts.length != expected) {
            throw new CorruptDataException("Bad index line: " + line);
        }
        return parts;
    }

    private int parseInt(String value, String what) throws CorruptDataException {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new CorruptDataException("Bad " + what + " in index: " + value);
        }
    }
}