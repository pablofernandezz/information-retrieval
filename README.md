Fernández Martí, Pablo

# UDC - Recuperación de Información - Práctica 1 

Repositorio correspondiente a la Práctica 1. 

El objetivo es analizar, indexar y realizar búsquedas sobre la colección de documentos CORD-19 utilizando Apache Lucene.

### Notas Importantes
* **Datos e Índices:** Tal y como se especifica en el enunciado, el dataset original (`metadata.csv` y archivos JSON) y los índices generados **NO** están incluidos en este repositorio. Las rutas a estos recursos se deben proporcionar mediante argumentos por línea de comandos.
* **Configuración Lucene:** Todas las pruebas y procesos de indexación/búsqueda se realizan utilizando el `StandardAnalyzer` y el modelo de Recuperación de Información por defecto de Lucene 9.8.0.

---

## Instrucciones de Ejecución

Antes de ejecutar cualquier clase, es necesario compilar el proyecto usando Maven desde el directorio raíz del proyecto:
```bash
mvn clean compile
```
A continuación se detalla cómo ejecutar cada una de las tareas principales (T1 a T5). Todas las clases están dentro del paquete es.udc.fi.irudc.pri.covid.

### Tarea 1: Indexación (Concurrente)

Lee el dataset, filtra duplicados, gestiona la prioridad de los archivos JSON (PMC sobre PDF) e indexa los documentos utilizando hilos.

    Clase: Indexer

    Argumentos: <ruta_datos> <ruta_indice> <num_hilos> <store_full_text>

    Ejemplo de ejecución:
```bash
mvn exec:java -Dexec.mainClass="es.udc.fi.irudc.pri.covid.Indexer" -Dexec.args="/home/pablo/UDC/3º/Computación/RI/Practica/cord-19_2020-07-16/2020-07-16/ ./indices_covid 8 true"
```
    (Nota: El parámetro store_full_text a true almacena tanto el texto como los vectores del full_text. A false, solo lo indexa).

  Tiempos de ejecución
    1 thread : Tiempo total: 617134 ms = 10:21 min aprox.
    4 threads: Tiempo total: 268647 ms = 04:33 min aprox.
    4 threads: Tiempo total: 182927 ms = 03:07 min aprox.

### Tarea 2: Búsqueda en un campo específico

Utiliza QueryParser para buscar una consulta ("covid animal studies") en un campo concreto.

    Clase: FieldSearcher

    Argumentos: <ruta_indice_generado>

    Ejemplo de ejecución:
```bash
mvn exec:java -Dexec.mainClass="es.udc.fi.irudc.pri.covid.FieldSearcher" -Dexec.args="./indices_covid/index_8_threads_store_true"
```

### Tarea 3: Búsqueda en múltiples campos

Utiliza MultiFieldQueryParser combinando los campos title (SHOULD), abstract (MUST) y full_text (SHOULD).

    Clase: MultiFieldSearcher

    Argumentos: <ruta_indice_generado>

    Ejemplo de ejecución:
```bash
mvn exec:java -Dexec.mainClass="es.udc.fi.irudc.pri.covid.MultiFieldSearcher" -Dexec.args="./indices_covid/index_8_threads_store_true"
```


### Tarea 4: Estadísticas de un documento específico

Muestra el Top 10 de términos de un documento y campo concretos, ordenados por TF, IDF y TFxIDF.

    Clase: TermStats

    Argumentos: <ruta_indice_generado> <cord_uid> <campo>

    Ejemplo de ejecución:
```bash
mvn exec:java -Dexec.mainClass="es.udc.fi.irudc.pri.covid.TermStats" -Dexec.args="./indices_covid/index_8_threads_store_true oa8vzf02 abstract"
```

### Tarea 5: Estadísticas globales de la colección

Extrae métricas globales (Vocabulario total) y muestra los 10 términos más/menos específicos (DF) y con más/menos ocurrencias totales (TTF) para un campo.

    Clase: CollectionStats

    Argumentos: <ruta_indice_generado> <campo>

    Ejemplo de ejecución:
