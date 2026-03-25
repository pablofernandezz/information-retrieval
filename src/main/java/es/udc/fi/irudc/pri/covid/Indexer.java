package es.udc.fi.irudc.pri.covid;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.apache.lucene.analysis.Analyzer;
import org.apache.lucene.analysis.standard.StandardAnalyzer;
import org.apache.lucene.document.Document;
import org.apache.lucene.document.Field;
import org.apache.lucene.document.StringField;
import org.apache.lucene.document.TextField;
import org.apache.lucene.document.FieldType;
import org.apache.lucene.index.IndexWriter;
import org.apache.lucene.index.IndexWriterConfig;
import org.apache.lucene.store.Directory;
import org.apache.lucene.store.FSDirectory;

import com.fasterxml.jackson.databind.ObjectReader;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.dataformat.csv.CsvMapper;
import com.fasterxml.jackson.dataformat.csv.CsvSchema;

import es.udc.fi.irudc.pri.util.ObjectReaderUtils;

public class Indexer {
    //lector para json
    private static final ObjectReader JSON_READER = JsonMapper.builder().findAndAddModules().build().readerFor(ArticleText.class);
    public static void main(String[] args) {
        // comprobar argumentos
        if (args.length < 4) {
            System.err.println("Uso: java es.udc.fi.irudc.pri.covid.Indexer <ruta_datos> <ruta_indice> <num_hilos> <store_full_text>");
            System.exit(1);
        }

        Path datasetPath = Paths.get(args[0]);
        Path indexPathBase = Paths.get(args[1]);
        int numThreads = Integer.parseInt(args[2]);
        boolean storeFullText = Boolean.parseBoolean(args[3]);

        Path csvPath = datasetPath.resolve("metadata.csv");

        // configurar lector
        CsvSchema schema = CsvSchema.emptySchema().withHeader();
        ObjectReader csvReader = new CsvMapper().readerFor(Article.class).with(schema);

        // configurar lucene
        try {
            System.out.println("Leyendo metadata.csv...");
            List<Article> allArticles = ObjectReaderUtils.readAllValues(csvPath, csvReader);
            System.out.println("Se han leído " + allArticles.size() + " filas del CSV.");

            //filtrar duplicados por cor_uid
            List<Article> uniqueArticles = filterDuplicates(allArticles);
            System.out.println("Artículos únicos a indexar: " + uniqueArticles.size());

            //nombrar la carpeta final según los parámetros para poder comparar el tamaño después
            String folderName = "index_" + numThreads + "_threads_store_" + storeFullText;
            Path currentIndexPath = indexPathBase.resolve(folderName);
            
            System.out.println("\n--------------------------------------------------");
            System.out.println("Iniciando indexación...");
            System.out.println("Hilos: " + numThreads + " | Almacenar full-text: " + storeFullText);
            
            long startTime = System.currentTimeMillis();
            // Pasamos los nuevos parámetros a la función
            indexWithThreads(uniqueArticles, currentIndexPath, datasetPath, numThreads, storeFullText);
            long endTime = System.currentTimeMillis();
            
            System.out.println("Tiempo total: " + (endTime - startTime) + " ms");
            System.out.println("Índice guardado en: " + currentIndexPath.toString());
            System.out.println("--------------------------------------------------");

        } catch (Exception e) {
            System.err.println("Error general: " + e.getMessage());
            e.printStackTrace();
        }
    }

    // Recorre toda la lista de articulos y elimina los repetidos (mismo cord_uid)
    private static List<Article> filterDuplicates(List<Article> articles) {
        Set<String> seenUids = new HashSet<>();
        List<Article> unique = new ArrayList<>();
        
        for (Article article : articles) {
            String uid = article.cordUid();
            if (uid != null && !uid.isEmpty() && !seenUids.contains(uid)) { //si esta vacio/es nulo o ya lo hemos visto no se añade
                seenUids.add(uid);
                unique.add(article);
            }
        }
        return unique;
    }

    // logica para indexar usando un pool de hilos.
    private static void indexWithThreads(List<Article> articles, Path indexPath, Path datasetPath, int numThreads, boolean storeFullText) throws IOException {
        
        try (Directory dir = FSDirectory.open(indexPath);
             Analyzer analyzer = new StandardAnalyzer()) {

            IndexWriterConfig iwc = new IndexWriterConfig(analyzer);
            iwc.setOpenMode(IndexWriterConfig.OpenMode.CREATE);
            
            FieldType vectorFieldType = new FieldType(TextField.TYPE_STORED);
            vectorFieldType.setStoreTermVectors(true);

            //Nota importante: el IndexWriter es thread-safe, por lo que podemos compartirlo entre los hilos. Cada hilo se encargará de procesar un artículo y añadirlo al índice usando el mismo IndexWriter.
            try (IndexWriter writer = new IndexWriter(dir, iwc)) {
                ///pool de hilos para poder reutilizarlos y no saturar la cpu
                ExecutorService executor = Executors.newFixedThreadPool(numThreads);
                AtomicInteger count = new AtomicInteger(0);   //atomic integer para contar el progreso de forma segura entre hilos
                int totalArticles = articles.size();
                
                for (Article article : articles) {
                    executor.submit(() -> {
                        try {
                            processAndIndexArticle(article, writer, datasetPath, vectorFieldType, count, totalArticles, storeFullText);
                        } catch (Exception e) {
                            System.err.println("Error indexando artículo " + article.cordUid() + ": " + e.getMessage());
                        }
                    });
                }
                
                executor.shutdown();
                try {
                    executor.awaitTermination(2, TimeUnit.HOURS);
                } catch (InterruptedException e) {
                    System.err.println("La indexación fue interrumpida.");
                }
            }
        }
    }

