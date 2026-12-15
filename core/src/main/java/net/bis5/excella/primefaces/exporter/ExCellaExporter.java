package net.bis5.excella.primefaces.exporter;

import java.io.IOException;
import java.io.OutputStream;
import java.net.MalformedURLException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import jakarta.el.MethodExpression;
import jakarta.el.ValueExpression;
import jakarta.faces.component.UIComponent;
import jakarta.faces.component.UIParameter;
import jakarta.faces.component.ValueHolder;
import jakarta.faces.context.FacesContext;
import jakarta.faces.convert.Converter;

import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddress;
import org.bbreak.excella.reports.exporter.ExcelExporter;
import org.bbreak.excella.reports.listener.ReportProcessAdaptor;
import org.bbreak.excella.reports.listener.ReportProcessListener;
import org.bbreak.excella.reports.model.ConvertConfiguration;
import org.bbreak.excella.reports.model.ReportBook;
import org.bbreak.excella.reports.model.ReportSheet;
import org.bbreak.excella.reports.processor.ReportProcessor;
import org.bbreak.excella.reports.tag.RowRepeatParamParser;
import org.primefaces.component.api.UIColumn;
import org.primefaces.component.api.UITable;
import org.primefaces.component.celleditor.CellEditor;
import org.primefaces.component.columngroup.ColumnGroup;
import org.primefaces.component.export.ExportConfiguration;
import org.primefaces.component.export.ExporterUtils;
import org.primefaces.component.link.Link;
import org.primefaces.util.ComponentUtils;
import org.primefaces.util.Constants;
import org.primefaces.util.LangUtils;

import net.bis5.excella.primefaces.exporter.component.ExportableComponent;
import net.bis5.excella.primefaces.exporter.convert.ExporterConverter;
import net.bis5.excella.primefaces.exporter.util.Mutable;
import net.bis5.excella.primefaces.exporter.util.UIComponentWithCompositeParent;

// internal
interface ExCellaExporter<T extends UITable<?>> {

    String COLUMN_GROUP_MERGED_AREAS_KEY = "HEADER_MERGED_AREAS_KEY";

    URL DEFAULT_TEMPLATE_URL = ExCellaExporter.class.getResource("/DefaultTemplate.xlsx");
    String DEFAULT_TEMPLATE_SHEET_NAME = "DATA";
    String DATA_CONTAINER_KEY = "DATA_CONTAINER_KEY";

    /**
     * @deprecated use each exporter's builder(). This method will be removed in 5.0.0.
     */
    @Deprecated(forRemoval = true)
    void setTemplatePath(Path templatePath);

    /**
     * @deprecated Use {@link ExCellaExporterOptions}. This method will be removed in 5.0.0.
     * @implNote Make this getter private in 5.0.0.
     */
    @Deprecated(forRemoval = true)
    Path getTemplatePath();
    /**
     * @deprecated use each exporter's builder(). This method will be removed in 5.0.0.
     */
    @Deprecated(forRemoval = true)
    void setTemplateUrl(URL templateUrl);
    /**
     * @deprecated Use {@link ExCellaExporterOptions}. This method will be removed in 5.0.0.
     * @implNote Make this getter private in 5.0.0.
     */
    @Deprecated(forRemoval = true)
    URL getTemplateUrl();

    private URL getTemplateFileUrl() throws MalformedURLException {
        if (getTemplatePath() != null) {
            return getTemplatePath().toUri().toURL();
        } else if (getTemplateUrl() != null) {
            return getTemplateUrl();
        }
        return DEFAULT_TEMPLATE_URL;
    }

    /**
     * @deprecated use each exporter's builder(). This method will be removed in 5.0.0.
     */
    @Deprecated(forRemoval = true)
    void setTemplateSheetName(String templateSheetName);
    void setTemplateType(TemplateType templateType);
    TemplateType getTemplateType();
    void addListener(ReportProcessListener listener);
    List<ReportProcessListener> getListeners();
    ReportBook getDocument();
    void setCurrentSheet(ReportSheet reportSheet);

