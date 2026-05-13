package es.udc.fi.irudc.pri.covid;

import java.io.File;
import java.io.PrintWriter;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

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


public class Search {
    public static void main(String[] args) {
        // Añadimos el RunID como 7º parámetro
        if (args.length < 7) {
            System.err.println("Uso: java es.udc.fi.irudc.pri.covid.Search <ruta_indice> <ruta_topics_xml> <fichero_salida.txt> <campo> <rango_queries(ej:1-50)> <lambda> <run_id>");
            System.exit(1);
        }

        Path indexPath = Paths.get(args[0]);
        File topicsFile = new File(args[1]);
        String outputFile = args[2];
        String searchField = args[3];
        String queryRange = args[4];
        float lambda = Float.parseFloat(args[5]);
        String runId = args[6]; // Nuevo parámetro

        try {
            // primero se parsea el rango de queries
            String[] rangeParts = queryRange.split("-");
            int startQuery = Integer.parseInt(rangeParts[0]);
            int endQuery = Integer.parseInt(rangeParts[1]);

            //parsear el archivo XML de topics
            List<Topics.Topic> topics = parseTopicsXML(topicsFile, startQuery, endQuery);
            System.out.println("Se han cargado " + topics.size() + " topics en el rango " + queryRange);

            //configurar Lucene para la busqueda
            try (Directory dir = FSDirectory.open(indexPath);
                DirectoryReader reader = DirectoryReader.open(dir);
                Analyzer analyzer = new StandardAnalyzer();
                PrintWriter writer = new PrintWriter(outputFile, "UTF-8")) {

                IndexSearcher searcher = new IndexSearcher(reader);
                searcher.setSimilarity(new LMJelinekMercerSimilarity(lambda));
                QueryParser parser = new QueryParser(searchField, analyzer);

                // Única cabecera permitida por el enunciado: metadatos
                writer.printf(java.util.Locale.US, "CAMPO: %s | RANGO: %s | LAMBDA: %.2f\n", searchField, queryRange, lambda);
                
                // ELIMINADAS LAS CABECERAS VISUALES PARA EVITAR FALLOS EN trec_eval

                for (Topics.Topic topic : topics) {
                    String safeQueryText = QueryParser.escape(topic.query());
                    Query luceneQuery = parser.parse(safeQueryText);
                    TopDocs topDocs = searcher.search(luceneQuery, 100);

                    for (int i = 0; i < topDocs.scoreDocs.length; i++) {
                        ScoreDoc scoreDoc = topDocs.scoreDocs[i];
                        Document doc = reader.storedFields().document(scoreDoc.doc);
                        String cordUid = doc.get("cord_uid");
                        
                        if (cordUid == null) continue;

                        // formato estricto de TREC, inyectando el RunID por parámetro
                        writer.printf(java.util.Locale.US, "%-7d Q0   %-14s %-6d %-11.6f %s\n",
                                Integer.parseInt(topic.number()),
                                cordUid,
                                (i + 1), 
                                scoreDoc.score,
                                runId 
                        );
                    }
                }
            }

            System.out.println("Búsqueda completada. Resultados guardados en: " + outputFile);

        } catch (Exception e) {
            System.err.println("Error ejecutando la búsqueda: " + e.getMessage());
            e.printStackTrace();
        }
    }

    //metodo auxiliar para leer el XML y extraer los topics que caen dentro del rango especificado.
    private static List<Topics.Topic> parseTopicsXML(File xmlFile, int startRange, int endRange) throws Exception {
        XmlMapper mapper = XmlMapper.builder().build();
        Topics allTopics = mapper.readValue(xmlFile, Topics.class);
        
        List<Topics.Topic> filteredTopics = new ArrayList<>();
        // recorrer topics parseados por el codigo auxiliar del campus virtual
        for (Topics.Topic topic : allTopics.topics()) {
            int topicId = Integer.parseInt(topic.number());
            // filtrar rango que se pide por terminal
            if (topicId >= startRange && topicId <= endRange) {
                filteredTopics.add(topic);
            }
        }
        return filteredTopics;
    }
}