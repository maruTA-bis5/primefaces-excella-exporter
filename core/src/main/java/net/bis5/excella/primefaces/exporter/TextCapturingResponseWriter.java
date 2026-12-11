package net.bis5.excella.primefaces.exporter;

import java.io.IOException;
import java.io.Writer;

import jakarta.faces.component.UIComponent;
import jakarta.faces.context.FacesContext;
import jakarta.faces.context.FacesContextWrapper;
import jakarta.faces.context.ResponseWriter;

import org.jspecify.annotations.Nullable;

/**
 * {@link ResponseWriter} that keeps only the text written by a component, without escaping and without markup.
 *
 * <p>
 * Used to obtain the text of Facelets' {@code UIInstructions}. Their EL expressions were bound to the
 * {@code FaceletContext} when the view was built, so rendering them is the only implementation-independent way
 * to resolve variables that exist only at build time, such as {@code ui:param}.
 * </p>
 * <p>
 * The written text is simply concatenated. Elements and comments write nothing, except {@code br}, which is
 * recorded as the text {@code <br/>}. The rendered text is then split into lines at it, each line is stripped, and
 * the lines are joined with a space (see {@code ExCellaExporter#normalizeLines}), because a browser does not show
 * whitespace at the start or end of a line, whether it comes from the template or from an EL value.
 * </p>
 */
class TextCapturingResponseWriter extends ResponseWriter {

    private final StringBuilder text = new StringBuilder();

    /**
     * Encode the component and return the text it wrote.
     *
     * @param context current faces context
     * @param component component to encode
     * @return the text written by the component, with {@code <br/>} for each {@code br} element
     * @throws IOException if encoding fails
     */
    static String capture(FacesContext context, UIComponent component) throws IOException {
        try (TextCapturingResponseWriter writer = new TextCapturingResponseWriter()) {
            // Do not replace the writer of the real FacesContext: it cannot be reset to null afterwards.
            FacesContext capturingContext = new FacesContextWrapper(context) {
                @Override
                public ResponseWriter getResponseWriter() {
                    return writer;
                }
            };
            component.encodeBegin(capturingContext);
            component.encodeEnd(capturingContext);
            return writer.text();
        }
    }

    /** Returns the text written so far. */
    String text() {
        return text.toString();
    }

    @Override
    public String getContentType() {
        return "text/plain";
    }

    @Override
    public String getCharacterEncoding() {
        return "UTF-8";
    }

    @Override
    public void flush() {
        // nothing to flush
    }

    @Override
    public void startDocument() {
        // markup is not exported
    }

    @Override
    public void endDocument() {
        // markup is not exported
    }

    @Override
    public void startElement(String name, @Nullable UIComponent component) {
        if ("br".equalsIgnoreCase(name)) {
            // a line break: the text is split into lines at it
            text.append("<br/>");
        }
    }

    @Override
    public void endElement(String name) {
        // markup is not exported
    }

    @Override
    public void writeAttribute(String name, @Nullable Object value, @Nullable String property) {
        // markup is not exported
    }

    @Override
    public void writeURIAttribute(String name, @Nullable Object value, @Nullable String property) {
        // markup is not exported
    }

    @Override
    public void writeComment(@Nullable Object comment) {
        // markup is not exported
    }

    @Override
    public void writeText(@Nullable Object value, @Nullable String property) {
        if (value != null) {
            text.append(value.toString());
        }
    }

    @Override
    public void writeText(char[] chars, int off, int len) {
        text.append(chars, off, len);
    }

    @Override
    public ResponseWriter cloneWithWriter(Writer writer) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void write(char[] cbuf, int off, int len) {
        text.append(cbuf, off, len);
    }

    @Override
    public void close() {
        // nothing to close
    }
}