    default void preExport(FacesContext context) throws IOException {
        addListener(new ReportProcessAdaptor() {
            @Override
            public void preBookParse(Workbook workbook, ReportBook reportBook) {
                if (workbook instanceof HSSFWorkbook) {
                    setTemplateType(TemplateType.XLS);
                } else {
                    setTemplateType(TemplateType.XLSX);
                }
            }
        });
    }

    default void postExport(FacesContext context) throws IOException {
        // TODO configを考慮する(何をする?)
        Path outputFile = processExport();

        try {
            getExporterOptions().forEachBeforeWriteResponseListener(l -> l.beforeWriteResponse(outputFile));
            writeResponse(outputFile);
        } finally {
            reset();
            Files.delete(outputFile);
        }
    }

    private Path processExport() throws IOException {
        ReportBook reportBook = getDocument();
        ReportProcessor processor = new ReportProcessor();
        getListeners().forEach(processor::addReportProcessListener);
        reportBook.setTemplateFileURL(getTemplateFileUrl());
        reportBook.setConfigurations(new ConvertConfiguration(ExcelExporter.FORMAT_TYPE));
        Path outputFile = Files.createTempFile(null, null);
        reportBook.setOutputFileName(outputFile.toString());
        try {
            processor.process(reportBook);
        } catch (Exception e) {
            throw new IllegalStateException("Unexpected exception", e); // XXX そもそもthrows Exception宣言しているのがおかしい
        } finally {
            Files.delete(outputFile);
        }
        // ExCellaが拡張子を付けるので注意
        return Paths.get(outputFile.toString() + getTemplateType().getSuffix());
    }

    private void writeResponse(Path outputFile) throws IOException {
        OutputStream out = os();
        Files.copy(outputFile, out); // どうせOutputStreamに吐き出すんだから一時ファイル経由したくない気持ちもありつつ
        out.flush();
    }

    OutputStream os();

    void reset();

    /**
     * @deprecated Use {@link ExCellaExporterOptions}. This method will be removed in 5.0.0.
     * @implNote Make this getter private in 5.0.0.
     */
    @Deprecated(forRemoval = true)
    String getTemplateSheetName();

    default void exportTable(FacesContext facesContext, T table, int index) throws IOException {
        // 一度の出力で複数のテーブルが対象となった場合、このメソッドは引数のtable, indexを変えて複数回呼ばれる。
        // このExporterでは1テーブルを1シートに出力する方針とする。
        String sheetName = getTemplateSheetName() != null ? getTemplateSheetName() : DEFAULT_TEMPLATE_SHEET_NAME;
        ReportSheet reportSheet = new ReportSheet(sheetName, sheetName + "_" + index);
        setCurrentSheet(reportSheet);
        Map<String, List<Object>> dataContainer = new LinkedHashMap<>();
        reportSheet.addParam(null, DATA_CONTAINER_KEY, dataContainer);

        List<String> columnHeader = new ArrayList<>();
        exportFacet(facesContext, table, ColumnType.HEADER, reportSheet, columnHeader);

        if (getExportConfiguration().isPageOnly()) {
            exportPageOnly(facesContext, table, getExportConfiguration());
        } else if (getExportConfiguration().isSelectionOnly()) {
            exportSelectionOnly(facesContext, table, getExportConfiguration());
        } else {
            exportAll(facesContext, table, getExportConfiguration());
        }

        List<String> columnFooter = new ArrayList<>();
        exportFacet(facesContext, table, ColumnType.FOOTER, reportSheet, columnFooter);

        reportSheet.removeParam(null, DATA_CONTAINER_KEY);

        setExportParameters(reportSheet, columnHeader, columnFooter, dataContainer);
    }

    default void exportPageOnly(FacesContext context, T table, ExportConfiguration config) {
        if (config.getOptions() instanceof ExCellaExporterOptions) {
            boolean throwExceptionWhenNoData = ((ExCellaExporterOptions)config.getOptions()).isThrowExceptionWhenNoData();
            if (throwExceptionWhenNoData && getPageRows(table) == 0) {
                throw new EmptyDataException();
            }
        }

        exportPageOnly(context, table);
    }

