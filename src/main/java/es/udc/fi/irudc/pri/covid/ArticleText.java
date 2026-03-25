package es.udc.fi.irudc.pri.covid;

import java.util.List;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

//solo extrae el campo text del json de los articulos, el resto lo ignora
@JsonIgnoreProperties(ignoreUnknown = true)
public record ArticleText(List<BodySection> body_text) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record BodySection(String text) {}
}