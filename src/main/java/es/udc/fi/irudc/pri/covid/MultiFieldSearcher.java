package es.udc.fi.irudc.pri.covid;

import java.nio.file.Path;
import java.nio.file.Paths;

import org.apache.lucene.analysis.Analyzer;
import org.apache.lucene.analysis.standard.StandardAnalyzer;
import org.apache.lucene.document.Document;
import org.apache.lucene.index.DirectoryReader;
import org.apache.lucene.queryparser.classic.MultiFieldQueryParser;
import org.apache.lucene.search.BooleanClause;
import org.apache.lucene.search.IndexSearcher;
import org.apache.lucene.search.Query;
import org.apache.lucene.search.ScoreDoc;
import org.apache.lucene.search.TopDocs;
import org.apache.lucene.store.Directory;
import org.apache.lucene.store.FSDirectory;

public class MultiFieldSearcher {

    public static void main(String[] args) {
        if (args.length < 1) {
            System.err.println("Uso: java es.udc.fi.irudc.pri.covid.MultiFieldSearcher <ruta_al_indice_especifico>");
            System.exit(1);
        }

        Path indexPath = Paths.get(args[0]);

        // ---------------------------------------------------------
        // Variables HARD-CODED (modificadas para la nueva consulta)
        // ---------------------------------------------------------
        // Queremos: documentos que NO tengan 'biorxiv' en 'license' y SI tengan 'coronavirus spike protein' en 'full_text'
        String[] fields = {"license", "full_text"};
        String[] queryStrings = {"biorxiv", "coronavirus spike protein"};
        BooleanClause.Occur[] flags = {
            BooleanClause.Occur.MUST_NOT, // license: NO debe contener 'biorxiv'
            BooleanClause.Occur.MUST      // full_text: DEBE contener 'coronavirus spike protein'
        };

        try (Directory dir = FSDirectory.open(indexPath);
             DirectoryReader reader = DirectoryReader.open(dir);
             Analyzer analyzer = new StandardAnalyzer()) {

            IndexSearcher searcher = new IndexSearcher(reader);

            // Usamos el método parse para aplicar las cláusulas
            Query query = MultiFieldQueryParser.parse(queryStrings, fields, flags, analyzer);
            System.out.println("Consulta final interpretada por Lucene: " + query.toString());
            System.out.println("\n");

            int topK = 10;
            TopDocs topDocs = searcher.search(query, topK);
            
            System.out.println("Total de documentos que coinciden: " + topDocs.totalHits.value);
            System.out.println("Mostrando los " + topK + " mejores resultados:\n");
            System.out.println("------------------------------------------------------------------");

            // Listado con cord_uid, título y score 
            for (int i = 0; i < topDocs.scoreDocs.length; i++) {
                ScoreDoc scoreDoc = topDocs.scoreDocs[i];
                Document doc = searcher.storedFields().document(scoreDoc.doc);
                
                String cordUid = doc.get("cord_uid");
                String title = doc.get("title");
                float score = scoreDoc.score;
                
                System.out.printf("%2d. Score: %8.4f | UID: %s | Título: %s\n", 
                                  (i + 1), score, cordUid, title != null ? title : "[Sin título]");
            }
            System.out.println("------------------------------------------------------------------");

        } catch (Exception e) {
            System.err.println("Error durante la búsqueda: " + e.getMessage());
            e.printStackTrace();
        }
    }
}