    int getPageRows(T table);

    void exportPageOnly(FacesContext context, T table);

    default void exportSelectionOnly(FacesContext context, T table, ExportConfiguration config) {
        if (config.getOptions() instanceof ExCellaExporterOptions) {
            boolean throwExceptionWhenNoData = ((ExCellaExporterOptions)config.getOptions()).isThrowExceptionWhenNoData();
            if (throwExceptionWhenNoData && isSelectionEmpty(table)) {
                throw new EmptyDataException();
            }
        }
        exportSelectionOnly(context, table);
    }

    boolean isSelectionEmpty(T table);

    void exportSelectionOnly(FacesContext context, T table);

    default void exportAll(FacesContext context, T table, ExportConfiguration config) {
        if (config.getOptions() instanceof ExCellaExporterOptions) {
            boolean throwExceptionWhenNoData = ((ExCellaExporterOptions)config.getOptions()).isThrowExceptionWhenNoData();
            if (throwExceptionWhenNoData && getTotalRows(table) == 0) {
                throw new EmptyDataException();
            }
        }
        exportAll(context, table);
    }

    int getTotalRows(T table);

    void exportAll(FacesContext context, T table);

    enum ColumnType {
        HEADER("header"),
        FOOTER("footer");

        private final String facet;

        ColumnType(String facet) {
            this.facet = facet;
        }

        String facet() {
            return facet;
        }

        @Override
        public String toString() {
            return facet();
        }
    }

    void exportFacet(FacesContext context, T table, ColumnType columnType, ReportSheet reportSheet, List<String> cellValues);

    void setExportParameters(ReportSheet reportSheet, List<String> columnHeader, List<String> columnFooter, Map<String, List<Object>> dataContainer);

    default String exportValue(FacesContext context, UIComponent component) {
        if (isComponentUIInstructions(component)) {
            return exportUIInstructionsValue(context, component, "");
        }
        return ExporterUtils.getComponentValue(context, component);
    }

    default boolean isComponentUIInstructions(UIComponent component) {
        // UIInstructions is not public class, so check by name
        return component.getClass().getSimpleName().equals("UIInstructions"); // NOSONAR
    }

    default String exportUIInstructionsValue(FacesContext context, UIComponent component, String value) {
        String text = renderUIInstructions(context, component);
        if (text == null) {
            String raw = value.isEmpty() ? ExporterUtils.getComponentValue(context, component) : value;
            text = evaluateUIInstructions(context, raw);
        }
        return normalizeLinesOrNull(text);
    }

    /**
     * Get the text of UIInstructions as it is, before {@link #normalizeLines(String)} is applied.
     * <p>
     * A Link joins the text of its children before normalizing, so that the whitespace between its children is not
     * lost. {@code exportLinkValue} collapses each whitespace run of the returned text with
     * {@link #collapseWhitespace(String)} before joining.
     *
     * @param context faces context
     * @param component UIInstructions
     * @return the rendered text, or the evaluated raw text on fallback (untrimmed, unlike {@code ExporterUtils.getComponentValue},
     *         so that the whitespace next to its siblings is kept), null if the evaluated value is null
     */
    private String captureUIInstructionsText(FacesContext context, UIComponent component) {
        String rendered = renderUIInstructions(context, component);
        return rendered != null ? rendered : evaluateUIInstructions(context, component.toString());
    }

    private String renderUIInstructions(FacesContext context, UIComponent component) {
        // Render the instructions instead of re-parsing the raw text: their EL expressions were bound to the
        // FaceletContext at view build time, so variables such as ui:param can be resolved only this way. (#50)
        try {
            return TextCapturingResponseWriter.capture(context, component);
        } catch (IOException | RuntimeException e) {
            // fall back to evaluating the raw text against the current EL context
            return null;
        }
    }

    private String evaluateUIInstructions(FacesContext context, String value) {
        ValueExpression ve = context.getApplication().getExpressionFactory().createValueExpression(context.getELContext(), value, Object.class);
        Object objValue = ve.getValue(context.getELContext());
        return objValue != null ? String.valueOf(objValue) : null;
    }

