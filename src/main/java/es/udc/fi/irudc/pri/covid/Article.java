package es.udc.fi.irudc.pri.covid;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

//con esta clase mapeamos los campos del csv a objetos de java para trabajar cin ellos
@JsonIgnoreProperties(ignoreUnknown = true)
public record Article(
    @JsonProperty("cord_uid") String cordUid,
    String title,
    String authors,
    @JsonProperty("abstract") String abstractText,
    @JsonProperty("publish_time") String publishTime,
    String journal,
    String doi,
    String url,
    String license,
    // atributos para saber donde esta el texto completo
    String pdf_json_files,
    String pmc_json_files,
    @JsonProperty("who_covidence_id") String whoCovidenceId
) {}