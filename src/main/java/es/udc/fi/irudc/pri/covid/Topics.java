package es.udc.fi.irudc.pri.covid;

import java.util.List;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlElementWrapper;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record Topics(
        @JacksonXmlElementWrapper(useWrapping = false) 
        @JacksonXmlProperty(localName = "topic") 
        List<Topic> topics) {
    
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Topic(String number, String query, String question, String narrative) {}
}