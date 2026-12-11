package net.bis5.excella.primefaces.exporter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.time.LocalTime;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import jakarta.el.ELContext;
import jakarta.el.ExpressionFactory;
import jakarta.el.MethodExpression;
import jakarta.el.ValueExpression;
import jakarta.faces.application.Application;
import jakarta.faces.application.ApplicationWrapper;
import jakarta.faces.application.FacesMessage;
import jakarta.faces.component.UIComponent;
import jakarta.faces.component.UIViewRoot;
import jakarta.faces.context.ExternalContext;
import jakarta.faces.context.FacesContext;
import jakarta.faces.context.ResponseStream;
import jakarta.faces.context.ResponseWriter;
import jakarta.faces.render.RenderKit;

import org.junit.jupiter.api.Test;

class ExCellaExporterTest {

    private final DataTableExcellaExporter exporter = new DataTableExcellaExporter();

    @Test
    void normalizesTimeStringsToExcelFractions() {
        assertEquals(Double.valueOf(0), exporter.normalizeValue("0:00"));
        assertEquals(Double.valueOf(1439d / 1440), exporter.normalizeValue("23:59"));
        assertEquals(Double.valueOf(1), exporter.normalizeValue("24:00"));
        assertEquals(Double.valueOf(1441d / 1440), exporter.normalizeValue("24:01"));
        assertEquals(Double.valueOf(1500d / 24), exporter.normalizeValue("1500:00"));
    }

    @Test
    void preservesInvalidOrUnrepresentableTimeStrings() {
        String invalidMinutes = "25:99";
        String tooLargeHour = "99999999999999999999:00";

        assertEquals(invalidMinutes, exporter.normalizeValue(invalidMinutes));
        assertEquals(tooLargeHour, exporter.normalizeValue(tooLargeHour));
    }

    @Test
    void normalizesLocalTimeAndPreservesNull() {
        LocalTime time = LocalTime.of(23, 59, 30, 123_000_000);

        assertEquals(Double.valueOf(time.toNanoOfDay() / 86_400_000_000_000d), exporter.normalizeValue(time));
        assertNull(exporter.normalizeValue(null));
    }

    @Test
    void stripsWhitespaceAroundEachLine() {
        assertEquals("Text", ExCellaExporter.normalizeLines("\n    Text\n    "));
        assertEquals("Padded Text", ExCellaExporter.normalizeLines("  Padded Text  "));
        assertEquals("a b", ExCellaExporter.normalizeLines("a <br/>\n   b"));
        assertEquals("a b", ExCellaExporter.normalizeLines("a<br/>b"));
        assertEquals("a b", ExCellaExporter.normalizeLines("a<br/><br/>b"));
        assertEquals("a", ExCellaExporter.normalizeLines("<br/>a<br />"));
        assertEquals("a b", ExCellaExporter.normalizeLines(" a <BR/>  b "));
    }

    @Test
    void keepsWhitespaceInsideLine() {
        assertEquals("a   b", ExCellaExporter.normalizeLines("  a   b  "));
    }

    @Test
    void keepsNoBreakSpaceAtTheEnds() {
        assertEquals("\u00a0a\u00a0", ExCellaExporter.normalizeLines(" \u00a0a\u00a0 "));
    }

    @Test
    void whitespaceOnlyGivesEmpty() {
        assertEquals("", ExCellaExporter.normalizeLines("\n   \t"));
        assertEquals("", ExCellaExporter.normalizeLines(" <br/> <br /> "));
    }

    @Test
    void collapsesWhitespaceRuns() {
        assertEquals(" (details) ", ExCellaExporter.collapseWhitespace("\n    (details)\r\n  "));
        assertEquals("a b c", ExCellaExporter.collapseWhitespace("a\t\t b\u000B\fc"));
    }

    @Test
    void collapseKeepsNoBreakSpaceAndSingleSpaces() {
        assertEquals("a b\u00a0\u00a0c", ExCellaExporter.collapseWhitespace("a b\u00a0\u00a0c"));
        assertEquals(" World", ExCellaExporter.collapseWhitespace(" World"));
    }

    @Test
    void collapseWorksWithNormalizeLines() {
        assertEquals("a b", ExCellaExporter.normalizeLines(ExCellaExporter.collapseWhitespace("a\n <br/>\n b")));
        assertEquals("a\u00a0 b", ExCellaExporter.normalizeLines(ExCellaExporter.collapseWhitespace("a\u00a0 \n b")));
    }

