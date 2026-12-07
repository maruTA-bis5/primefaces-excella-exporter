package net.bis5.excella.primefaces.exporter;

import java.io.IOException;
import java.io.OutputStream;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import jakarta.faces.component.UIComponent;
import jakarta.faces.context.FacesContext;

import org.bbreak.excella.core.listener.PostSheetParseListener;
import org.bbreak.excella.core.listener.PreSheetParseListener;
import org.bbreak.excella.reports.listener.PostBookParseListener;
import org.bbreak.excella.reports.listener.PreBookParseListener;
import org.bbreak.excella.reports.listener.ReportProcessListener;
import org.bbreak.excella.reports.model.ReportBook;
import org.bbreak.excella.reports.model.ReportSheet;
import org.bbreak.excella.reports.processor.ReportProcessor;
import org.bbreak.excella.reports.tag.ColRepeatParamParser;
import org.bbreak.excella.reports.tag.RowRepeatParamParser;
import org.jspecify.annotations.Nullable;
import org.primefaces.component.api.DynamicColumn;
import org.primefaces.component.api.UIColumn;
import org.primefaces.component.api.UITable;
import org.primefaces.component.columngroup.ColumnGroup;
import org.primefaces.component.datatable.DataTable;
import org.primefaces.component.datatable.export.DataTableExporter;
import org.primefaces.component.export.ColumnValue;
import org.primefaces.component.export.ExportConfiguration;
import org.primefaces.component.export.Exporter;

/**
 * ExCella Reportsを用いてDataTableのデータを出力する{@link Exporter}実装
 */
public class DataTableExcellaExporter extends DataTableExporter<ReportBook, ExCellaExporterOptions> implements ExCellaExporter<DataTable> {

    private static final String DEFAULT_DATA_COLUMNS_TAG = "dataColumns";

    private static final String DEFAULT_HEADERS_TAG = "headers";

    private static final String DEFAULT_FOOTERS_TAG = "footers";

    private @Nullable TemplateType templateType;

    private final ListenerHolder listenerHolder = new ListenerHolder();

    private @Nullable ReportSheet currentSheet;

    public DataTableExcellaExporter() {
        super(new ExCellaExporterOptions(), ALL_FACETS, true);
    }

    @Override
    public void setTemplateType(TemplateType templateType) {
        this.templateType = templateType;
    }

    @Override
    public @Nullable TemplateType getTemplateType() {
        return templateType;
    }

    @Override
    public void addListener(ReportProcessListener listener) {
        ExCellaExporter.super.addListener(listener);
        listenerHolder.addReportProcessListener(listener);
    }

    /**
     * Returns a read-only view of the listeners registered through {@link #addListener(ReportProcessListener)},
     * including the per-sheet style listeners registered by this exporter.
     *
     * @return a read-only, live view of the registered listeners
     * @deprecated Listeners are now managed per processing phase and this method is scheduled for removal.
     *             Register listeners with {@link #addListener(ReportProcessListener)} or the phase-specific
     *             {@code add*ParseListener} methods instead. Note that the returned list cannot be modified
     *             ({@link UnsupportedOperationException} is thrown); unlike earlier versions, adding to it
     *             does not register a listener.
     */
    @Deprecated(since = "16.0.1", forRemoval = true)
    @SuppressWarnings("java:S1133")
    public List<ReportProcessListener> getListeners() {
        return listenerHolder.getReportProcessListeners();
    }

    @Override
    public void addPreBookParseListener(PreBookParseListener listener) {
        listenerHolder.addPreBookParseListener(listener);
    }

    @Override
    public void addPreSheetParseListener(PreSheetParseListener listener) {
        listenerHolder.addPreSheetParseListener(listener);
    }

    @Override
    public void addPostSheetParseListener(PostSheetParseListener listener) {
        listenerHolder.addPostSheetParseListener(listener);
    }

    @Override
    public void addPostBookParseListener(PostBookParseListener listener) {
        listenerHolder.addPostBookParseListener(listener);
    }