    /**
     * Remove invisible tags from UIInsutructions' evaluated value
     * @param value evaluated value
     * @return tag removed value
     * @deprecated no longer used by the exporter: the UIInstructions text is normalized by
     *             {@link #normalizeLines(String)}, which splits it at {@code <br/>}, so overriding this method has
     *             no effect. It will be removed in a future version.
     */
    @Deprecated(since = "4.3.2-jakarta", forRemoval = true)
    @SuppressWarnings("java:S1133")
    default String removeTags(String value) {
        return value.replaceAll("<[bB][rR] ?/>", "");
    }

    /**
     * Normalize UIInstructions' text like a browser shows it: split it into lines at {@code <br/>}, strip the
     * whitespace at the start and end of each line wherever it comes from (template or EL value), drop the lines
     * that are empty after that, and join the others with a single space. Characters up to a space are removed,
     * like {@link String#trim()}, so a no-break space is kept. Whitespace inside a line is kept.
     *
     * @param value rendered or evaluated text
     * @return the normalized text, empty if there is no visible line
     */
    static String normalizeLines(String value) {
        StringBuilder result = new StringBuilder();
        for (String line : value.split("<[bB][rR] ?/>", -1)) {
            String stripped = line.trim();
            if (!stripped.isEmpty()) {
                if (result.length() > 0) {
                    result.append(' ');
                }
                result.append(stripped);
            }
        }
        return result.toString();
    }

    private static String normalizeLinesOrNull(String value) {
        if (value == null) {
            return null;
        }
        String stripped = normalizeLines(value);
        return stripped.isEmpty() ? null : stripped;
    }

    default void addCellValue(FacesContext context, Map<String, List<Object>> dataContainer, T table, int colIndex,
            UIColumn column) {
        String columnKey = "data" + colIndex;

        Object exportValue;
        List<UIComponentWithCompositeParent> valueHoldingChildren = extractValueHoldingChildren(column);
        if (valueHoldingChildren.size() == 1) {
            exportValue = exportObjectValue(context, valueHoldingChildren.get(0));
        } else {
            exportValue = getColumnValue(context, table, column, valueHoldingChildren, true);
        }

        List<Object> values = dataContainer.computeIfAbsent(columnKey, ignore -> new ArrayList<>());
        values.add(exportValue);
    }

    private List<UIComponentWithCompositeParent> extractValueHoldingChildren(UIColumn column) {
        return column.getChildren().stream()
            .filter(UIComponent::isRendered)
            .flatMap(this::extractValueHoldingChildren)
            .collect(Collectors.toList());
    }

    private Stream<UIComponentWithCompositeParent> extractValueHoldingChildren(UIComponent parent) {
        if (UIComponent.isCompositeComponent(parent)) {
            return parent.getFacet(UIComponent.COMPOSITE_FACET_NAME).getChildren().stream()
                .flatMap(this::extractValueHoldingChildren)
                .map(c -> c.isInCompositeComponent() ? c : new UIComponentWithCompositeParent(c.getComponent(), parent));
        }
        if (parent instanceof Link || parent instanceof ValueHolder || isComponentUIInstructions(parent)) {
            return Stream.of(new UIComponentWithCompositeParent(parent));
        } else if (parent instanceof CellEditor) {
            return Stream.of(new UIComponentWithCompositeParent(parent.getFacet("output")));
        }
        return Stream.empty();
    }

