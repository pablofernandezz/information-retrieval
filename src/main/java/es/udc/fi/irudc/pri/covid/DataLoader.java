package es.udc.fi.irudc.pri.covid;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.util.*;

public class DataLoader {

    private DataLoader() {}

    public static Map<Integer, Map<String, Integer>> loadQrels(String path) throws IOException {
        Map<Integer, Map<String, Integer>> qrels = new HashMap<>();
        try (BufferedReader br = new BufferedReader(new FileReader(path))) {
            String line;
            while ((line = br.readLine()) != null) {
                String[] parts = line.trim().split("\\s+");
                if (parts.length < 4) continue;
                int topicId  = Integer.parseInt(parts[0]);
                String docId = parts[2];
                int judgment = Integer.parseInt(parts[3]);
                qrels.putIfAbsent(topicId, new HashMap<>());
                qrels.get(topicId).put(docId, judgment);
            }
        }
        return qrels;
    }

    public static Map<Integer, List<String>> loadResults(String path, int start, int end)
            throws IOException {
        Map<Integer, List<String>> results = new HashMap<>();
        try (BufferedReader br = new BufferedReader(new FileReader(path))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (line.startsWith("CAMPO:") || line.startsWith("#") || line.startsWith("-"))
                    continue;
                String[] parts = line.trim().split("\\s+");
                if (parts.length < 6) continue;
                int topicId = Integer.parseInt(parts[0]);
                if (topicId >= start && topicId <= end) {
                    results.putIfAbsent(topicId, new ArrayList<>());
                    results.get(topicId).add(parts[2]); // cord_uid
                }
            }
        }
        return results;
    }

    public static Map<Integer, List<String>> loadResults(String path) throws IOException {
        return loadResults(path, 1, Integer.MAX_VALUE);
    }
}