    @Override
    public void applyListeners(ReportProcessor reportProcessor) {
        listenerHolder.applyListeners(reportProcessor);
    }

    @Override
    public ReportBook getDocument() {
        return document;
    }

    @Override
    public void setCurrentSheet(ReportSheet reportSheet) {
        this.currentSheet = reportSheet;
    }

    @Override
    public void preExport(FacesContext context) throws IOException {
        super.preExport(context);
        ExCellaExporter.super.preExport(context);
    }

    @Override
    public void postExport(FacesContext context) throws IOException {
        super.postExport(context);
        ExCellaExporter.super.postExport(context);
    }

    @Override
    public OutputStream os() { // change visivility
        return super.os();
    }

    @Override
    public ColumnValue getColumnValue(FacesContext context, @SuppressWarnings("rawtypes") UITable table, UIColumn column, boolean joinComponents) {
        return getExCellaColumnValue(context, (DataTable)table, column, joinComponents);
    }

    @Override
    // NullAway: currentSheet is set by exportTable before cells are exported.
    @SuppressWarnings("NullAway")
    protected void exportCellValue(FacesContext context, DataTable table, UIColumn col, ColumnValue value, int index) {
        Map<String, List<@Nullable Object>> dataContainer = getDataContainer(currentSheet);
        addCellValue(context, dataContainer, table, index, col);
    }

    private @Nullable String getDataColumnsTag() {
        return getExporterOptions().getDataColumnsTag();
    }

    private @Nullable String getHeadersTag() {
        return getExporterOptions().getHeadersTag();
    }

    private @Nullable String getFootersTag() {
        return getExporterOptions().getFootersTag();
    }

    @Override
    public void exportTable(FacesContext facesContext, DataTable table, int index) throws IOException {
        ExCellaExporter.super.exportTable(facesContext, table, index);
    }

    @Override
    public void exportSelectionOnly(FacesContext facesContext, DataTable table) {
        super.exportSelectionOnly(facesContext, table);
    }

    @Override
    public boolean isSelectionEmpty(DataTable table) {
        return table.getSelectedRowKeys().isEmpty();
    }

    @Override
    public void exportPageOnly(FacesContext context, DataTable table) {
        super.exportPageOnly(context, table);
    }

    @Override
    public int getPageRows(DataTable table) {
        return table.getRowsToRender();
    }

    @Override
    public void exportAll(FacesContext context, DataTable table) {
        super.exportAll(context, table);
    }

    @Override
    public int getTotalRows(DataTable table) {
        return table.getRowCount();
    }

    private String dataTag() {
        String dataColumnsTag = getDataColumnsTag();
        return dataColumnsTag != null ? dataColumnsTag : DEFAULT_DATA_COLUMNS_TAG;
    }

    @Override
    public void setExportParameters(ReportSheet reportSheet, List<@Nullable Object> columnHeader, List<@Nullable Object> columnFooter, Map<String, List<@Nullable Object>> dataContainer) {
        Object[] columnDataParams = dataContainer.keySet().stream().map(k -> "$R[]{" + k + "}").toArray();
        reportSheet.addParam(ColRepeatParamParser.DEFAULT_TAG, dataTag(), columnDataParams);

        dataContainer.entrySet()
            .stream()
            .map(this::normalizeValues)
            .forEach(e -> reportSheet.addParam(RowRepeatParamParser.DEFAULT_TAG, e.getKey(), e.getValue().toArray()));

        String headersTag = getHeadersTag();
        String headersTagName = headersTag != null ? headersTag : DEFAULT_HEADERS_TAG;
        String footersTag = getFootersTag();
        String footersTagName = footersTag != null ? footersTag : DEFAULT_FOOTERS_TAG;
        reportSheet.addParam(ColRepeatParamParser.DEFAULT_TAG, headersTagName, columnHeader.toArray());
        reportSheet.addParam(ColRepeatParamParser.DEFAULT_TAG, footersTagName, columnFooter.toArray());

        final int columnSize = columnHeader.size();

        getDocument().addReportSheet(reportSheet);

        addListener(new StyleUpdateListener(reportSheet, dataContainer, dataTag(), headersTagName, footersTagName,
                columnSize, columnDataParams, getExporterOptions()));

    }