    // clone of ExporterUtils#getColumnValue
    default String getColumnValue(FacesContext context, T table, UIColumn column, List<UIComponentWithCompositeParent> valueHoldingComponents, boolean joinComponents) {
        if (column.getExportValue() != null) {
            return column.getExportValue();
        }
        else if (column.getExportFunction() != null) {
            MethodExpression exportFunction = column.getExportFunction();
            return (String) exportFunction.invoke(context.getELContext(), new Object[]{column});
        }
        else if (LangUtils.isNotBlank(column.getField())) {
            String value = table.getConvertedFieldValue(context, column);
            return Objects.toString(value, Constants.EMPTY_STRING);
        }
        else {
            // modified: 1. extract composite component, 2. use exportObjectValue instead of TableExporter.getColumnValue
            List<Object> values = valueHoldingComponents.stream()
                .filter(UIComponentWithCompositeParent::isRendered)
                .map(c -> exportObjectValue(context, c))
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
            boolean collectAsString = joinComponents || values.size() > 1;
            if (collectAsString) {
                String joined = values.stream()
                        .limit(!joinComponents ? 1 : values.size())
                        .map(Object::toString)
                        .collect(Collectors.joining(Constants.SPACE));
                return joined.isEmpty() ? null : joined;
            }
            return Objects.toString(values.get(0));
        }
    }

    default Entry<String, List<Object>> normalizeValues(Entry<String, List<Object>> entry) {
        // excella-coreのPoiUtil#setCellValueが特定の型以外はnoopなので予め型変換しておく
        List<Object> rawValues = entry.getValue();
        List<Object> normalizedValues = rawValues.stream()
            .map(this::normalizeValue)
            .collect(Collectors.toList());
        return new AbstractMap.SimpleEntry<>(entry.getKey(), normalizedValues);
    }

    default Object normalizeValue(Object rawValue) {
        if (rawValue instanceof LocalDate) {
            LocalDate localDate = (LocalDate)rawValue;
            return Date.from(localDate.atStartOfDay(ZoneId.systemDefault()).toInstant());
        }
        if (rawValue instanceof LocalDateTime) {
            LocalDateTime localDateTime = (LocalDateTime)rawValue;
            return Date.from(localDateTime.atZone(ZoneId.systemDefault()).toInstant());
        }
        if (rawValue instanceof YearMonth) {
            YearMonth yearMonth = (YearMonth)rawValue;
            return Date.from(yearMonth.atDay(1).atStartOfDay(ZoneId.systemDefault()).toInstant());
        }
        if (rawValue instanceof LocalTime) {
            return normalizeTime((LocalTime)rawValue);
        }
        if (rawValue instanceof String && ValueType.timePattern.matcher((String)rawValue).matches()) {
            return normalizeTime((String)rawValue);
        }
        return rawValue;
    }

    // LocalTimeとtimePattern一致のStringはExcel時刻シリアル値(double)へ直接変換する。
    // Date/LocalDateTime経由の1900年うるう年バグとタイムゾーン依存を避け、時の桁あふれ時は元文字列を返す。
    private double normalizeTime(LocalTime timeValue) {
        return (timeValue.toSecondOfDay() + timeValue.getNano() / 1_000_000_000d) / 86_400d;
    }

    private Object normalizeTime(String timeValue) {
        try {
            String[] timeParts = timeValue.split(":");
            long hour = Long.parseLong(timeParts[0]);
            long minutes = Long.parseLong(timeParts[1]);
            return (hour * 60d + minutes) / 1440d;
        } catch (NumberFormatException e) {
            return timeValue;
        }
    }

    default String exportColumnByFunction(FacesContext context, UIColumn column) {
        MethodExpression exportFunction = column.getExportFunction();
        return (String) exportFunction.invoke(context.getELContext(), new Object[]{column});
    }

    default Object exportObjectValue(FacesContext context, UIComponentWithCompositeParent component) {
        if (component.isInCompositeComponent()) {
            component.getCompositeParent().pushComponentToEL(context, null);
            try {
                return exportObjectValue(context, component.getComponent());
            } finally {
                component.getCompositeParent().popComponentFromEL(context);
            }
        } else {
            return exportObjectValue(context, component.getComponent());
        }
    }

    default Object exportObjectValue(FacesContext context, UIComponent component) {
        if (!component.isRendered()) {
            return null;
        }
        if (component instanceof Link) {
            return exportLinkValue(context, (Link)component);
        } else if (component instanceof ValueHolder) {
            ValueHolder valueHolder = (ValueHolder)component;
            return getComponentValue(context, valueHolder);
        } else if (component instanceof CellEditor) {
            return exportObjectValue(context, component.getFacet("output"));
        }
        return exportValue(context, component);
    }