```bash
mvn exec:java -Dexec.mainClass="es.udc.fi.irudc.pri.covid.CollectionStats" -Dexec.args="./indices_covid/index_8_threads_store_true abstract"
```

# Práctica 2: Evaluación de Sistemas de Recuperación (TREC)

Para esta práctica, la lectura de ficheros y el cálculo matemático de las métricas se ha separado en dos clases auxiliares (DataLoader.java y Metrics.java) para favorecer un diseño limpio y menos repetitivo.

### Tarea 1: Búsqueda y Generación de Run (Search)

Procesa un archivo XML con consultas (Topics), aplica el modelo LM Jelinek-Mercer con un Lambda determinado y exporta los 100 mejores resultados en formato estándar TREC.

Clase: Search
```bash
Argumentos: <ruta_indice> <ruta_topics_xml> <fichero_salida.txt> <campo> <rango_queries(ej:1-50)> <lambda> <run_id>
```
Ejemplo de ejecución:
```bash
mvn exec:java -Dexec.mainClass="es.udc.fi.irudc.pri.covid.Search" -Dexec.args="./indices_covid/index_8_threads_store_true topics-rnd5.xml resultados_abstract_l05.txt abstract 1-50 0.5 RUN-ABS-0.5"
```

### Tarea 2: Evaluación (Eval)

Cruza un archivo de resultados generado en la T1 con los juicios humanos (qrels) para calcular la media de P@10, R@10, MAP@10, MAP@100, NDCG@10 y NDCG@100 de un conjunto de queries. Para el NDCG, se aplica estrictamente la fórmula de la Sección 8.4.3 de Croft et al.

Clase: Eval
```bash
Argumentos: <ruta_qrels.txt> <ruta_resultados.txt>
```
Ejemplo de ejecución:
```bash
mvn exec:java -Dexec.mainClass="es.udc.fi.irudc.pri.covid.Eval" -Dexec.args="qrels-covid.txt resultados_abstract_l05.txt"
```

    Qrels cargados. Topics con juicios: 50
    Resultados cargados. Topics respondidos: 50

    ================ RESULTADOS MEDIOS (50 topics) ================
    P@10      : 0,5720
    R@10      : 0,0137
    MAP@10    : 0,0107
    MAP@100   : 0,0575
    NDCG@10   : 0,4871
    NDCG@100  : 0,3841
    ===============================================================

### Tarea 3: Valores Óptimos (BestValues)

Automatiza la evaluación iterando distintos valores de Lambda (0.01 a 1.0) sobre los campos title, abstract y full_text para encontrar la mejor puntuación de MAP@100 y NDCG@100.

Clase: BestValues
```bash
Argumentos: <ruta_indice> <ruta_topics.xml> <ruta_qrels.txt>
```
Ejemplo de ejecución:
```bash
mvn exec:java -Dexec.mainClass="es.udc.fi.irudc.pri.covid.BestValues" -Dexec.args="./indices_covid/index_8_threads_store_true topics-rnd5.xml qrels-covid.txt"
```
    Resultados Óptimos para 50 Topics:
    Iniciando búsqueda de los mejores valores (MAP@100 y NDCG@100)...

    CAMPO: TITLE     
      Mejor MAP@100  : 0,0452 (obtenido con Lambda = 0,40)
      Mejor NDCG@100 : 0,3265 (obtenido con Lambda = 0,60)
    ---------------------------------------------------------
    CAMPO: ABSTRACT  
      Mejor MAP@100  : 0,0576 (obtenido con Lambda = 0,60)
      Mejor NDCG@100 : 0,3850 (obtenido con Lambda = 0,30)
    ---------------------------------------------------------
    CAMPO: FULL_TEXT 
      Mejor MAP@100  : 0,0520 (obtenido con Lambda = 0,80)
      Mejor NDCG@100 : 0,3638 (obtenido con Lambda = 0,70)
    ---------------------------------------------------------

### Tarea 4: Dificultad de Consultas (RankQueries)

