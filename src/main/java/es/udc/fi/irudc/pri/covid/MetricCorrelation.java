package es.udc.fi.irudc.pri.covid;

import java.util.*;
import org.apache.commons.math3.stat.correlation.KendallsCorrelation;

public class MetricCorrelation {

    public static void main(String[] args) {
        if (args.length < 3) {
            System.err.println("Uso: java es.udc.fi.irudc.pri.covid.MetricCorrelation <ruta_qrels.txt> <ruta_resultados.txt> <rango_queries>");
            System.exit(1);
        }

        String[] range = args[2].split("-");
        int startRange = Integer.parseInt(range[0]);
        int endRange   = Integer.parseInt(range[1]);
        String[] metrics = {"P@10", "R@10", "MAP@10", "MAP@100", "NDCG@10", "NDCG@100"};

        try {
            Map<Integer, Map<String, Integer>> qrels   = DataLoader.loadQrels(args[0]);
            Map<Integer, List<String>>         results = DataLoader.loadResults(args[1], startRange, endRange);

            List<Integer> validTopics = new ArrayList<>();
            for (Integer topicId : results.keySet()) {
                if (qrels.containsKey(topicId) && Metrics.totalRelevant(qrels.get(topicId)) > 0)
                    validTopics.add(topicId);
            }
            Collections.sort(validTopics);

            // scoreMatrix[metrica][topic]
            double[][] scoreMatrix = new double[metrics.length][validTopics.size()];
            for (int i = 0; i < metrics.length; i++) {
                for (int j = 0; j < validTopics.size(); j++) {
                    int topicId = validTopics.get(j);
                    Map<String, Integer> topicQrels = qrels.get(topicId);
                    long totalRelevant = Metrics.totalRelevant(topicQrels);
                    scoreMatrix[i][j] = Metrics.calculateMetric(
                            metrics[i], results.get(topicId), topicQrels, totalRelevant);
                }
            }

            KendallsCorrelation kendall = new KendallsCorrelation();
            System.out.println("\nMATRIZ DE CORRELACIÓN KENDALL TAU-B (" + validTopics.size() + " queries evaluadas)");
            System.out.println("Rango: Valores entre -1 (Total desacuerdo) y 1 (Total acuerdo).\n");

            System.out.printf("%-10s", "");
            for (String m : metrics) System.out.printf("| %-9s ", m);
            System.out.println("|\n" + "-".repeat(78));

            for (int i = 0; i < metrics.length; i++) {
                System.out.printf("%-10s", metrics[i]);
                for (int j = 0; j < metrics.length; j++) {
                    if (i == j) System.out.printf("| %-9s ", "1.0000");
                    else        System.out.printf("| %-9.4f ", kendall.correlation(scoreMatrix[i], scoreMatrix[j]));
                }
                System.out.println("|");
            }
            System.out.println("-".repeat(78));

        } catch (Exception e) {
            System.err.println("Error: " + e.getMessage());
            e.printStackTrace();
        }
    }
}