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
        // Variables HARD-CODED
        // ---------------------------------------------------------
        String queryString = "covid animal studies";    
        //  buscar en tres campos a la vez
        String[] fields = {"title", "abstract", "full_text"};
        //si aqui se pone un array de strings con varias consultas, se pueden hacer consultas booleanas complejas, por ejemplo:
        // String[] queryStrings = {
        //     "covid",
        //     "animal",
        //     "studies"
        // };  
        //depues al buscar se asocioan 1 a 1 covid -> title, animal -> abstract, studies -> full_text, y se pueden aplicar las cláusulas booleanas a cada una de ellas...


        // Lógica de las cláusulas
        // MUST: Tiene que aparecer si o so en ese campo.
        // SHOULD: Si aparece en ese campo suma puntos (score), pero no es obligatorio.
        // MUST_NOT: No puede aparecer en ese campo.
        BooleanClause.Occur[] flags = {
            BooleanClause.Occur.SHOULD,  // title: Que sume puntos si esta en el título
            BooleanClause.Occur.MUST,    // abstract: OBLIGATORIO que este en el abstract sino se descarta el documento
            BooleanClause.Occur.SHOULD   // full_text: Que sume puntos si esta en el texto completo
        };
        //otras opciones: MUST_NOT: No puede aparecer en ese campo, si aparece se descarta el documento
        //                FILTER:   Igual a MUST pero no afecta al score, sirve para evitar darle puntos de mas a un doc si repite el termino

        try (Directory dir = FSDirectory.open(indexPath);
             DirectoryReader reader = DirectoryReader.open(dir);
             Analyzer analyzer = new StandardAnalyzer()) {

            IndexSearcher searcher = new IndexSearcher(reader);

            // metodo estático parse del MultiFieldQueryParser para aplicar las cláusulas
            Query query = MultiFieldQueryParser.parse(queryString, fields, flags, analyzer);
            
            System.out.println("Buscando la consulta: '" + queryString + "'");
            System.out.println("En los campos: title (SHOULD), abstract (MUST), full_text (SHOULD)");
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