    private Object exportLinkValue(FacesContext context, Link link) {
        if (link.getValue() != null) {
            return link.getValue();
        }
        // values of the other children, and the texts of UIInstructions children (each run of whitespace in them,
        // including the one inside the values of their EL expressions, is collapsed to a single space like a
        // browser does; the whitespace at the ends of the lines is stripped once for the label, so that the
        // space next to a sibling component is kept)
        List<Object> values = new ArrayList<>();
        List<Object> all = new ArrayList<>();
        boolean visibleText = false;
        for (UIComponent child : link.getChildren()) {
            if (!(child instanceof UIParameter)) {
                visibleText |= collectLinkChild(context, child, values, all);
            }
        }
        return resolveLinkResult(values, all, visibleText);
    }

    private boolean collectLinkChild(FacesContext context, UIComponent child, List<Object> values, List<Object> all) {
        if (isComponentUIInstructions(child)) {
            String text = captureCollapsedLinkText(context, child);
            if (text == null) {
                return false;
            }
            all.add(text);
            return !normalizeLines(text).isEmpty();
        }
        Object value = exportObjectValue(context, child);
        if (value != null) {
            values.add(value);
            all.add(value);
        }
        return false;
    }

    private String captureCollapsedLinkText(FacesContext context, UIComponent child) {
        if (!child.isRendered()) {
            return null;
        }
        String text = captureUIInstructionsText(context, child);
        if (text == null || text.isEmpty()) {
            return null;
        }
        return collapseWhitespace(text);
    }

    private Object resolveLinkResult(List<Object> values, List<Object> all, boolean visibleText) {
        boolean hasText = all.size() > values.size();
        if (!hasText || (!visibleText && values.size() <= 1)) {
            // no instruction text, or only blank text around at most one value: return the value as is
            // (a single value keeps its type; several values without text are joined as before)
            if (values.isEmpty()) {
                return null;
            }
            return values.size() == 1 ? values.get(0) : joinValues(values);
        }
        // visible text, or several values: the texts (even blank ones) separate the values in the label
        return normalizeLinesOrNull(joinValues(all));
    }

    /**
     * Collapse each run of ASCII whitespace (space, tab, line feed, vertical tab, form feed, carriage return) to a
     * single space, like a browser shows the text of a UIInstructions child of a Link, including the values of its
     * EL expressions. A no-break space and other Unicode spaces are kept.
     *
     * @param text template text
     * @return the text with collapsed whitespace
     */
    static String collapseWhitespace(String text) {
        return text.replaceAll("[ \\t\\n\\x0B\\f\\r]+", " ");
    }

    private static String joinValues(List<Object> values) {
        return values.stream()
                .map(Object::toString)
                .collect(Collectors.joining());
    }

    @SuppressWarnings("unchecked")
    private Object getComponentValue(FacesContext context, ValueHolder valueHolder) {
        Object value = valueHolder.getValue();
        if (valueHolder instanceof ExportableComponent) {
            value = ((ExportableComponent)valueHolder).getExportValue();
        }
        if (value == null) {
            return null;
        }

        UIComponent component = (UIComponent)valueHolder;
        Converter<Object> converter = valueHolder.getConverter();
        if (converter == null) {
            Class<?> valueClass = value.getClass();
            converter = context.getApplication().createConverter(valueClass);
        }
        if (converter instanceof ExporterConverter){
            return converter.getAsString(context, component, value);
        }

        if (value instanceof Number) {
            String strValue = exportValue(context, component);
            if (strValue != null && strValue.endsWith("%")) {
                // percentage number output as string
                return strValue;
            }
        }
        if (value instanceof Number || value instanceof Date || value instanceof Calendar || value instanceof LocalDate || value instanceof LocalDateTime || value instanceof LocalTime || value instanceof YearMonth) {
            return value;
        }
        return value.toString();
    }