Analiza y clasifica las consultas por orden de dificultad (de más fáciles a más difíciles) en base a la puntuación obtenida en una métrica concreta.

Clase: RankQueries
```bash
Argumentos: <ruta_qrels.txt> <ruta_resultados.txt> <metrica> <rango_queries>
```
Ejemplo de ejecución:
```bash
mvn exec:java -Dexec.mainClass="es.udc.fi.irudc.pri.covid.RankQueries" -Dexec.args="qrels-covid.txt resultados_abstract_l05.txt NDCG@100 1-50"
```

### Tarea 5: Matriz de Correlación (MetricCorrelation)

Calcula y genera una matriz de correlación Kendall Tau-b usando la librería Apache Commons Math para estudiar el grado de acuerdo en la clasificación de dificultad entre las 6 métricas estudiadas.

Clase: MetricCorrelation
```bash
Argumentos: <ruta_qrels.txt> <ruta_resultados.txt> <rango_queries>
```
Ejemplo de ejecución:
```bash
mvn exec:java -Dexec.mainClass="es.udc.fi.irudc.pri.covid.MetricCorrelation" -Dexec.args="qrels-covid.txt resultados_abstract_l05.txt 1-50"
```

    Matriz de Correlación Kendall Tau-b Obtenida:

    MATRIZ DE CORRELACIÓN KENDALL TAU-B (50 queries evaluadas)
    Rango: Valores entre -1 (Total desacuerdo) y 1 (Total acuerdo).

              | P@10      | R@10      | MAP@10    | MAP@100   | NDCG@10   | NDCG@100  |
    ------------------------------------------------------------------------------
    P@10      | 1.0000    | 0,5910    | 0,6969    | 0,6540    | 0,8148    | 0,6044    |
    R@10      | 0,5910    | 1.0000    | 0,8333    | 0,5602    | 0,5588    | 0,3152    |
    MAP@10    | 0,6969    | 0,8333    | 1.0000    | 0,5896    | 0,6928    | 0,4067    |
    MAP@100   | 0,6540    | 0,5602    | 0,5896    | 1.0000    | 0,6223    | 0,7029    |
    NDCG@10   | 0,8148    | 0,5588    | 0,6928    | 0,6223    | 1.0000    | 0,6092    |
    NDCG@100  | 0,6044    | 0,3152    | 0,4067    | 0,7029    | 0,6092    | 1.0000    |
    ------------------------------------------------------------------------------

---

Template for the assignment of the Information Retrieval course - University of A Coruña (UDC)

The template includes code examples for reading CSV and JSON files. The structure of the CSV and JSON files is similar to the assigment.

## Java Records

Records are a special kind of classes introduced in Java 14. They allow to define data aggregates (classes whose whole purpose is to only hold data) with much less code. Records classes are **immutable**, define sensible implementations for the `equals`, `hashCode` and `toString` methods, and a constructor with the same signature as the record header. A record declaration like:

```Java
record Rectangle(double length, double width) {}
```

Gives as a result a class similar to:

```Java
class Rectangle {
  private final double length;
  private final double width;

  public Rectangle(double length, double width) {
    this.length = length;
    this.width = width;
  }

  public double length() { return length; }
  public double width() { return width; }

  /* Implementation of equals() compares two record field by field instead of the
   * default comparison by object identity of the implementation in the base
   * Object class. implementation of hashCode() is sensible to this change
   */
  public boolean equals(Object other) { ... }
  public int hashCode() { ... }

  /* Implementation of toString() returns a representation that includes the
   * record name and the values of all the fields
   */
  public String toString() { ... }
}
```

