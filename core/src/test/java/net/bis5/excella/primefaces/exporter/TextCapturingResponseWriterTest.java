package net.bis5.excella.primefaces.exporter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.IOException;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import jakarta.faces.application.Application;
import jakarta.faces.application.FacesMessage;
import jakarta.faces.component.UIComponent;
import jakarta.faces.component.UIViewRoot;
import jakarta.faces.context.ExternalContext;
import jakarta.faces.context.FacesContext;
import jakarta.faces.context.ResponseStream;
import jakarta.faces.context.ResponseWriter;
import jakarta.faces.render.RenderKit;

import org.junit.jupiter.api.Test;

class TextCapturingResponseWriterTest {

    private final TextCapturingResponseWriter writer = new TextCapturingResponseWriter();

    private String captured() {
        return writer.text();
    }

    @Test
    void textIsConcatenatedWithoutChange() {
        writer.writeText("\n  a ", null);
        writer.writeText(" b ", null);
        writer.writeText(new char[] {'x', 'y', 'z'}, 1, 2);
        writer.write("<c>".toCharArray(), 0, 3);

        assertEquals("\n  a  b yz<c>", captured());
    }

    @Test
    void nullValueWritesNothing() {
        writer.writeText(null, null);

        assertEquals("", captured());
    }

    @Test
    void brElementIsRecordedAsLineBreak() {
        writer.writeText("a", null);
        writer.startElement("br", null);
        writer.endElement("br");
        writer.startElement("BR", null);
        writer.endElement("BR");
        writer.writeText("b", null);

        assertEquals("a<br/><br/>b", captured());
    }

    @Test
    void otherElementsAttributesAndCommentsAreIgnored() {
        writer.startDocument();
        writer.startElement("span", null);
        writer.writeAttribute("title", "t", null);
        writer.writeURIAttribute("href", "h", null);
        writer.writeText("x", null);
        writer.endElement("span");
        writer.writeComment(" c ");
        writer.endDocument();

        assertEquals("x", captured());
    }

