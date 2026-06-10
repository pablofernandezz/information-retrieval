Fernández Martí, Pablo

# CORD-19 Information Retrieval Engine

[![Java Version](https://img.shields.io/badge/java-17%20%2F%2021-oracle.svg)](https://www.oracle.com/java/)
[![Lucene Version](https://img.shields.io/badge/lucene-9.8.0-blue.svg)](https://lucene.apache.org/)

Este repositorio contiene un motor de búsqueda y evaluación científica altamente optimizado, desarrollado en Java y basado en **Apache Lucene (9.8.0)**. El sistema está diseñado para indexar, explorar y evaluar de forma automatizada grandes volúmenes de literatura científica utilizando el dataset **CORD-19 (COVID-19 Open Research Dataset)** y siguiendo los estándares internacionales de la conferencia **TREC-COVID**.

---

## 🚀 Características Principales

* **Indexación Concurrente Multihilo:** Arquitectura de indexación distribuida en múltiples hilos de ejecución con gestión de prioridades de formato (preferencia de archivos PMC JSON sobre estructuras PDF JSON).
* **Modelo de Lenguaje Jelinek-Mercer:** Implementación y optimización del modelo de recuperación de información basado en suavizado logarítmico (Smoothing Parameter $\lambda$).
* **Pipeline de Evaluación Científica:** Cálculo automatizado en memoria de métricas clave de la industria: Precision al corte $k$ ($P@k$), Recall ($R@k$), Mean Average Precision ($MAP$) y Normalized Discounted Cumulative Gain ($NDCG$), implementando la fórmula estricta de la sección 8.4.3 de *Croft et al*.
* **Análisis Estadístico y Correlación:** Módulo integrado para clasificar la dificultad intrínseca de las consultas y generación de matrices de correlación no paramétrica mediante el coeficiente **Kendall Tau-b** para evaluar el grado de acuerdo entre métricas.
* **Diseño Arquitectónico Modular:** Separación de responsabilidades mediante componentes especializados de carga de datos (`DataLoader`) y computación matemática (`Metrics`), respetando el principio DRY (*Don't Repeat Yourself*).

---

## 🛠️ Tecnologías y Librerías Utilizadas

* **Lenguaje:** Java 17 / 21 (Uso de *Java Records* para inmutabilidad y estructuras de datos limpias).
* **Core de Recuperación:** Apache Lucene 9.8.0 (Core, QueryParser, Analysis).
* **Procesamiento de Datos:** Jackson Suite (`jackson-databind`, `jackson-dataformat-xml`, `jackson-dataformat-csv`) para el parseo eficiente de estructuras XML de topics y registros masivos de metadatos.
* **Cómputo Estadístico:** Apache Commons Math 3.6.1 (Módulos de correlación estadística).
* **Gestión de Proyecto:** Maven.

---

## 📦 Configuración del Entorno y Dataset

Para ejecutar este proyecto, necesitas disponer localmente de la colección de datos **TREC-COVID Complete** (versión del 16 de julio de 2020), la cual incluye:
1. El archivo maestro `metadata.csv`.
2. La carpeta `document_parses` con los archivos estructurados JSON de texto completo (PMC y PDF).
3. El archivo XML de consultas oficiales: `topics-rnd5.xml`.
4. El archivo de juicios de relevancia humanos: `qrels-covid_d5_j0.5-5.txt`.

*Nota: Por motivos de almacenamiento y licencias, estos ficheros de datos e índices generados están configurados en el `.gitignore` y deben suministrarse externamente mediante argumentos por línea de comandos.*

---

## 💻 Compilación y Guía de Uso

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

# Evaluación de Sistemas de Recuperación (TREC)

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
