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
import org.bbreak.excella.core.listener.PostSheetParseListener;
import org.bbreak.excella.core.listener.PreSheetParseListener;
import org.bbreak.excella.reports.exporter.ExcelExporter;
import org.bbreak.excella.reports.listener.PostBookParseListener;
import org.bbreak.excella.reports.listener.PreBookParseListener;
import org.bbreak.excella.reports.listener.ReportProcessListener;
import org.bbreak.excella.reports.model.ConvertConfiguration;
import org.bbreak.excella.reports.model.ReportBook;
import org.bbreak.excella.reports.model.ReportSheet;
import org.bbreak.excella.reports.processor.ReportProcessor;
import org.bbreak.excella.reports.tag.RowRepeatParamParser;
import org.jspecify.annotations.Nullable;
import org.primefaces.component.api.UIColumn;
import org.primefaces.component.api.UITable;
import org.primefaces.component.celleditor.CellEditor;
import org.primefaces.component.columngroup.ColumnGroup;
import org.primefaces.component.export.ColumnValue;
import org.primefaces.component.export.ExportConfiguration;
import org.primefaces.component.link.Link;
import org.primefaces.component.password.Password;
import org.primefaces.util.Constants;
import org.primefaces.util.FacetUtils;
import org.primefaces.util.LangUtils;

import net.bis5.excella.primefaces.exporter.component.ExportableComponent;
import net.bis5.excella.primefaces.exporter.convert.ExporterConverter;
import net.bis5.excella.primefaces.exporter.util.Mutable;
import net.bis5.excella.primefaces.exporter.util.UIComponentWithCompositeParent;

// internal
interface ExCellaExporter<T extends UITable<?>> {

    String COLUMN_GROUP_MERGED_AREAS_KEY = "HEADER_MERGED_AREAS_KEY";
    String CELL_EDITOR_OUTPUT_FACET = "output";

    URL DEFAULT_TEMPLATE_URL = Objects.requireNonNull(ExCellaExporter.class.getResource("/DefaultTemplate.xlsx"), "DefaultTemplate.xlsx is bundled in the artifact");
    String DEFAULT_TEMPLATE_SHEET_NAME = "DATA";
    String DATA_CONTAINER_KEY = "DATA_CONTAINER_KEY";

    private @Nullable Path getTemplatePath() {
        return getExporterOptions().getTemplatePath();
    }

    private @Nullable URL getTemplateUrl() {
        return getExporterOptions().getTemplateUrl();
    }

    private @Nullable String getTemplateSheetName() {
        return getExporterOptions().getTemplateSheetName();
    }

    private URL getTemplateFileUrl() throws MalformedURLException {
        Path templatePath = getTemplatePath();
        if (templatePath != null) {
            return templatePath.toUri().toURL();
        }
        URL templateUrl = getTemplateUrl();
        if (templateUrl != null) {
            return templateUrl;
        }
        return DEFAULT_TEMPLATE_URL;
    }

    void setTemplateType(TemplateType templateType);
    @Nullable TemplateType getTemplateType();
    default void addListener(ReportProcessListener listener) {
        addPreBookParseListener(listener);
        addPreSheetParseListener(listener);
        addPostSheetParseListener(listener);
        addPostBookParseListener(listener);
    }
    void addPreBookParseListener(PreBookParseListener listener);
    void addPreSheetParseListener(PreSheetParseListener listener);
    void addPostSheetParseListener(PostSheetParseListener listener);
    void addPostBookParseListener(PostBookParseListener listener);

    void applyListeners(ReportProcessor reportProcessor);
    ReportBook getDocument();
    void setCurrentSheet(ReportSheet reportSheet);

    default void preExport(FacesContext context) throws IOException {
        addPreBookParseListener((workbook, reportBook) -> detectTemplateType(workbook));
    }

