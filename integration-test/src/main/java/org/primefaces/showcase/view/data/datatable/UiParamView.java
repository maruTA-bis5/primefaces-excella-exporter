package org.primefaces.showcase.view.data.datatable;

import java.io.Serializable;
import java.util.Map;

import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Named;

@Named("dtUiParamView")
@RequestScoped
public class UiParamView implements Serializable {

    private final Map<String, String> messages = Map.of(
            "headerText", "Header Text",
            "footerText", "Footer Text",
            "headerFacet", "Header Facet",
            "footerFacet", "Footer Facet",
            "cell", "Cell Text",
            "padded", "  Padded Text  ");

    public Map<String, String> getMessages() {
        return messages;
    }
}