More information: [Record Classes](https://docs.oracle.com/en/java/javase/17/language/records.html)

The example code makes use of this type of classes for easier definition of data classes to read the files

## Parsing CSV files

To parse CSV files the example code uses the [Jackson data format text][1] module for reading CSV files.

Each row in the CSV file is read into a record [`Movies`](src/main/java/es/udc/fi/irudc/pri/movies/Movie.java) with the fields we are interested from the CSV. The record definition uses some Java annotations defined by Jackson to instruct the library how to map the fields from the file to the attributes of the class. These annotations are:

- `@JsonIgnoreProperties(ignoreUnknown = true)`: this annotation tells Jackson to ignore fields in the source file not defined in the class. This contrasts with the default behavior of failing to parse the file in that case. In the example CSV there is a column `rating` that has no corresponding field in the `Movie` record. Without this annotation the parsing of the movies file would fail. This annotation applies to the whole class.
- `@JsonProperty("imdb_id")`: this annotation tells Jackson to map the field in the source file to the attribute that is annotated. In the sample code the parser will map the contents of the `imdb_id` column to the attribute `imdbId` in the record. This is useful when we want to keep some naming convention in the code that would be broken by the names of the fields in the file, such as this case. The use of this annotation is mandatory if the name of the field is not a valid identifier in Java (e.g. the name of the field is a reserved word in the language)

To parse a file we need to take a couple of steps:

- First we need to define the scheme of the file, i.e. the columns it contains and the order in which they appear. In the case of the example CSV, the file has a header row. We can instruct Jackson to use the first row as the schema for the file. We also tell Jackon to use the string `"; "` as the separator of the values of multi-valued fields (in the case of the example, the `cast` field). With this we can parse the values to a List object or an array (we get a `List<String>`  for the cast):

```Java
  CsvSchema schema = CsvSchema.emptySchema().withHeader().withArrayElementSeparator("; ");
```

- With the schema defined we need to create a reader object, that will do the actual parsing. We need to indicate the target class for the data and the schema of the source file:

```Java
  ObjectReader reader = new CsvMapper().readerFor(Movie.class).with(schema);
```

- The reader object provides several methods for reading the data. The template includes a utility method in the `ObjectReaderUtils` class for reading all the rows from a file to a List. This method can be used for the assignment:

```Java
  // The actual code in the example manages possible exceptions during the process
  List<Movie> movies = ObjectReaderUtils.readAllValues(moviesPath, reader);
```

More information about this Jackson module, its usage and links to the javadoc can be found at the [GitHub page][1] of the project.

## Parsing JSON files

Similar to the case of CSV files, to parse JSON files the example uses the [Jackson databind][2] library.

In this particular case the file to be read contains a single object (a movie script in this case). The structure of the data in the JSON includes nesting, with some fields of the root object including other objects. To represent this structure in Java several classes are needed. In particular the target for reading the root object is defined in the `MovieScript` record. This class has an attribute for a List of objects of type `Scene`. This corresponds to the structure of the source file, where the field `scenes` contains a JavaScript array of JavaScript objects. Each of this objects is mapped to the `Scene` class. Moreover, the objects for the scenes contain a field, `contents`, with an array of objects. This is mapped to a `List<SceneContent>`, where `SceneContent` is a third record with the structure of this data.

The class/record definitions that will hold the data once read can use the same annotation as in the CSV case: `@JsonIgnoreProperties` and `@JsonProperty`. The use cases of these annotations are the same.

Once we have defined the structure of the source file with our class/record definition(s) we can parse the contents of a file using a reader, created in similar fashion as when parsing CSV, but with the apropiarte class. In this case we don't need to define the schame of the file, the class structure is enough for the library. We need to create a reader object:

```Java
// In the sample code the object is stored in a static attribute so it can be reused
ObjectReader reader = JsonMapper.builder().findAndAddModules().build().readerFor(MovieScript.class);
```

This reader object is of the same type as the one in the CSV case, so it has the same methods. But they are different object, that have been created differently to read different data. As the file in the example contains a single object we can use the `readValue` method to read the file:

```Java
// Again, the code in the example handles exceptions in the process
MovieScript script = reader.readValue(scriptPath.toFile());
```

More information on the library, including links to the documentation, can be found at the [GitHub repository][2] page for the library.

[1]: https://github.com/FasterXML/jackson-dataformats-text/tree/master/csv
[2]: https://github.com/FasterXML/jackson-databind