    // El trabajo que hace cada hilo individualmente.
   private static void processAndIndexArticle(Article article, IndexWriter writer, Path datasetPath, FieldType vectorFieldType, AtomicInteger count, int totalArticles, boolean storeFullText) throws IOException {
        Document doc = new Document();
        
        //Lucene indexa el texto como un bloque exacto e indivisible
        doc.add(new StringField("cord_uid", article.cordUid(), Field.Store.YES));

        if (article.title() != null) {
            doc.add(new Field("title", article.title(), vectorFieldType));
        }
        if (article.authors() != null) {
            doc.add(new Field("authors", article.authors(), vectorFieldType));
        }
        if (article.abstractText() != null) {
            doc.add(new Field("abstract", article.abstractText(), vectorFieldType));
        }
        
        if (article.publishTime() != null) {
            doc.add(new StringField("publish_time", article.publishTime(), Field.Store.YES));
        }
        //texto, lo pasa a minúsculas, quita signos de puntuación y lo divide en palabras (tokens)
        if (article.journal() != null) {
            doc.add(new TextField("journal", article.journal(), Field.Store.YES));
        }
        if (article.doi() != null) {
            doc.add(new StringField("doi", article.doi(), Field.Store.YES));
        }
        if (article.url() != null) {
            doc.add(new StringField("url", article.url(), Field.Store.YES));
        }
        if (article.license() != null) {
            doc.add(new StringField("license", article.license(), Field.Store.YES));
        }

        String jsonRelativePath = getBestJsonPath(article);
        String fullText = "";
        if (jsonRelativePath != null) {
            fullText = extractTextFromJson(datasetPath.resolve(jsonRelativePath));
        }

        if (!fullText.isEmpty()) {
            //  tipo de campo base que NO se almacena 
            FieldType fullTextFieldType = new FieldType(TextField.TYPE_NOT_STORED);
            
            // guarda los vectores (V)
            fullTextFieldType.setStoreTermVectors(true);
            
            // si parámetro consola es true, activamos el almacenamiento del texto (S)
            if (storeFullText) {
                fullTextFieldType.setStored(true);
            }
            
            // añadir el campo
            doc.add(new Field("full_text", fullText, fullTextFieldType));
        }

        writer.addDocument(doc);

        int current = count.incrementAndGet();
        if (current % 10000 == 0 || current == totalArticles) {
            double percentage = (current * 100.0) / totalArticles;
            System.out.printf("Indexados %d de %d documentos (%.2f%%)\n", current, totalArticles, percentage);
        }
    }

    //Devuelve la ruta relativa del mejor JSON según el enunciado.
    private static String getBestJsonPath(Article article) {
        //se extraen las columnas con las rutas
        String pmc = article.pmc_json_files();
        String pdf = article.pdf_json_files();

        //prioridad PMC > PDF, si no hay ninguno de los dos devuelve null
        if (pmc != null && !pmc.trim().isEmpty()) {
            //si hay varios archivos separados por ; split(";")[0] coge solo el primer trozo
            //trim() para quitar espacios en blanco al principio o al final
            return pmc.split(";")[0].trim();
        }
        if (pdf != null && !pdf.trim().isEmpty()) {
            return pdf.split(";")[0].trim();
        }
        return null;
    }

    //lee el archivo JSON y extrae el texto uniendo todos los párrafos de "body_text"
    private static String extractTextFromJson(Path jsonPath) {
        try {
            //pasa el archivo JSON a un objeto ArticleText usando el ObjectReader configurado al principio
            ArticleText parsedJson = JSON_READER.readValue(jsonPath.toFile());
            if (parsedJson == null || parsedJson.body_text() == null) return ""; //si esta vacio o no tiene body_text, devolvemos cadena vacía

            StringBuilder sb = new StringBuilder();
            //recorrer cada sección de body_text y añadir su texto al StringBuilder, separando con un salto de línea
            for (ArticleText.BodySection section : parsedJson.body_text()) {
                if (section.text() != null) {
                    sb.append(section.text()).append("\n");
                }
            }
            //cuando se termina devuelve el string
            return sb.toString();
        } catch (IOException e) {
            return ""; // Archivo faltante o corrupto, lo ignoramos
        }
    }
}