    /**
     * Returns specified column is exportable.
     * @param context current faces context
     * @param column the column
     * @return if column is exportable, returns {@code true}, otherwise {@code false}
     */
    default boolean isExportable(FacesContext context, UIColumn column) {
        boolean visibleOnly = getExportConfiguration().isVisibleOnly();
        return column.isExportable() && column.isRendered() && (!visibleOnly || column.isVisible());
    }

    ExportConfiguration getExportConfiguration();

    default ExCellaExporterOptions getExporterOptions() {
        return Objects.requireNonNullElse((ExCellaExporterOptions)getExportConfiguration().getOptions(), new ExCellaExporterOptions());
    }

    default String getFacetColumnText(FacesContext context, UIColumn column, ExCellaExporter.ColumnType columnType) {
        UIComponent facet = column.getFacet(columnType.facet());
        String text;
        if (columnType == ExCellaExporter.ColumnType.HEADER) {
            text = column.getExportHeaderValue() != null ? column.getExportHeaderValue() : column.getHeaderText();
        } else if (columnType == ExCellaExporter.ColumnType.FOOTER) {
            text = column.getExportFooterValue() != null ? column.getExportFooterValue() : column.getFooterText();
        } else {
            text = null;
        }

        if (text != null) {
            return (text);
        } else if (ComponentUtils.shouldRenderFacet(facet)) {
            return exportValue(context, facet);
        } else {
            return "";
        }
    }

    default String getContentType() {
        return "application/octet-stream";
    }

    default String getFileExtension() {
        // .xls is a legacy file type. so, we use .xlsx as default.
        return ".xlsx";
    }

    default void exportColumnGroup(FacesContext context, T table, ColumnGroup columnGroup, ExCellaExporter.ColumnType columnType, ReportSheet reportSheet, List<String> facetColumns) {
        context.getAttributes().put(Constants.HELPER_RENDERER, "columnGroup");

        @SuppressWarnings("unchecked")
        Set<CellRangeAddress> mergedAreas = nonNull((Set<CellRangeAddress>) reportSheet.getParam(null, COLUMN_GROUP_MERGED_AREAS_KEY + columnType), new HashSet<>());
        reportSheet.addParam(null, COLUMN_GROUP_MERGED_AREAS_KEY + columnType, mergedAreas);

        table.forEachColumnGroupRow(context, columnGroup, true, child -> {
            if (columnGroup.getChildren().size() > 1) {
                exportColumnGroupMultiRow(context, table, columnGroup, columnType, reportSheet, facetColumns);
            } else {
                exportFacetColumns(context, table, child, columnType, reportSheet, facetColumns);
            }
            return false;
        });

        context.getAttributes().remove(Constants.HELPER_RENDERER);
    }

    default void exportColumnGroupMultiRow(FacesContext context, T table, ColumnGroup columnGroup, ExCellaExporter.ColumnType columnType,
            ReportSheet reportSheet, List<String> facetColumns) {

        exportColumnGroupMultiRow(context, table, columnGroup, columnType, reportSheet, facetColumns, 0);
    }

