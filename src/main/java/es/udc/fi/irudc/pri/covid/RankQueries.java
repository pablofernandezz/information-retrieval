package es.udc.fi.irudc.pri.covid;

import java.util.*;

public class RankQueries {

    public record QueryScore(int topicId, double score) {}

    public static void main(String[] args) {
        if (args.length < 4) {
            System.err.println("Uso: java es.udc.fi.irudc.pri.covid.RankQueries <ruta_qrels.txt> <ruta_resultados.txt> <metrica> <rango_queries>");
            System.err.println("Métricas disponibles: P@10, R@10, MAP@10, MAP@100, NDCG@10, NDCG@100");
            System.exit(1);
        }

        String metric   = args[2].toUpperCase();
        String[] range  = args[3].split("-");
        int startRange  = Integer.parseInt(range[0]);
        int endRange    = Integer.parseInt(range[1]);

        try {
            Map<Integer, Map<String, Integer>> qrels   = DataLoader.loadQrels(args[0]);
            Map<Integer, List<String>>         results = DataLoader.loadResults(args[1], startRange, endRange);

            List<QueryScore> queryScores = new ArrayList<>();
            for (Integer topicId : results.keySet()) {
                if (!qrels.containsKey(topicId)) continue;
                Map<String, Integer> topicQrels  = qrels.get(topicId);
                long totalRelevant = Metrics.totalRelevant(topicQrels);
                if (totalRelevant == 0) continue;
                double score = Metrics.calculateMetric(metric, results.get(topicId), topicQrels, totalRelevant);
                queryScores.add(new QueryScore(topicId, score));
            }

            // orden creciente de dificultad = decreciente de score
            queryScores.sort(Comparator.comparingDouble(QueryScore::score).reversed());

            System.out.println("\nORDEN DE CONSULTAS POR DIFICULTAD CRECIENTE (Métrica: " + metric + ")");
            System.out.println("------------------------------------------------------------------");
            System.out.printf("%-10s | %-10s | %-15s\n", "Posición", "Topic ID", "Valor " + metric);
            System.out.println("------------------------------------------------------------------");
            for (int i = 0; i < queryScores.size(); i++) {
                QueryScore qs = queryScores.get(i);
                System.out.printf("%-10d | %-10d | %-15.4f\n", (i + 1), qs.topicId(), qs.score());
            }
            System.out.println("------------------------------------------------------------------");

        } catch (Exception e) {
            System.err.println("Error: " + e.getMessage());
        }
    }
}