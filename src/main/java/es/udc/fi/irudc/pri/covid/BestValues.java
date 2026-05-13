package es.udc.fi.irudc.pri.covid;

import java.io.File;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;

import com.fasterxml.jackson.dataformat.xml.XmlMapper;

import org.apache.lucene.analysis.Analyzer;
import org.apache.lucene.analysis.standard.StandardAnalyzer;
import org.apache.lucene.document.Document;
import org.apache.lucene.index.DirectoryReader;
import org.apache.lucene.queryparser.classic.QueryParser;
import org.apache.lucene.search.IndexSearcher;
import org.apache.lucene.search.Query;
import org.apache.lucene.search.ScoreDoc;
import org.apache.lucene.search.TopDocs;
import org.apache.lucene.search.similarities.LMJelinekMercerSimilarity;
import org.apache.lucene.store.Directory;
import org.apache.lucene.store.FSDirectory;

public class BestValues {

    public static void main(String[] args) {
        if (args.length < 3) {
            System.err.println("Uso: java es.udc.fi.irudc.pri.covid.BestValues <ruta_indice> <ruta_topics.xml> <ruta_qrels.txt>");
            System.exit(1);
        }

        Path indexPath   = Paths.get(args[0]);
        File topicsFile  = new File(args[1]);
        String qrelsPath = args[2];

        String[] fields  = {"title", "abstract", "full_text"};
        float[]  lambdas = {0.01f, 0.1f, 0.2f, 0.3f, 0.4f, 0.5f, 0.6f, 0.7f, 0.8f, 0.9f, 1.0f};

        try {
            Map<Integer, Map<String, Integer>> qrels = DataLoader.loadQrels(qrelsPath);
            List<Topics.Topic> topics = parseTopicsXML(topicsFile, 1, 50);

            try (Directory dir          = FSDirectory.open(indexPath);
                 DirectoryReader reader = DirectoryReader.open(dir);
                 Analyzer analyzer      = new StandardAnalyzer()) {

                IndexSearcher searcher = new IndexSearcher(reader);
                System.out.println("Iniciando búsqueda de los mejores valores (MAP@100 y NDCG@100)...\n");

                for (String field : fields) {
                    double bestMAP  = -1.0;
                    float  bestLambdaMAP  = -1.0f;
                    double bestNDCG = -1.0;
                    float  bestLambdaNDCG = -1.0f;

                    for (float lambda : lambdas) {
                        searcher.setSimilarity(new LMJelinekMercerSimilarity(lambda));
                        QueryParser parser = new QueryParser(field, analyzer);

                        double sumMAP100  = 0;
                        double sumNDCG100 = 0;
                        int evaluatedTopics = 0;

                        for (Topics.Topic topic : topics) {
                            int topicId = Integer.parseInt(topic.number());
                            
                            if (!qrels.containsKey(topicId)) continue;

                            Map<String, Integer> topicQrels = qrels.get(topicId);
                            long totalRelevant = Metrics.totalRelevant(topicQrels);
                            if (totalRelevant == 0) continue;

                            String safeQuery = QueryParser.escape(topic.query());
                            Query luceneQuery = parser.parse(safeQuery);
                            TopDocs topDocs   = searcher.search(luceneQuery, 100);

                            List<String> retrievedDocs = new ArrayList<>();
                            for (ScoreDoc sd : topDocs.scoreDocs) {
                                Document doc = reader.storedFields().document(sd.doc);
                                String cordUid = doc.get("cord_uid");
                                if (cordUid != null) retrievedDocs.add(cordUid);
                            }

                            sumMAP100  += Metrics.calculateAP   (retrievedDocs, topicQrels, 100, totalRelevant);
                            sumNDCG100 += Metrics.calculateNDCG (retrievedDocs, topicQrels, 100);
                            evaluatedTopics++;
                        }

                        if (evaluatedTopics == 0) continue;

                        double avgMAP100  = sumMAP100  / evaluatedTopics;
                        double avgNDCG100 = sumNDCG100 / evaluatedTopics;

                        if (avgMAP100  > bestMAP)  { bestMAP  = avgMAP100;  bestLambdaMAP  = lambda; }
                        if (avgNDCG100 > bestNDCG) { bestNDCG = avgNDCG100; bestLambdaNDCG = lambda; }
                    }

                    System.out.printf("CAMPO: %-10s\n", field.toUpperCase());
                    System.out.printf("  Mejor MAP@100  : %.4f (obtenido con Lambda = %.2f)\n", bestMAP,  bestLambdaMAP);
                    System.out.printf("  Mejor NDCG@100 : %.4f (obtenido con Lambda = %.2f)\n", bestNDCG, bestLambdaNDCG);
                    System.out.println("---------------------------------------------------------");
                }
            }

        } catch (Exception e) {
            System.err.println("Error en BestValues: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private static List<Topics.Topic> parseTopicsXML(File xmlFile, int startRange, int endRange) throws Exception {
        XmlMapper mapper = XmlMapper.builder().build();
        Topics allTopics = mapper.readValue(xmlFile, Topics.class);
        
        List<Topics.Topic> filteredTopics = new ArrayList<>();
        // recorrer topics parseados por el codigo auxiliar del campus virtual
        for (Topics.Topic topic : allTopics.topics()) {
            int topicId = Integer.parseInt(topic.number());
            // filtrar rango
            if (topicId >= startRange && topicId <= endRange) {
                filteredTopics.add(topic);
            }
        }
        return filteredTopics;
    }
}