    private void detectTemplateType(Workbook workbook) {
        if (workbook instanceof HSSFWorkbook) {
            setTemplateType(TemplateType.XLS);
        } else {
            setTemplateType(TemplateType.XLSX);
        }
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

    // NullAway: templateType is set by the preBookParse listener registered in preExport, which always runs before processExport.
    @SuppressWarnings("NullAway")
    private Path processExport() throws IOException {
        ReportBook reportBook = getDocument();
        ReportProcessor processor = new ReportProcessor();
        applyListeners(processor);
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

    default void exportTable(FacesContext facesContext, T table, int index) throws IOException {
        // 一度の出力で複数のテーブルが対象となった場合、このメソッドは引数のtable, indexを変えて複数回呼ばれる。
        // このExporterでは1テーブルを1シートに出力する方針とする。
        String templateSheetName = getTemplateSheetName();
        String sheetName = templateSheetName != null ? templateSheetName : DEFAULT_TEMPLATE_SHEET_NAME;
        ReportSheet reportSheet = new ReportSheet(sheetName, sheetName + "_" + index);
        setCurrentSheet(reportSheet);
        Map<String, List<@Nullable Object>> dataContainer = new LinkedHashMap<>();
        reportSheet.addParam(null, DATA_CONTAINER_KEY, dataContainer);

        ExportConfiguration config = getExportConfiguration();

        List<@Nullable Object> columnHeader = new ArrayList<>();
        if (config.isExportHeader()) {
            exportFacet(facesContext, table, ColumnType.HEADER, reportSheet, columnHeader);
        }

        if (config.isPageOnly()) {
            exportPageOnly(facesContext, table, config);
        } else if (config.isSelectionOnly()) {
            exportSelectionOnly(facesContext, table, config);
        } else {
            exportAll(facesContext, table, config);
        }

        List<@Nullable Object> columnFooter = new ArrayList<>();
        if (config.isExportFooter()) {
            exportFacet(facesContext, table, ColumnType.FOOTER, reportSheet, columnFooter);
        }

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

    void exportFacet(FacesContext context, T table, ColumnType columnType, ReportSheet reportSheet, List<@Nullable Object> cellValues);

    void setExportParameters(ReportSheet reportSheet, List<@Nullable Object> columnHeader, List<@Nullable Object> columnFooter, Map<String, List<@Nullable Object>> dataContainer);

    default @Nullable String exportValue(FacesContext context, UIComponent component) {
        if (isComponentUIInstructions(component)) {
            return exportUIInstructionsValue(context, component, "");
        }
        return getComponentValue(context, component);
    }

    default boolean isComponentUIInstructions(UIComponent component) {
        // UIInstructions is not public class, so check by name
        return component.getClass().getSimpleName().equals("UIInstructions"); // NOSONAR
    }

    // defined in TableExporter
    String getComponentValue(FacesContext context, UIComponent component);

    default @Nullable String exportUIInstructionsValue(FacesContext context, UIComponent component, String value) {
        String text = renderUIInstructions(context, component);
        if (text == null) {
            String raw = value.isEmpty() ? getComponentValue(context, component) : value;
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
     * @return the rendered text, or the evaluated raw text on fallback (untrimmed, unlike {@code getComponentValue},
     *         so that the whitespace next to its siblings is kept), null if the evaluated value is null
     */
    private @Nullable String captureUIInstructionsText(FacesContext context, UIComponent component) {
        String rendered = renderUIInstructions(context, component);
        return rendered != null ? rendered : evaluateUIInstructions(context, component.toString());
    }

    private @Nullable String renderUIInstructions(FacesContext context, UIComponent component) {
        // Render the instructions instead of re-parsing the raw text: their EL expressions were bound to the
        // FaceletContext at view build time, so variables such as ui:param can be resolved only this way. (#50)
        try {
            return TextCapturingResponseWriter.capture(context, component);
        } catch (IOException | RuntimeException e) {
            // fall back to evaluating the raw text against the current EL context
            return null;
        }
    }

    private @Nullable String evaluateUIInstructions(FacesContext context, String value) {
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
    @Deprecated(since = "16.0.1", forRemoval = true)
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

    private static @Nullable String normalizeLinesOrNull(@Nullable String value) {
        if (value == null) {
            return null;
        }
        String stripped = normalizeLines(value);
        return stripped.isEmpty() ? null : stripped;
    }

    default void addCellValue(FacesContext context, Map<String, List<@Nullable Object>> dataContainer, T table, int colIndex,
            UIColumn column) {
        String columnKey = "data" + colIndex;

        @Nullable Object exportValue;
        List<UIComponentWithCompositeParent> valueHoldingChildren = extractValueHoldingChildren(context, column);
        boolean containsPassword = !getExporterOptions().isExportPassword() && containsPasswordInColumn(column);
        if (containsPassword
                && (column.getExportValue() != null || column.getExportFunction() != null || LangUtils.isNotBlank(column.getField()))) {
            exportValue = getExCellaColumnValue(context, table, column, valueHoldingChildren, true).getValue();
        } else if (valueHoldingChildren.size() == 1) {
            exportValue = exportObjectValue(context, valueHoldingChildren.get(0));
        } else {
            exportValue = getExCellaColumnValue(context, table, column, valueHoldingChildren, true).getValue();
        }

        List<@Nullable Object> values = dataContainer.computeIfAbsent(columnKey, ignore -> new ArrayList<>());
        values.add(exportValue);
    }

    private List<UIComponentWithCompositeParent> extractValueHoldingChildren(FacesContext context, UIColumn column) {
        return column.getChildren().stream()
            .filter(UIComponent::isRendered)
            .flatMap(child -> extractValueHoldingChildren(context, child, false))
            .collect(Collectors.toList());
    }

    private Stream<UIComponentWithCompositeParent> extractValueHoldingChildren(FacesContext context, UIComponent parent,
            boolean traverseAllContainers) {
        if (UIComponent.isCompositeComponent(parent)) {
            return extractCompositeChildren(context, parent, traverseAllContainers);
        }
        if (parent instanceof Link || parent instanceof ValueHolder || isComponentUIInstructions(parent)) {
            return Stream.of(new UIComponentWithCompositeParent(parent));
        } else if (parent instanceof CellEditor) {
            return extractCellEditorOutput(parent);
        } else if (shouldTraversePasswordContainer(parent, traverseAllContainers)) {
            return extractPasswordContainerChildren(context, parent);
        }
        return Stream.empty();
    }

    private boolean shouldTraversePasswordContainer(UIComponent parent, boolean traverseAllContainers) {
        return !getExporterOptions().isExportPassword()
                && parent.isRendered()
                && (traverseAllContainers || containsPassword(parent));
    }

    private Stream<UIComponentWithCompositeParent> extractCompositeChildren(FacesContext context, UIComponent parent,
            boolean traverseAllContainers) {
        List<UIComponentWithCompositeParent> children;
        parent.pushComponentToEL(context, null);
        try {
            if (!parent.isRendered()) {
                return Stream.empty();
            }
            UIComponent compositeFacet = parent.getFacet(UIComponent.COMPOSITE_FACET_NAME);
            children = compositeFacet == null
                    ? new ArrayList<>()
                    : compositeFacet.getChildren().stream()
                            .flatMap(child -> extractValueHoldingChildren(context, child, traverseAllContainers))
                            .collect(Collectors.toList());
        } finally {
            parent.popComponentFromEL(context);
        }
        return children.stream()
                .map(child -> child.isInCompositeComponent()
                        ? child
                        : new UIComponentWithCompositeParent(child.getComponent(), parent));
    }

    private Stream<UIComponentWithCompositeParent> extractCellEditorOutput(UIComponent parent) {
        if (!getExporterOptions().isExportPassword() && !parent.isRendered()) {
            return Stream.empty();
        }
        UIComponent output = parent.getFacet(CELL_EDITOR_OUTPUT_FACET);
        return output == null ? Stream.empty() : Stream.of(new UIComponentWithCompositeParent(output));
    }

    private Stream<UIComponentWithCompositeParent> extractPasswordContainerChildren(FacesContext context,
            UIComponent parent) {
        return Stream.concat(
                parent.getFacets().values().stream()
                        .flatMap(child -> extractValueHoldingChildren(context, child, true)),
                parent.getChildren().stream()
                        .flatMap(child -> extractValueHoldingChildren(context, child, true)));
    }

    private boolean containsPasswordInColumn(UIColumn column) {
        for (UIComponent child : column.getChildren()) {
            if (containsPassword(child)) {
                return true;
            }
        }
        return false;
    }

    private boolean containsPassword(UIComponent component) {
        if (component instanceof Password) {
            return true;
        }
        if (component instanceof CellEditor) {
            UIComponent output = component.getFacet(CELL_EDITOR_OUTPUT_FACET);
            return output != null && containsPassword(output);
        }
        for (UIComponent facet : component.getFacets().values()) {
            if (containsPassword(facet)) {
                return true;
            }
        }
        for (UIComponent child : component.getChildren()) {
            if (containsPassword(child)) {
                return true;
            }
        }
        return false;
    }

    private boolean containsRenderedPassword(FacesContext context, UIComponent component) {
        if (!component.isRendered()) {
            return false;
        }
        if (component instanceof Password) {
            return true;
        }
        if (component instanceof CellEditor) {
            UIComponent output = component.getFacet(CELL_EDITOR_OUTPUT_FACET);
            return output != null && containsRenderedPassword(context, output);
        }
        if (UIComponent.isCompositeComponent(component)) {
            component.pushComponentToEL(context, null);
            try {
                return containsRenderedPasswordInComposite(context, component);
            } finally {
                component.popComponentFromEL(context);
            }
        }
        return containsRenderedPasswordInChildren(context, component, null);
    }

    private boolean containsRenderedPasswordInComposite(FacesContext context, UIComponent component) {
        UIComponent compositeFacet = component.getFacet(UIComponent.COMPOSITE_FACET_NAME);
        return (compositeFacet != null && containsRenderedPassword(context, compositeFacet))
                || containsRenderedPasswordInChildren(context, component, UIComponent.COMPOSITE_FACET_NAME);
    }

    private boolean containsRenderedPasswordInChildren(FacesContext context, UIComponent component, @Nullable String excludedFacet) {
        for (Map.Entry<String, UIComponent> facet : component.getFacets().entrySet()) {
            if (!Objects.equals(excludedFacet, facet.getKey())
                    && containsRenderedPassword(context, facet.getValue())) {
                return true;
            }
        }
        for (UIComponent child : component.getChildren()) {
            if (containsRenderedPassword(context, child)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Exports values from a component subtree containing Password components, replacing Password values
     * according to the configured exporter options. This default method can be overridden to customize
     * how Password-containing component subtrees are exported.
     *
     * @param context the current Faces context
     * @param component the component whose value-holding descendants are exported
     * @return the exported value, or {@code null} if the subtree has no exportable values
     */
    default @Nullable Object exportPasswordAwareComponentValue(FacesContext context, UIComponent component) {
        // TableExporter#getComponentValue recurses without calling exportValue, so container-wrapped
        // Password components need this separate path; unlike String-returning exportValue, Object
        // preserves the type of a single child value.
        List<Object> values = extractValueHoldingChildren(context, component, false)
                .map(child -> exportObjectValue(context, child))
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
        if (values.isEmpty()) {
            return null;
        }
        if (values.size() == 1) {
            return values.get(0);
        }
        return values.stream()
                .map(Object::toString)
                .collect(Collectors.joining(getExporterOptions().getColumnValueSeparator()));
    }

    default ColumnValue getExCellaColumnValue(FacesContext context, T table, UIColumn column, boolean joinComponents) {
        List<UIComponentWithCompositeParent> valueHoldingComponents = extractValueHoldingChildren(context, column);
        return getExCellaColumnValue(context, table, column, valueHoldingComponents, joinComponents);
    }

    // clone of TableExporter#getColumnValue
    default ColumnValue getExCellaColumnValue(FacesContext context, T table, UIColumn column, List<UIComponentWithCompositeParent> valueHoldingComponents, boolean joinComponents) {
        if (column.getExportValue() != null) {
            return ColumnValue.of(column.getExportValue());
        }
        else if (column.getExportFunction() != null) {
            MethodExpression exportFunction = column.getExportFunction();
            return ColumnValue.of(exportFunction.invoke(context.getELContext(), new Object[]{column}));
        }
        else if (LangUtils.isNotBlank(column.getField())) {
            if (!getExporterOptions().isExportPassword() && containsPasswordInColumn(column)) {
                if (containsRenderedPasswordInColumn(context, column)) {
                    return ColumnValue.of(getExporterOptions().getPasswordReplacement());
                }
                return getColumnValueFromComponents(context, valueHoldingComponents, joinComponents, true);
            }
            String value = table.getConvertedFieldValue(context, column);
            return ColumnValue.of(value);
        }
        else {
            // modified: 1. extract composite component, 2. use exportObjectValue instead of TableExporter.getColumnValue
            return getColumnValueFromComponents(context, valueHoldingComponents, joinComponents, false);
        }
    }

    private boolean containsRenderedPasswordInColumn(FacesContext context, UIColumn column) {
        for (UIComponent child : column.getChildren()) {
            if (containsRenderedPassword(context, child)) {
                return true;
            }
        }
        return false;
    }

    private ColumnValue getColumnValueFromComponents(FacesContext context,
            List<UIComponentWithCompositeParent> valueHoldingComponents, boolean joinComponents, boolean blankWhenEmpty) {
        List<Object> values = valueHoldingComponents.stream()
                .map(component -> exportObjectValue(context, component))
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
        if (blankWhenEmpty && values.isEmpty()) {
            return ColumnValue.of(null);
        }
        boolean collectAsString = joinComponents || values.size() > 1;
        if (collectAsString) {
            String joined = values.stream()
                    .limit(!joinComponents ? 1 : values.size())
                    .map(Object::toString)
                    .collect(Collectors.joining(getExporterOptions().getColumnValueSeparator()));
            return joined.isEmpty() ? ColumnValue.of(null) : ColumnValue.of(joined);
        }
        return ColumnValue.of(values.get(0));
    }

    default Entry<String, List<@Nullable Object>> normalizeValues(Entry<String, List<@Nullable Object>> entry) {
        // excella-coreのPoiUtil#setCellValueが特定の型以外はnoopなので予め型変換しておく
        List<@Nullable Object> rawValues = entry.getValue();
        List<@Nullable Object> normalizedValues = rawValues.stream()
            .<@Nullable Object>map(this::normalizeValue)
            .collect(Collectors.<@Nullable Object>toList());
        return new AbstractMap.SimpleEntry<>(entry.getKey(), normalizedValues);
    }

    default @Nullable Object normalizeValue(@Nullable Object rawValue) {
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

    default @Nullable String exportColumnByFunction(FacesContext context, UIColumn column) {
        MethodExpression exportFunction = column.getExportFunction();
        return (String) exportFunction.invoke(context.getELContext(), new Object[]{column});
    }

    default @Nullable Object exportObjectValue(FacesContext context, UIComponentWithCompositeParent component) {
        UIComponent compositeParent = component.getCompositeParent();
        if (compositeParent != null) {
            compositeParent.pushComponentToEL(context, null);
            try {
                if (!compositeParent.isRendered()) {
                    return null;
                }
                return exportObjectValue(context, component.getComponent());
            } finally {
                compositeParent.popComponentFromEL(context);
            }
        } else {
            return exportObjectValue(context, component.getComponent());
        }
    }

    default @Nullable Object exportObjectValue(FacesContext context, UIComponent component) {
        if (!component.isRendered()) {
            return null;
        }
        if (!getExporterOptions().isExportPassword() && component instanceof Password) {
            return getExporterOptions().getPasswordReplacement();
        }
        if (component instanceof Link) {
            return exportLinkValue(context, (Link)component);
        } else if (component instanceof ValueHolder) {
            ValueHolder valueHolder = (ValueHolder)component;
            return getComponentValue(context, valueHolder);
        } else if (component instanceof CellEditor) {
            UIComponent output = component.getFacet(CELL_EDITOR_OUTPUT_FACET);
            return output == null ? null : exportObjectValue(context, output);
        }
        if (!getExporterOptions().isExportPassword() && containsPassword(component)) {
            return exportPasswordAwareComponentValue(context, component);
        }
        return exportValue(context, component);
    }

    private @Nullable Object exportLinkValue(FacesContext context, Link link) {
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

    private @Nullable String captureCollapsedLinkText(FacesContext context, UIComponent child) {
        if (!child.isRendered()) {
            return null;
        }
        String text = captureUIInstructionsText(context, child);
        if (text == null || text.isEmpty()) {
            return null;
        }
        return collapseWhitespace(text);
    }

    private @Nullable Object resolveLinkResult(List<Object> values, List<Object> all, boolean visibleText) {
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
    private @Nullable Object getComponentValue(FacesContext context, ValueHolder valueHolder) {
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
            @Nullable String strValue = exportValue(context, component);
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
        Object options = getExportConfiguration().getOptions();
        return options instanceof ExCellaExporterOptions
                ? (ExCellaExporterOptions) options
                : new ExCellaExporterOptions();
    }

    default @Nullable Object getFacetColumnValue(FacesContext context, UIColumn column, ExCellaExporter.ColumnType columnType) {
        UIComponent facet = column.getFacet(columnType.facet());
        @Nullable Object value;
        if (columnType == ExCellaExporter.ColumnType.HEADER) {
            value = column.getExportHeaderValue() != null ? column.getExportHeaderValue() : column.getHeaderText();
        } else if (columnType == ExCellaExporter.ColumnType.FOOTER) {
            value = column.getExportFooterValue() != null ? column.getExportFooterValue() : column.getFooterText();
        } else {
            value = null;
        }

        if (value != null) {
            return (value);
        } else if (FacetUtils.shouldRenderFacet(facet)) {
            if (!getExporterOptions().isExportPassword() && containsPassword(facet)) {
                return exportPasswordAwareComponentValue(context, facet);
            }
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

    default void exportColumnGroup(FacesContext context, T table, ColumnGroup columnGroup, ExCellaExporter.ColumnType columnType, ReportSheet reportSheet, List<@Nullable Object> facetColumns) {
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
            ReportSheet reportSheet, List<@Nullable Object> facetColumns) {

        exportColumnGroupMultiRow(context, table, columnGroup, columnType, reportSheet, facetColumns, 0);
    }

    default void exportColumnGroupMultiRow(FacesContext context, T table, ColumnGroup columnGroup, ExCellaExporter.ColumnType columnType,
            ReportSheet reportSheet, List<@Nullable Object> facetColumns, int beginColIndex) {

        Map</*colindex*/Integer, List<@Nullable Object>> headerContents = new HashMap<>();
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
                List<@Nullable Object> columnContents = headerContents.computeIfAbsent(colIndex.getValue(), c -> new ArrayList<>());
                columnContents.add(getFacetColumnValue(context, column, columnType));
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

    private void exportFacetColumns(FacesContext context, T table, UIComponent row, ExCellaExporter.ColumnType columnType, ReportSheet reportSheet, List<@Nullable Object> facetColumns) {
        @SuppressWarnings("unchecked")
        Set<CellRangeAddress> mergedAreas = nonNull((Set<CellRangeAddress>) reportSheet.getParam(null, COLUMN_GROUP_MERGED_AREAS_KEY + columnType), new HashSet<>());
        reportSheet.addParam(null, COLUMN_GROUP_MERGED_AREAS_KEY + columnType, mergedAreas);

        Mutable<Integer> colIndex = new Mutable<>(-1);

        table.forEachColumn(context, row, true, true, false, column -> {
            if (!isExportable(context, column)) {
                return true;
            }
            colIndex.setValue(colIndex.getValue() + 1);
            facetColumns.add(getFacetColumnValue(context, column, columnType));
            if (column.getColspan() > 1) {
                int colsToMerge = column.getColspan() - 1;
                mergedAreas.add(new CellRangeAddress(0, 0, colIndex.getValue(), colIndex.getValue() + colsToMerge));
                colIndex.setValue(colIndex.getValue() + colsToMerge);
                IntStream.range(0, colsToMerge).forEach(i -> facetColumns.add(null));
            }
            return true;
        });
    }

    default <V extends @Nullable Object> V nonNull(@Nullable V obj, V defaultValue) {
        return obj != null ? obj : defaultValue;
    }

    default Map<String, List<@Nullable Object>> getDataContainer(ReportSheet reportSheet) {
        @SuppressWarnings("unchecked")
        Map<String, List<@Nullable Object>> dataContainer = (Map<String, List<@Nullable Object>>) reportSheet.getParam(null, DATA_CONTAINER_KEY);
        if (dataContainer == null) {
            dataContainer = new HashMap<>();
            reportSheet.addParam(null, DATA_CONTAINER_KEY, dataContainer);
        }
        return dataContainer;
    }

}
