package com.task4;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Random;

import com.task4.config.AppConstants;

public class DataGenerator {

    public static void main(String[] args) throws IOException {
        int count = args.length > 0 ? Integer.parseInt(args[0]) : 1000;
        Path dir = Path.of(AppConstants.DOCUMENTS_DIR);
        Files.createDirectories(dir);

        Random random = new Random(42); // fixed seed: same data every time
        int vocabulary = 5000;

        for (int d = 0; d < count; d++) {
            int words = 500 + random.nextInt(4500);
            StringBuilder text = new StringBuilder();
            for (int i = 0; i < words; i++) {
                // cubing skews the choice toward low numbers: a few very common
                // words and a long tail of rare ones, like real text
                int w = (int) (vocabulary * Math.pow(random.nextDouble(), 3));
                text.append("word").append(w);
                text.append(i % 12 == 11 ? ".\n" : " ");
            }
            if (d % 10 == 0) {
                text.append("\nquantum computing is fascinating\n"); // phrase in 10% of files
            }
            if (d % 100 == 7) {
                text.append("zebrafish\n"); // rare word in 1% of files
            }
            Path file = dir.resolve(String.format(Locale.ROOT, "doc%04d.txt", d));
            Files.writeString(file, text.toString(), StandardCharsets.UTF_8);
        }
        System.out.println("Generated " + count + " documents in " + dir);
    }
}