    @Test
    void captureEncodesComponentWithoutMutatingOriginalResponseWriter() throws IOException {
        FacesContext context = new MinimalFacesContext();
        // Extends UIComponent directly because jakartaee-web-api's UIComponentBase references Mojarra internals absent at test runtime.
        @SuppressWarnings("NullAway")
        UIComponent component = new UIComponent() {
            @Override
            public String getFamily() {
                return "test";
            }

            @Override
            public void encodeBegin(FacesContext ctx) throws IOException {
                ResponseWriter w = ctx.getResponseWriter();
                w.writeText("Hello", null);
                w.startElement("br", this);
                w.endElement("br");
                w.writeComment("ignored");
                w.startElement("span", this);
                w.writeText("World", null);
                w.endElement("span");
            }

            @Override
            public void encodeEnd(FacesContext ctx) throws IOException {
                // no-op: invoked by TextCapturingResponseWriter#capture
            }

            @Override public Map<String, Object> getAttributes() { return Collections.emptyMap(); }
            @Override public String getClientId(FacesContext ctx) { return null; }
            @Override public String getId() { return null; }
            @Override public void setId(String id) { throw new UnsupportedOperationException(); }
            @Override public UIComponent getParent() { return null; }
            @Override public void setParent(UIComponent parent) { throw new UnsupportedOperationException(); }
            @Override public boolean isRendered() { return true; }
            @Override public void setRendered(boolean rendered) { throw new UnsupportedOperationException(); }
            @Override public String getRendererType() { return null; }
            @Override public void setRendererType(String rendererType) { throw new UnsupportedOperationException(); }
            @Override public boolean getRendersChildren() { return false; }
            @Override public List<UIComponent> getChildren() { return Collections.emptyList(); }
            @Override public int getChildCount() { return 0; }
            @Override public UIComponent findComponent(String expr) { return null; }
            @Override public Map<String, UIComponent> getFacets() { return Collections.emptyMap(); }
            @Override public UIComponent getFacet(String name) { return null; }
            @Override public Iterator<UIComponent> getFacetsAndChildren() { return Collections.emptyIterator(); }
            @Override public void broadcast(jakarta.faces.event.FacesEvent event) { throw new UnsupportedOperationException(); }
            @Override public void decode(FacesContext ctx) { throw new UnsupportedOperationException(); }
            @Override public void encodeChildren(FacesContext ctx) { throw new UnsupportedOperationException(); }
            @Override public void queueEvent(jakarta.faces.event.FacesEvent event) { throw new UnsupportedOperationException(); }
            @Override public void processRestoreState(FacesContext ctx, Object state) { throw new UnsupportedOperationException(); }
            @Override public void processDecodes(FacesContext ctx) { throw new UnsupportedOperationException(); }
            @Override public void processValidators(FacesContext ctx) { throw new UnsupportedOperationException(); }
            @Override public void processUpdates(FacesContext ctx) { throw new UnsupportedOperationException(); }
            @Override public Object processSaveState(FacesContext ctx) { return null; }
            @Override protected void addFacesListener(jakarta.faces.event.FacesListener listener) { throw new UnsupportedOperationException(); }
            @Override protected jakarta.faces.event.FacesListener[] getFacesListeners(Class clazz) { return new jakarta.faces.event.FacesListener[0]; }
            @Override protected void removeFacesListener(jakarta.faces.event.FacesListener listener) { throw new UnsupportedOperationException(); }
            @Override public boolean isTransient() { return false; }
            @Override public void setTransient(boolean newTransientValue) { throw new UnsupportedOperationException(); }
            @Override public Object saveState(FacesContext ctx) { return null; }
            @Override public void restoreState(FacesContext ctx, Object state) { throw new UnsupportedOperationException(); }
            @Override protected FacesContext getFacesContext() { return null; }
            @Override protected jakarta.faces.render.Renderer getRenderer(FacesContext ctx) { return null; }
            @Override @SuppressWarnings("deprecation") public jakarta.faces.el.ValueBinding getValueBinding(String name) { return null; }
            @Override @SuppressWarnings("deprecation") public void setValueBinding(String name, jakarta.faces.el.ValueBinding binding) { throw new UnsupportedOperationException(); }
        };

        assertEquals("Hello<br/>World", TextCapturingResponseWriter.capture(context, component));
        assertNull(context.getResponseWriter());
    }

    // NullAway: test stub returning nulls for unused FacesContext methods.
    @SuppressWarnings("NullAway")
    private static final class MinimalFacesContext extends FacesContext {
        @Override public Application getApplication() { return null; }
        @Override public Iterator<String> getClientIdsWithMessages() { return Collections.emptyIterator(); }
        @Override public ExternalContext getExternalContext() { return null; }
        @Override public FacesMessage.Severity getMaximumSeverity() { return null; }
        @Override public Iterator<FacesMessage> getMessages() { return Collections.emptyIterator(); }
        @Override public Iterator<FacesMessage> getMessages(String clientId) { return Collections.emptyIterator(); }
        @Override public RenderKit getRenderKit() { return null; }
        @Override public boolean getRenderResponse() { return false; }
        @Override public boolean getResponseComplete() { return false; }
        @Override public ResponseStream getResponseStream() { return null; }
        @Override public void setResponseStream(ResponseStream responseStream) { throw new UnsupportedOperationException(); }
        @Override public ResponseWriter getResponseWriter() { return null; }
        @Override public void setResponseWriter(ResponseWriter responseWriter) { throw new UnsupportedOperationException(); }
        @Override public UIViewRoot getViewRoot() { return null; }
        @Override public void setViewRoot(UIViewRoot root) { throw new UnsupportedOperationException(); }
        @Override public void addMessage(String clientId, FacesMessage message) { throw new UnsupportedOperationException(); }
        @Override public void release() { throw new UnsupportedOperationException(); }
        @Override public void renderResponse() { throw new UnsupportedOperationException(); }
        @Override public void responseComplete() { throw new UnsupportedOperationException(); }
    }
}
