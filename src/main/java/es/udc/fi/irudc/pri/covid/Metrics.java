package es.udc.fi.irudc.pri.covid;

import java.util.*;

public class Metrics {

    private Metrics() {}

    public static double calculatePrecision(List<String> docs, Map<String, Integer> qrels, int k) {
        int relevant = 0;
        int limit = Math.min(k, docs.size());
        for (int i = 0; i < limit; i++)
            if (qrels.getOrDefault(docs.get(i), 0) > 0) relevant++;
        return (double) relevant / k;
    }

    public static double calculateRecall(List<String> docs, Map<String, Integer> qrels,
                                         int k, long totalRelevant) {
        int relevant = 0;
        int limit = Math.min(k, docs.size());
        for (int i = 0; i < limit; i++)
            if (qrels.getOrDefault(docs.get(i), 0) > 0) relevant++;
        return (double) relevant / totalRelevant;
    }

    public static double calculateAP(List<String> docs, Map<String, Integer> qrels,
                                     int k, long totalRelevant) {
        double sumPrecision = 0;
        int relevantCount = 0;
        int limit = Math.min(k, docs.size());
        for (int i = 0; i < limit; i++) {
            if (qrels.getOrDefault(docs.get(i), 0) > 0) {
                relevantCount++;
                sumPrecision += (double) relevantCount / (i + 1);
            }
        }
        return sumPrecision / totalRelevant;
    }

    //en este codigo se pide cambiar la relevancia a 0 si no relevante y 1, 2 como relevantes
    public static double calculateNDCG(List<String> docs, Map<String, Integer> qrels, int k) {
        double dcg = 0;
        int limit = Math.min(k, docs.size());
        for (int i = 0; i < limit; i++) {
            int rel = qrels.getOrDefault(docs.get(i), 0);
            // cambiar la relevancia a 0 si no relevante y 1, 2 como relevantes
            rel = (rel > 0) ? 1 : 0;
            if (i == 0) dcg += rel;
            else        dcg += rel / (Math.log(i + 1) / Math.log(2));
        }

        List<Integer> ideal = new ArrayList<>();
        for (Integer rel : qrels.values())
            if (rel > 0) ideal.add(rel);
        ideal.sort(Collections.reverseOrder());

        double idcg = 0;
        int idealLimit = Math.min(k, ideal.size());
        for (int i = 0; i < idealLimit; i++) {
            if (i == 0) idcg += ideal.get(i);
            else        idcg += ideal.get(i) / (Math.log(i + 1) / Math.log(2));
        }
        return (idcg == 0) ? 0 : dcg / idcg;
    }

    public static double calculateRR(List<String> docs, Map<String, Integer> qrels) {
        for (int i = 0; i < docs.size(); i++) {
            if (qrels.getOrDefault(docs.get(i), 0) > 0) {
                return 1.0 / (i + 1);
            }
        }
        return 0;
    }

    public static double calculateMetric(String metric, List<String> docs,
                                         Map<String, Integer> qrels, long totalRelevant) {
        switch (metric.toUpperCase()) {
            case "P@10":     return calculatePrecision(docs, qrels, 10);
            case "R@10":     return calculateRecall(docs, qrels, 10, totalRelevant);
            case "MAP@10":   return calculateAP(docs, qrels, 10, totalRelevant);
            case "MAP@100":  return calculateAP(docs, qrels, 100, totalRelevant);
            case "binNDCG@10":  return calculateNDCG(docs, qrels, 10);
            case "binNDCG@100": return calculateNDCG(docs, qrels, 100);
            case "RR":       return calculateRR(docs, qrels);
            default: throw new IllegalArgumentException("Métrica no reconocida: " + metric);
        }
    }

    public static long totalRelevant(Map<String, Integer> topicQrels) {
        return topicQrels.values().stream().filter(j -> j > 0).count();
    }
}