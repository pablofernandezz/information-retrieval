package es.udc.fi.irudc.pri.covid;

import java.io.IOException;
import java.util.*;

public class Eval {

    public static void main(String[] args) {
        if (args.length < 2) {
            System.err.println("Uso: java es.udc.fi.irudc.pri.covid.Eval <ruta_qrels.txt> <ruta_resultados.txt>");
            System.exit(1);
        }

        try {
            Map<Integer, Map<String, Integer>> qrels   = DataLoader.loadQrels(args[0]);
            Map<Integer, List<String>>         results = DataLoader.loadResults(args[1]);
            System.out.println("Qrels cargados. Topics con juicios: " + qrels.size());
            System.out.println("Resultados cargados. Topics respondidos: " + results.size());
            evaluateAndPrint(qrels, results);
        } catch (IOException e) {
            System.err.println("Error leyendo los archivos: " + e.getMessage());
        }
    }

    private static void evaluateAndPrint(Map<Integer, Map<String, Integer>> qrels,
                                         Map<Integer, List<String>> results) {
        double sumP10 = 0, sumR10 = 0;
        double sumMAP10 = 0, sumMAP100 = 0;
        double sumNDCG10 = 0, sumNDCG100 = 0;
        double sumRR = 0;
        int evaluatedTopics = 0;

        for (Integer topicId : results.keySet()) {
            if (!qrels.containsKey(topicId)) continue;

            List<String>         docs       = results.get(topicId);
            Map<String, Integer> topicQrels = qrels.get(topicId);
            long totalRelevant = Metrics.totalRelevant(topicQrels);
            if (totalRelevant == 0) continue;

            sumP10    += Metrics.calculatePrecision(docs, topicQrels, 10);
            sumR10    += Metrics.calculateRecall   (docs, topicQrels, 10, totalRelevant);
            sumMAP10  += Metrics.calculateAP       (docs, topicQrels, 10, totalRelevant);
            sumMAP100 += Metrics.calculateAP       (docs, topicQrels, 100, totalRelevant);
            sumNDCG10 += Metrics.calculateNDCG     (docs, topicQrels, 10);
            sumNDCG100+= Metrics.calculateNDCG     (docs, topicQrels, 100);
            sumRR     += Metrics.calculateRR       (docs, topicQrels);
            evaluatedTopics++;
        }

        if (evaluatedTopics == 0) {
            System.out.println("No se han podido evaluar queries (comprueba los IDs).");
            return;
        }

        System.out.println("\n================ RESULTADOS MEDIOS (" + evaluatedTopics + " topics) ================");
        System.out.printf("P@10      : %.4f\n", sumP10    / evaluatedTopics);
        System.out.printf("R@10      : %.4f\n", sumR10    / evaluatedTopics);
        System.out.printf("MAP@10    : %.4f\n", sumMAP10  / evaluatedTopics);
        System.out.printf("MAP@100   : %.4f\n", sumMAP100 / evaluatedTopics);
        System.out.printf("binNDCG@10   : %.4f\n", sumNDCG10 / evaluatedTopics);
        System.out.printf("binNDCG@100  : %.4f\n", sumNDCG100/ evaluatedTopics);
        System.out.printf("RR        : %.4f\n", sumRR     / evaluatedTopics);
        System.out.println("===============================================================");
    }
}