package es.udc.fi.irudc.pri.covid;

import java.nio.file.Path;
import java.nio.file.Paths;

import org.apache.lucene.analysis.Analyzer;
import org.apache.lucene.analysis.standard.StandardAnalyzer;
import org.apache.lucene.document.Document;
import org.apache.lucene.index.DirectoryReader;
import org.apache.lucene.queryparser.classic.QueryParser;
import org.apache.lucene.search.IndexSearcher;
import org.apache.lucene.search.Query;
import org.apache.lucene.search.ScoreDoc;
import org.apache.lucene.search.TopDocs;
import org.apache.lucene.store.Directory;
import org.apache.lucene.store.FSDirectory;

public class FieldSearcher {

    public static void main(String[] args) {
        //  ruta de UN índice generado en la Tarea 1
        if (args.length < 1) {
            System.err.println("Uso: java es.udc.fi.irudc.pri.covid.FieldSearcher <ruta_al_indice_especifico>");
            System.exit(1);
        }

        Path indexPath = Paths.get(args[0]);

        // ---------------------------------------------------------
        // Variables HARD-CODED
        // cambiar para probar otras cosas
        // ---------------------------------------------------------
        String searchField = "abstract"; // campo en el que buscar (ej: full_text, title, abstract)
        String queryString = "covid animal studies"; // consulta sugerida en el enunciado

        // abrir el índice para lectura
        try (Directory dir = FSDirectory.open(indexPath);
             DirectoryReader reader = DirectoryReader.open(dir);
             Analyzer analyzer = new StandardAnalyzer()) {      //IMPORTANTE: se tiene que usar el mismo analizador que se usó para indexar, si no, la consulta no se analizará de la misma forma y no se encontrarán resultados

            // crear el buscador (IndexSearcher)
            IndexSearcher searcher = new IndexSearcher(reader);

            // usar  QueryParser para analizar la consulta, se le indica el campo por defecto y el analizador a usar
            QueryParser parser = new QueryParser(searchField, analyzer);
            // pasar texto (String) a una query lucene 
            Query query = parser.parse(queryString);
            
            System.out.println("Buscando la consulta: '" + queryString + "'");
            System.out.println("En el campo: '" + searchField + "'\n");

            // ejecutar la búsqueda 
            int topK = 10;
            TopDocs topDocs = searcher.search(query, topK);     //devuelve objeto TopDocs con los 10 mejores resultados
            
            System.out.println("Total de documentos que coinciden: " + topDocs.totalHits.value);
            System.out.println("Mostrando los " + topK + " mejores resultados:\n");
            System.out.println("------------------------------------------------------------------");

            // mostrar listado con cord_uid, título y score
            for (int i = 0; i < topDocs.scoreDocs.length; i++) {
                ScoreDoc scoreDoc = topDocs.scoreDocs[i];
                
                // documento real usando su ID interno de Lucene,  lucene no entiende de cord_uid, sino de un ID interno que asigna a cada documento, para recuperar el cord_uid hay que recuperar el documento completo y leer su campo cord_uid
                Document doc = reader.storedFields().document(scoreDoc.doc);
                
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