    @Test
    void exportValueRendersLiteralAndElUiInstructionsWithoutCallingGetComponentValue() {
        boolean[] getComponentValueCalled = {false};
        DataTableExcellaExporter trackingExporter = new DataTableExcellaExporter() {
            @Override
            public String getComponentValue(FacesContext context, UIComponent component) {
                getComponentValueCalled[0] = true;
                return component.toString().trim();
            }
        };
        FacesContext context = new StubFacesContext(Map.of());

        UIInstructions literal = UIInstructions.rendering("<!-- comment -->  Padded Text  <br/>  Next  ", w -> {
            w.writeComment(" comment ");
            w.writeText("  Padded Text  ", null);
            w.startElement("br", null);
            w.endElement("br");
            w.writeText("  Next  ", null);
        });
        assertEquals("Padded Text Next", trackingExporter.exportValue(context, literal));

        UIInstructions withEl = UIInstructions.rendering("#{messages.padded}", w -> w.writeText("  Padded Text  ", null));
        assertEquals("Padded Text", trackingExporter.exportValue(context, withEl));

        UIInstructions blank = UIInstructions.rendering(" \n\t ", w -> w.writeText(" \n\t ", null));
        assertNull(trackingExporter.exportValue(context, blank));

        assertFalse(getComponentValueCalled[0]);

        UIComponent nonUiInstructions = new StubUIComponent() {
            @Override
            public String toString() {
                return "plain";
            }
        };
        assertEquals("plain", trackingExporter.exportValue(context, nonUiInstructions));
        assertTrue(getComponentValueCalled[0]);
    }

    @Test
    void exportValueFallsBackToEvaluateWhenUiInstructionsRenderingFails() {
        DataTableExcellaExporter fallbackExporter = new DataTableExcellaExporter() {
            @Override
            public String getComponentValue(FacesContext context, UIComponent component) {
                return component.toString().trim();
            }
        };
        FacesContext context = new StubFacesContext(Map.of("#{msg}", "  Hello  <br/>  World  "));

        UIInstructions failing = UIInstructions.failing("  #{msg}  ", new IOException("render failed"));
        assertEquals("Hello World", fallbackExporter.exportValue(context, failing));

        UIInstructions failingRuntime = UIInstructions.failing("  #{missing}  ", new IllegalStateException("boom"));
        assertNull(fallbackExporter.exportValue(context, failingRuntime));

        assertEquals("explicit", fallbackExporter.exportUIInstructionsValue(
                new StubFacesContext(Map.of("  explicit  ", "  explicit  ")),
                failing,
                "  explicit  "));
    }

    @FunctionalInterface
    private interface WriterAction {
        void write(ResponseWriter writer) throws IOException;
    }

    // Named UIInstructions so ExCellaExporter#isComponentUIInstructions recognizes it.
    private static final class UIInstructions extends StubUIComponent {
        private final String raw;
        private final WriterAction action;

        private UIInstructions(String raw, WriterAction action) {
            this.raw = raw;
            this.action = action;
        }

        static UIInstructions rendering(String raw, WriterAction action) {
            return new UIInstructions(raw, action);
        }

        static UIInstructions failing(String raw, IOException failure) {
            return new UIInstructions(raw, w -> {
                throw failure;
            });
        }

        static UIInstructions failing(String raw, RuntimeException failure) {
            return new UIInstructions(raw, w -> {
                throw failure;
            });
        }

        @Override
        public void encodeBegin(FacesContext context) throws IOException {
            action.write(context.getResponseWriter());
        }

        @Override
        public String toString() {
            return raw;
        }
    }