    @Override
    public void exportFacet(FacesContext context, DataTable table, ExCellaExporter.ColumnType columnType, ReportSheet reportSheet, List<@Nullable Object> facetColumns) {

        ColumnGroup group = table.getColumnGroup(columnType.facet());
        if (group != null && group.isRendered()) {
            exportColumnGroup(context, table, group, columnType, reportSheet, facetColumns);
            return;
        }
        if (table.getFrozenColumns() > 0) {
            ColumnGroup frozenGroup = table.getColumnGroup(columnType == ExCellaExporter.ColumnType.HEADER ? "frozenHeader" : "frozenFooter");
            ColumnGroup scrollableGroup = table.getColumnGroup(columnType == ExCellaExporter.ColumnType.HEADER ? "scrollableHeader" : "scrollableFooter");
            if (frozenGroup != null && scrollableGroup != null && frozenGroup.isRendered() && scrollableGroup.isRendered()) {
                exportFrozenScrollableGroup(context, table, columnType, frozenGroup, scrollableGroup, reportSheet, facetColumns);
                return;
            }
        }

        for (UIColumn column : getExportableColumns(table)) {
            if (column instanceof DynamicColumn) {
                ((DynamicColumn)column).applyStatelessModel();
            }
            if (!isExportable(context, column)) {
                continue;
            }
            facetColumns.add(getFacetColumnValue(context, column, columnType));
        }
        boolean allEmpty = facetColumns.stream() //
            .filter(c -> !Objects.isNull(c)) //
            .allMatch(c -> !(c instanceof String) || ((String)c).isEmpty());
        if (allEmpty) {
            facetColumns.clear();
        }
    }

    private void exportFrozenScrollableGroup(FacesContext context, DataTable table, ExCellaExporter.ColumnType columnType,
            ColumnGroup frozenGroup, ColumnGroup scrollableGroup, ReportSheet reportSheet, List<@Nullable Object> facetColumns) {

        for (UIComponent child : frozenGroup.getChildren()) {
            if (child instanceof org.primefaces.component.row.Row) {
                if (frozenGroup.getChildren().size() > 1) {
                    exportColumnGroupMultiRow(context, table, frozenGroup, columnType, reportSheet, facetColumns);
                    break;
                } else {
                    exportColumnGroup(context, table, frozenGroup, columnType, reportSheet, facetColumns);
                }
            } else if (child instanceof UIColumn) {
                exportColumnGroup(context, table, frozenGroup, columnType, reportSheet, facetColumns);
            } else {
                // ignore
            }
        }

        int frozenColumns = facetColumns.size();

        for (UIComponent child : scrollableGroup.getChildren()) {
            if (child instanceof org.primefaces.component.row.Row) {
                if (scrollableGroup.getChildren().size() > 1) {
                    exportColumnGroupMultiRow(context, table, scrollableGroup, columnType, reportSheet, facetColumns, frozenColumns);
                    break;
                } else {
                    exportColumnGroup(context, table, scrollableGroup, columnType, reportSheet, facetColumns);
                }
            } else if (child instanceof UIColumn) {
                exportColumnGroup(context, table, scrollableGroup, columnType, reportSheet, facetColumns);
            } else {
                // ignore
            }
        }
    }

    @Override
    public void reset() {
        listenerHolder.clear();
    }

    @Override
    public String getContentType() {
        return ExCellaExporter.super.getContentType();
    }

    @Override
    public String getFileExtension() {
        return ExCellaExporter.super.getFileExtension();
    }

    @Override
    public ExportConfiguration getExportConfiguration() {
        return exportConfiguration;
    }


    @Override
    protected ReportBook createDocument(FacesContext context) throws IOException {
        return new ReportBook();
    }

}
