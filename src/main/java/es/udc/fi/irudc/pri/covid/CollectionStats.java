package es.udc.fi.irudc.pri.covid;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.apache.lucene.index.DirectoryReader;
import org.apache.lucene.index.MultiTerms;
import org.apache.lucene.index.Terms;
import org.apache.lucene.index.TermsEnum;
import org.apache.lucene.store.Directory;
import org.apache.lucene.store.FSDirectory;
import org.apache.lucene.util.BytesRef;

public class CollectionStats {

    // Record auxiliar 
    public record TermCollectionStats(String term, int df, long ttf) {}

    public static void main(String[] args) {
        //  ruta del índice y el campo a analizar
        if (args.length < 2) {
            System.err.println("Uso: java es.udc.fi.irudc.pri.covid.CollectionStats <ruta_indice> <campo>");
            System.exit(1);
        }

        Path indexPath = Paths.get(args[0]);
        String field = args[1];

        try (Directory dir = FSDirectory.open(indexPath);
             DirectoryReader reader = DirectoryReader.open(dir)) {

            // Obtener todos los terminos de toda la colección para el campo especificado
            // MultiTerms se encarga de unificar los terminos si el índice tiene varios segmentos
            Terms terms = MultiTerms.getTerms(reader, field);
            if (terms == null) {
                System.out.println("El campo '" + field + "' no existe o no tiene términos indexados.");
                return;
            }

            System.out.println("Calculando estadísticas globales para el campo: '" + field + "' ...");

            TermsEnum termsEnum = terms.iterator();
            BytesRef text;
            List<TermCollectionStats> statsList = new ArrayList<>();

            long totalUniqueTerms = 0; // contar el tamaño del vocabulario

            // Variables para contar terminos con ocurrencias especificas
            long termsWithOneOccurrence = 0;
            long termsWithTwoOccurrences = 0;

            // recorrer el diccionario completo de Lucene para ese campo
            while ((text = termsEnum.next()) != null) {
                String termString = text.utf8ToString();
                
                // df: En cuántos documentos aparece
                int df = termsEnum.docFreq();
                
                // ttf: Cuántas veces aparece en total en toda la colección sumando todos los documentos
                long ttf = termsEnum.totalTermFreq();
                
                statsList.add(new TermCollectionStats(termString, df, ttf));
                totalUniqueTerms++;

                // Contar términos con ocurrencias específicas
                if (ttf == 1) {
                    termsWithOneOccurrence++;
                } else if (ttf == 2) {
                    termsWithTwoOccurrences++;
                }
            }

            // información general
            long sumTotalTermFreq = terms.getSumTotalTermFreq(); 
            
            System.out.println("==================================================");
            System.out.println("ESTADÍSTICAS GLOBALES DEL CAMPO: " + field.toUpperCase());
            System.out.println("Número de términos ÚNICOS (Vocabulario): " + totalUniqueTerms);
            System.out.println("Número TOTAL de ocurrencias sumadas: " + (sumTotalTermFreq == -1 ? "No disponible" : sumTotalTermFreq));
            System.out.println("Número de términos que ocurren 1 vez: " + termsWithOneOccurrence);
            System.out.printf("Proporción de términos que ocurren 1 vez: %.2f%%\n", (termsWithOneOccurrence * 100.0 / totalUniqueTerms));
            System.out.println("Número de términos que ocurren 2 veces: " + termsWithTwoOccurrences);
            System.out.printf("Proporción de términos que ocurren 2 veces: %.2f%%\n", (termsWithTwoOccurrences * 100.0 / totalUniqueTerms));
            System.out.println("==================================================\n");

            // Crear comparadores (en caso de empate, ordenamos alfabeticamente por el termino)
            Comparator<TermCollectionStats> byDf = Comparator.comparingInt(TermCollectionStats::df)
                                                             .thenComparing(TermCollectionStats::term);
                                                             
            Comparator<TermCollectionStats> byTtf = Comparator.comparingLong(TermCollectionStats::ttf)
                                                              .thenComparing(TermCollectionStats::term);

            // mostrar Top 10 segun las especificaciones del enunciado
            // Los MAS especificos son los que tienen el DF más bajo (aparecen en muy pocos documentos)
            printTop10("TOP 10 TÉRMINOS MÁS ESPECÍFICOS (menor DF):", statsList, byDf);

            // Los MENOS especificos son los que tienen el DF más alto (aparecen en casi todos los documentos
            printTop10("TOP 10 TÉRMINOS MENOS ESPECÍFICOS (mayor DF):", statsList, byDf.reversed());

            // Los que tienen MENOS ocurrencias en total
            printTop10("TOP 10 TÉRMINOS CON MENOS OCURRENCIAS (menor TTF):", statsList, byTtf);

            // Los que tienen MAS ocurrencias en total
            printTop10("TOP 10 TÉRMINOS CON MÁS OCURRENCIAS (mayor TTF):", statsList, byTtf.reversed());

        } catch (Exception e) {
            System.err.println("Error procesando estadísticas de colección: " + e.getMessage());
            e.printStackTrace();
        }
    }

    // Metodo auxiliar 
    private static void printTop10(String header, List<TermCollectionStats> list, Comparator<TermCollectionStats> comparator) {
        System.out.println(header);
        list.stream()
            .sorted(comparator)
            .limit(10)
            .forEach(t -> System.out.printf("Término: %-25s | DF: %7d | TTF: %7d\n", t.term(), t.df(), t.ttf()));
        System.out.println("--------------------------------------------------\n");
    }
}