    // Extends UIComponent directly because jakartaee-web-api's UIComponentBase references Mojarra internals absent at test runtime.
    // NullAway: stub returning nulls/defaults for unused UIComponent methods.
    @SuppressWarnings("NullAway")
    private static class StubUIComponent extends UIComponent {
        @Override public String getFamily() { return "test"; }
        @Override public void encodeBegin(FacesContext context) throws IOException { throw new UnsupportedOperationException(); }
        @Override public void encodeEnd(FacesContext context) throws IOException {
            // no-op: invoked by TextCapturingResponseWriter.capture
        }
        @Override public Map<String, Object> getAttributes() { return Collections.emptyMap(); }
        @Override public String getClientId(FacesContext context) { return null; }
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
        @Override public void decode(FacesContext context) { throw new UnsupportedOperationException(); }
        @Override public void encodeChildren(FacesContext context) { throw new UnsupportedOperationException(); }
        @Override public void queueEvent(jakarta.faces.event.FacesEvent event) { throw new UnsupportedOperationException(); }
        @Override public void processRestoreState(FacesContext context, Object state) { throw new UnsupportedOperationException(); }
        @Override public void processDecodes(FacesContext context) { throw new UnsupportedOperationException(); }
        @Override public void processValidators(FacesContext context) { throw new UnsupportedOperationException(); }
        @Override public void processUpdates(FacesContext context) { throw new UnsupportedOperationException(); }
        @Override public Object processSaveState(FacesContext context) { return null; }
        @Override protected void addFacesListener(jakarta.faces.event.FacesListener listener) { throw new UnsupportedOperationException(); }
        @Override protected jakarta.faces.event.FacesListener[] getFacesListeners(Class clazz) { return new jakarta.faces.event.FacesListener[0]; }
        @Override protected void removeFacesListener(jakarta.faces.event.FacesListener listener) { throw new UnsupportedOperationException(); }
        @Override public boolean isTransient() { return false; }
        @Override public void setTransient(boolean newTransientValue) { throw new UnsupportedOperationException(); }
        @Override public Object saveState(FacesContext context) { return null; }
        @Override public void restoreState(FacesContext context, Object state) { throw new UnsupportedOperationException(); }
        @Override protected FacesContext getFacesContext() { return null; }
        @Override protected jakarta.faces.render.Renderer getRenderer(FacesContext context) { return null; }
        @Override @SuppressWarnings("deprecation") public jakarta.faces.el.ValueBinding getValueBinding(String name) { return null; }
        @Override @SuppressWarnings("deprecation") public void setValueBinding(String name, jakarta.faces.el.ValueBinding binding) { throw new UnsupportedOperationException(); }
    }

    // NullAway: test stub returning nulls for unused FacesContext methods.
    @SuppressWarnings("NullAway")
    private static final class StubFacesContext extends FacesContext {
        private final Application application;
        private final ELContext elContext = new ELContext() {
            @Override
            public jakarta.el.ELResolver getELResolver() {
                return null;
            }

            @Override
            public jakarta.el.FunctionMapper getFunctionMapper() {
                return null;
            }

            @Override
            public jakarta.el.VariableMapper getVariableMapper() {
                return null;
            }
        };

        StubFacesContext(Map<String, Object> expressions) {
            ExpressionFactory factory = new StubExpressionFactory(expressions);
            this.application = new ApplicationWrapper(null) {
                @Override
                public ExpressionFactory getExpressionFactory() {
                    return factory;
                }

                @Override
                public jakarta.faces.convert.Converter<?> createConverter(Class<?> targetClass) {
                    return null;
                }
            };
        }

        @Override
        public Application getApplication() {
            return application;
        }

        @Override
        public ELContext getELContext() {
            return elContext;
        }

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

    // NullAway: test stub returning nulls for unused ExpressionFactory methods.
    @SuppressWarnings("NullAway")
    private static final class StubExpressionFactory extends ExpressionFactory {
        private final Map<String, Object> expressions;

        StubExpressionFactory(Map<String, Object> expressions) {
            this.expressions = expressions;
        }

        @Override
        public ValueExpression createValueExpression(ELContext context, String expression, Class<?> expectedType) {
            return new ValueExpression() {
                @Override public Object getValue(ELContext ctx) { return expressions.get(expression); }
                @Override public void setValue(ELContext ctx, Object value) { throw new UnsupportedOperationException(); }
                @Override public boolean isReadOnly(ELContext ctx) { return true; }
                @Override public Class<?> getType(ELContext ctx) { return Object.class; }
                @Override public Class<?> getExpectedType() { return expectedType; }
                @Override public String getExpressionString() { return expression; }
                @Override public boolean equals(Object obj) { return this == obj; }
                @Override public int hashCode() { return System.identityHashCode(this); }
                @Override public boolean isLiteralText() { return false; }
            };
        }

        @Override
        public ValueExpression createValueExpression(Object instance, Class<?> expectedType) { return null; }
        @Override
        public MethodExpression createMethodExpression(ELContext context, String expression, Class<?> expectedReturnType, Class<?>[] expectedParamTypes) { return null; }
        @Override
        public Object coerceToType(Object obj, Class<?> targetType) { return obj; }
    }
}