    default void exportColumnGroupMultiRow(FacesContext context, T table, ColumnGroup columnGroup, ExCellaExporter.ColumnType columnType,
            ReportSheet reportSheet, List<String> facetColumns, int beginColIndex) {

        Map</*colindex*/Integer, List<String>> headerContents = new HashMap<>();
        Mutable<Integer> rowIndex = new Mutable<>(0);
        Set<CellRangeAddress> mergedAreas = new HashSet<>();
        reportSheet.addParam(null, COLUMN_GROUP_MERGED_AREAS_KEY + columnType, mergedAreas);

        table.forEachColumnGroupRow(context, columnGroup, true, row -> {
            Mutable<Integer> colIndex = new Mutable<>(beginColIndex);
            Mutable<Boolean> foundExportableColumn = new Mutable<>(false);
            table.forEachColumn(context, row, true, true, false, column -> {
                if (!isExportable(context, column)) {
                    return true;
                }
                foundExportableColumn.setValue(true);
                while (true) {
                    int currRowIndex = rowIndex.getValue();
                    int currColIndex = colIndex.getValue();
                    boolean overlapped = mergedAreas.stream()
                        .anyMatch(a -> a.isInRange(currRowIndex, currColIndex));
                    if (!overlapped) { break; }
                    colIndex.setValue(colIndex.getValue() + 1);
                }
                List<String> columnContents = headerContents.computeIfAbsent(colIndex.getValue(), c -> new ArrayList<>());
                columnContents.add(getFacetColumnText(context, column, columnType));
                if (column.getRowspan() > 1) {
                    mergedAreas.add(new CellRangeAddress(rowIndex.getValue(), rowIndex.getValue() + column.getRowspan() - 1, colIndex.getValue(), colIndex.getValue()));

                    IntStream.range(rowIndex.getValue() + 1, rowIndex.getValue() + column.getRowspan())
                        .forEach(i -> columnContents.add(null));
                }
                if (column.getColspan() > 1) {
                    mergedAreas.add(new CellRangeAddress(rowIndex.getValue(), rowIndex.getValue(), colIndex.getValue(), colIndex.getValue() + column.getColspan() -1));

                    IntStream.range(colIndex.getValue() + 1, colIndex.getValue() + column.getColspan())
                        .mapToObj(i -> headerContents.computeIfAbsent(i, c -> new ArrayList<>()))
                        .forEach(c -> c.add(null));
                    colIndex.setValue(colIndex.getValue() + column.getColspan() - 1);
                }
                colIndex.setValue(colIndex.getValue() + 1);
                return true;
            });
            if (foundExportableColumn.getValue().booleanValue()) {
                rowIndex.setValue(rowIndex.getValue() + 1);
            }
            return true;
        });
        String tagPrefix = columnType == ExCellaExporter.ColumnType.HEADER ? "header" : "footer";
        headerContents.entrySet().forEach(e -> reportSheet.addParam(RowRepeatParamParser.DEFAULT_TAG, tagPrefix + e.getKey(), e.getValue().toArray()));

        headerContents.keySet().stream()
            .map(i -> "$R[]{" + tagPrefix + i + "}")
            .collect(Collectors.toCollection(() -> facetColumns));
    }

    private void exportFacetColumns(FacesContext context, T table, UIComponent row, ExCellaExporter.ColumnType columnType, ReportSheet reportSheet, List<String> facetColumns) {
        @SuppressWarnings("unchecked")
        Set<CellRangeAddress> mergedAreas = nonNull((Set<CellRangeAddress>) reportSheet.getParam(null, COLUMN_GROUP_MERGED_AREAS_KEY + columnType), new HashSet<>());
        reportSheet.addParam(null, COLUMN_GROUP_MERGED_AREAS_KEY + columnType, mergedAreas);

        Mutable<Integer> colIndex = new Mutable<>(-1);

        table.forEachColumn(context, row, true, true, false, column -> {
            if (!isExportable(context, column)) {
                return true;
            }
            colIndex.setValue(colIndex.getValue() + 1);
            facetColumns.add(getFacetColumnText(context, column, columnType));
            if (column.getColspan() > 1) {
                int colsToMerge = column.getColspan() - 1;
                mergedAreas.add(new CellRangeAddress(0, 0, colIndex.getValue(), colIndex.getValue() + colsToMerge));
                colIndex.setValue(colIndex.getValue() + colsToMerge);
                IntStream.range(0, colsToMerge).forEach(i -> facetColumns.add(null));
            }
            return true;
        });
    }

    default <V> V nonNull(V obj, V defaultValue) {
        return obj != null ? obj : defaultValue;
    }

    default Map<String, List<Object>> getDataContainer(ReportSheet reportSheet) {
        @SuppressWarnings("unchecked")
        Map<String, List<Object>> dataContainer = (Map<String, List<Object>>) reportSheet.getParam(null, DATA_CONTAINER_KEY);
        if (dataContainer == null) {
            dataContainer = new HashMap<>();
            reportSheet.addParam(null, DATA_CONTAINER_KEY, dataContainer);
        }
        return dataContainer;
    }

}
