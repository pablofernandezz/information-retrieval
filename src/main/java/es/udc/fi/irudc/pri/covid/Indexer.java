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
            List<Article> allArticles = ObjectReaderUtils.readAllValues(csvPath, csvReader);    //lee todo el csv y lo convierte en una lista de objetos
            System.out.println("Se han leído " + allArticles.size() + " filas del CSV.");

            //filtrar duplicados por cor_uid
            List<Article> uniqueArticles = filterDuplicates(allArticles);
            System.out.println("Artículos únicos a indexar: " + uniqueArticles.size());

            //nombrar la carpeta final según los parámetros para poder comparar el tamaño después
            String folderName = "index_" + numThreads + "_threads_store_" + storeFullText;
            Path currentIndexPath = indexPathBase.resolve(folderName);      //devueleve la ruta final
            
            System.out.println("\n--------------------------------------------------");
            System.out.println("Iniciando indexación...");
            System.out.println("Hilos: " + numThreads + " | Almacenar full-text: " + storeFullText);
            
            long startTime = System.currentTimeMillis();
            // Pasamos los nuevos parámetros a la función y medimos el tiempo con endTime - startTime al finalizar

            /*          ESTA SECCIÓN COMENTADA ES DE LA DEFENSA DE LA P1
            // filtrar los articulos para solo guardar los que acaban en '1' antes de pasarlos al indexador.
            List<Article> filteredArticles = uniqueArticles.stream()
                .filter(article -> article.whoCovidenceId() != null && article.whoCovidenceId().endsWith("1"))
                .toList();
            System.out.println("Artículos filtrados a indexar: " + filteredArticles.size());
            */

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
        Set<String> seenUids = new HashSet<>();     //hashSet es rapidisimo para buscar si un elemento ya existe
        List<Article> unique = new ArrayList<>();
        
        for (Article article : articles) {
            String uid = article.cordUid();
            if (uid != null && !uid.isEmpty() && !seenUids.contains(uid)) { //si esta vacio/es nulo o ya lo hemos visto no se añade
                seenUids.add(uid);          //añadimos cord_uid al hashset de vistos para despues poder comprobar rapido si ya esta
                unique.add(article);        //se añade tambien a la lista que es lo que devolvemos al final
            }
        }
        return unique;      //devolvemos la lista sin duplicados
    }

    // logica para indexar usando un pool de hilos.
    private static void indexWithThreads(List<Article> articles, Path indexPath, Path datasetPath, int numThreads, boolean storeFullText) throws IOException {
        
        try (Directory dir = FSDirectory.open(indexPath);
             Analyzer analyzer = new StandardAnalyzer()) {      //standard analyzer es el más común, se encarga de tokenizar el texto, quitar stop words, etc

            IndexWriterConfig iwc = new IndexWriterConfig(analyzer);
            iwc.setOpenMode(IndexWriterConfig.OpenMode.CREATE);     //si ya existe el índice lo borra y crea uno nuevo, CREATE_OR_APPEND para añadir a uno existente
            
            FieldType vectorFieldType = new FieldType(TextField.TYPE_STORED);   //creando un nuevo FieldType que: es indexado (se puede buscar), tokenizado (dividido en terminos), almacenado (se puede recuperar el texto original)
            vectorFieldType.setStoreTermVectors(true);                   // necesario para poder recuperar terminos y posiciones

            //Nota importante: el IndexWriter es thread-safe, por lo que podemos compartirlo entre los hilos. Cada hilo se encargará de procesar un artículo y añadirlo al índice usando el mismo IndexWriter.
            try (IndexWriter writer = new IndexWriter(dir, iwc)) {
                ///pool de hilos para poder reutilizarlos y no saturar la cpu
                ExecutorService executor = Executors.newFixedThreadPool(numThreads);
                AtomicInteger count = new AtomicInteger(0);   //atomic integer para contar el progreso de forma segura entre hilos
                int totalArticles = articles.size();
                
                for (Article article : articles) {
                    executor.submit(() -> {     //no ejecuta la tarea directamente, solo la añade a una cola, el pool de hilos se encarga de ejecutarla cuando se libera un hilo
                        try {
                            processAndIndexArticle(article, writer, datasetPath, vectorFieldType, count, totalArticles, storeFullText);
                        } catch (Exception e) {
                            System.err.println("Error indexando artículo " + article.cordUid() + ": " + e.getMessage());
                        }
                    });
                }
                
                executor.shutdown();        //indica que no se añadiran mas tareas
                try {
                    executor.awaitTermination(2, TimeUnit.HOURS);   //espera a que terminen todas las tareas, con un timeout por si algo se queda colgado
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
        doc.add(new StringField("cord_uid", article.cordUid(), Field.Store.YES));                   //StringField no se tokeniza, se guarda como un unico termino, solo se puede buscar por e valor exacto 

        if (article.title() != null) {
            doc.add(new Field("title", article.title(), vectorFieldType));                          //Field, depende de la configuracion de antes         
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
        if (article.journal() != null) {
            doc.add(new TextField("journal", article.journal(), Field.Store.YES));                  //TextField se tokeniza se analiza (lowercase, stop words, etc), se puede buscar por terminos individuales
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
        // añadir el campo al documento
        if (article.whoCovidenceId() != null) {
            doc.add(new StringField("who_covidence_id", article.whoCovidenceId(), Field.Store.YES));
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