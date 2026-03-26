package es.udc.fi.irudc.pri.covid;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.apache.lucene.document.Document;
import org.apache.lucene.index.DirectoryReader;
import org.apache.lucene.index.Term;
import org.apache.lucene.index.Terms;
import org.apache.lucene.index.TermsEnum;
import org.apache.lucene.search.IndexSearcher;
import org.apache.lucene.search.Query;
import org.apache.lucene.search.TermQuery;
import org.apache.lucene.search.TopDocs;
import org.apache.lucene.store.Directory;
import org.apache.lucene.store.FSDirectory;
import org.apache.lucene.util.BytesRef;

public class TermStats {
    // record auxiliar  
    public record TermStatsRecord(String term, long tf, double idf, double tfIdf) {}

    public static void main(String[] args) {
        // Se pide la ruta, el cord_uid y el campo a analizar
        if (args.length < 3) {
            System.err.println("Uso: java es.udc.fi.irudc.pri.covid.TermStats <ruta_indice> <cord_uid> <campo>");
            System.exit(1);
        }

        Path indexPath = Paths.get(args[0]);
        String cordUid = args[1];
        String field = args[2];

        try (Directory dir = FSDirectory.open(indexPath);
             DirectoryReader reader = DirectoryReader.open(dir)) {

            IndexSearcher searcher = new IndexSearcher(reader);

            // buscar el documento exacto por su cord_uid
            Query query = new TermQuery(new Term("cord_uid", cordUid));
            TopDocs topDocs = searcher.search(query, 1);

            if (topDocs.totalHits.value == 0) {
                System.out.println("No se encontró el documento con cord_uid: " + cordUid);
                return;
            }

            int internalDocId = topDocs.scoreDocs[0].doc;
            Document doc = searcher.storedFields().document(internalDocId);

            String title = doc.get("title");
            String fieldContent = doc.get(field);

            //  información básica
            System.out.println("==================================================");
            System.out.println("CORD_UID: " + cordUid);
            System.out.println("TÍTULO: " + (title != null ? title : "[Sin título]"));
            System.out.println("CAMPO ANALIZADO: " + field);
            System.out.println("CONTENIDO DEL CAMPO:\n" + (fieldContent != null ? fieldContent : "[El campo no está almacenado o está vacío]"));
            System.out.println("==================================================\n");

            // vectores de términos para ese campo
            Terms vector = reader.termVectors().get(internalDocId, field);
            if (vector == null) {
                System.out.println("No hay vectores de términos almacenados para el campo '" + field + "' en este documento. Asegúrate de haber indexado con la 'V'.");
                return;
            }
            
            TermsEnum termsEnum = vector.iterator();
            BytesRef text;
            List<TermStatsRecord> statsList = new ArrayList<>();
            
            long totalTermsInField = 0; // Suma total de palabras
            int numDocsInCollection = reader.numDocs(); // N (Total de documentos en el índice)

            // Iterar sobre cada termino unico del documento
            while ((text = termsEnum.next()) != null) {
                String termString = text.utf8ToString();
                
                // tf: Frecuencia del termino en el documento
                long tf = termsEnum.totalTermFreq(); 
                totalTermsInField += tf;

                // df: Frecuencia de documento en toda la colección
                int df = reader.docFreq(new Term(field, termString));
                
                // idflog10 = log10(N / df)
                double idf = Math.log10((double) numDocsInCollection / df);
                
                // tf x idflog10
                double tfIdf = tf * idf;

                statsList.add(new TermStatsRecord(termString, tf, idf, tfIdf));
            }

            System.out.println("Número TOTAL de términos en el campo (incluyendo repeticiones): " + totalTermsInField);
            System.out.println("Número de términos ÚNICOS: " + statsList.size());
            System.out.println("--------------------------------------------------");

            // Ordenar y mostrar los Top 10 según las 3 metricas usando el nuevo Record
            printTop10("TOP 10 POR TF (Frecuencia en el documento):", statsList, Comparator.comparingDouble(TermStatsRecord::tf));
            printTop10("TOP 10 POR IDFlog10 (Especificidad):", statsList, Comparator.comparingDouble(TermStatsRecord::idf));
            printTop10("TOP 10 POR TF x IDF (Relevancia global):", statsList, Comparator.comparingDouble(TermStatsRecord::tfIdf));

        } catch (Exception e) {
            System.err.println("Error procesando estadísticas: " + e.getMessage());
            e.printStackTrace();
        }
    }

    // Método auxiliar actualizado para usar TermStatsRecord
    private static void printTop10(String header, List<TermStatsRecord> list, Comparator<TermStatsRecord> comparator) {
        System.out.println("\n" + header);
        list.stream()
            .sorted(comparator.reversed()) // Orden descendente (de mayor a menor)
            .limit(10)
            .forEach(t -> System.out.printf("Término: %-20s | TF: %3d | IDF: %7.4f | TF-IDF: %7.4f\n", 
                                            t.term(), t.tf(), t.idf(), t.tfIdf()));
    }
}