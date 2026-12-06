package net.bis5.excella.primefaces.exporter;

import java.io.IOException;
import java.io.OutputStream;
import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import jakarta.faces.context.FacesContext;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.bbreak.excella.core.SheetData;
import org.bbreak.excella.core.SheetParser;
import org.bbreak.excella.core.listener.PostSheetParseListener;
import org.bbreak.excella.core.listener.PreSheetParseListener;
import org.bbreak.excella.core.util.StringUtil;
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
import org.primefaces.component.export.ColumnValue;
import org.primefaces.component.export.ExportConfiguration;
import org.primefaces.component.treetable.TreeTable;
import org.primefaces.component.treetable.export.TreeTableExporter;
import org.primefaces.model.TreeNode;

public class TreeTableExcellaExporter extends TreeTableExporter<ReportBook, ExCellaExporterOptions> implements ExCellaExporter<TreeTable> {

    private static final String TREE_LEVEL_KEY = "TREE_LEVEL_KEY";

    private static final Object REQUEST_MAP_VALUE_NOT_PRESENT = new Object();

    private static final String DEFAULT_DATA_COLUMNS_TAG = "dataColumns";

    private static final String DEFAULT_HEADERS_TAG = "headers";

    private static final String DEFAULT_FOOTERS_TAG = "footers";

    private final ListenerHolder listenerHolder = new ListenerHolder();

    private @Nullable TemplateType templateType;

    private @Nullable ReportSheet currentSheet;

    public TreeTableExcellaExporter() {
        super(new ExCellaExporterOptions(), ALL_FACETS, true);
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
    public void setTemplateType(TemplateType type) {
        templateType = type;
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
    public OutputStream os() { // change visibility
        return super.os();
    }

    @Override
    public void reset() {
        listenerHolder.clear();
    }

    @Override
    public void exportTable(FacesContext facesContext, TreeTable table, int index) throws IOException {
        ExCellaExporter.super.exportTable(facesContext, table, index);
    }

    @Override
    public void exportSelectionOnly(FacesContext context, TreeTable table) {
        Object selection = table.getSelection();
        String selectedRowKeysString = table.getSelectedRowKeysAsString();
        if (selection == null || StringUtil.isEmpty(selectedRowKeysString)) {
            return;
        }

        List<String> selectedRowKeys = Arrays.asList(selectedRowKeysString.split(","));
        int selectionSize;
        if (selection.getClass().isArray()) {
            selectionSize = Array.getLength(selection);
        }
        else if (selection instanceof Collection<?>) {
            selectionSize = ((Collection<?>) selection).size();
        }
        else {
            selectionSize = 1;
        }

        for (int i = 0; i < selectionSize; i++) {
            if (i >= selectedRowKeys.size()) {
                throw new IllegalStateException("TreeTable selection contains more items than selected row keys");
            }
            TreeNode<?> node = findNodeByRowKey(table.getValue(), selectedRowKeys.get(i));
            withNodeState(context, table, node, () -> super.exportSelectedRow(context, table, node));
        }
    }

    @Override
    protected void exportNode(FacesContext context, TreeTable table, TreeNode<?> node, boolean displayedOnly) {
        withNodeState(context, table, node, () -> super.exportNode(context, table, node, displayedOnly));
    }

    @Override
    public boolean isSelectionEmpty(TreeTable table) {
        return StringUtil.isEmpty(table.getSelectedRowKeysAsString());
    }

    private void withNodeState(FacesContext context, TreeTable table, TreeNode<?> node, Runnable export) {
        Map<String, Object> requestMap = context.getExternalContext().getRequestMap();
        String nodeVar = table.getNodeVar();
        boolean hasNodeVar = nodeVar != null && !nodeVar.isEmpty();
        Object previousNodeVar = hasNodeVar
                ? requestMap.getOrDefault(nodeVar, REQUEST_MAP_VALUE_NOT_PRESENT)
                : REQUEST_MAP_VALUE_NOT_PRESENT;

        try {
            if (hasNodeVar) {
                requestMap.put(nodeVar, node);
            }
            recordTreeLevel(node);
            export.run();
        }
        finally {
            if (hasNodeVar) {
                restoreRequestMapValue(requestMap, nodeVar, previousNodeVar);
            }
        }
    }

    private static void restoreRequestMapValue(Map<String, Object> requestMap, String key, Object previousValue) {
        if (previousValue == REQUEST_MAP_VALUE_NOT_PRESENT) {
            requestMap.remove(key);
        }
        else {
            requestMap.put(key, previousValue);
        }
    }

    // NullAway: currentSheet is set by exportTable before nodes are exported.
    @SuppressWarnings("NullAway")
    private void recordTreeLevel(TreeNode<?> node) {
        int level = 0;
        TreeNode<?> parent = node.getParent();
        while (parent != null) {
            level++;
            parent = parent.getParent();
        }

        Map<String, List<@Nullable Object>> dataContainer = getDataContainer(currentSheet);
        dataContainer.computeIfAbsent(TREE_LEVEL_KEY, ignore -> new ArrayList<>()).add(level);
    }

    @Override
    public void exportPageOnly(FacesContext context, TreeTable table) {
        super.exportPageOnly(context, table);
    }

    @Override
    public int getPageRows(TreeTable table) {
        int first = table.getFirst();
        int rows = table.getRows();
        return first + rows;
    }

    @Override
    public void exportAll(FacesContext context, TreeTable table) {
        super.exportAll(context, table);
    }

    @Override
    public int getTotalRows(TreeTable table) {
        TreeNode<?> root = table.getValue();
        return getTreeRowCount(root) - 1;
    }

    private String dataTag() {
        String dataColumnsTag = getDataColumnsTag();
        return dataColumnsTag != null ? dataColumnsTag : DEFAULT_DATA_COLUMNS_TAG;
    }

    @Override
    public void setExportParameters(ReportSheet reportSheet, List<@Nullable Object> columnHeader, List<@Nullable Object> columnFooter,
            Map<String, List<@Nullable Object>> dataContainer) {

        List<@Nullable Object> treeLevels = dataContainer.remove(TREE_LEVEL_KEY);
        List<Integer> levels = (treeLevels != null ? treeLevels : Collections.<Integer>emptyList())
            .stream()
            .map(o -> (Integer) o)
            .collect(Collectors.toList());
        Object[] columnDataParams = dataContainer.keySet().stream().map(k -> "$R[]{" + k + "}").toArray();
        reportSheet.addParam(ColRepeatParamParser.DEFAULT_TAG, dataTag(), columnDataParams);

        dataContainer.entrySet()
            .stream()
            .map(this::normalizeValues)
            .forEach(e -> reportSheet.addParam(RowRepeatParamParser.DEFAULT_TAG, e.getKey(), e.getValue().toArray()));

        int columnSize = columnHeader.size();

        String headersTag = getHeadersTag();
        String headersTagName = headersTag != null ? headersTag : DEFAULT_HEADERS_TAG;
        String footersTag = getFootersTag();
        String footersTagName = footersTag != null ? footersTag : DEFAULT_FOOTERS_TAG;
        reportSheet.addParam(ColRepeatParamParser.DEFAULT_TAG, headersTagName, columnHeader.toArray());
        reportSheet.addParam(ColRepeatParamParser.DEFAULT_TAG, footersTagName, columnFooter.toArray());
        addListener(new StyleUpdateListener(reportSheet, dataContainer, dataTag(), headersTagName, footersTagName,
                columnSize, columnDataParams, getExporterOptions()) {
            @Override
            public void postParse(Sheet sheet, @Nullable SheetParser sheetParser, SheetData sheetData) {
                super.postParse(sheet, sheetParser, sheetData);

                if (!reportSheet.getSheetName().equals(sheetData.getSheetName())) {
                    return;
                }

                if (dataContainer.isEmpty()) {
                    return;
                }

                for (int i = 1; i <= levels.size(); i++) {
                    int level = levels.get(i-1);
                    Row row = sheet.getRow(dataRowOffset(i-1));
                    if (row == null) {
                        continue;
                    }
                    Cell indexCell = row.getCell(dataColOffset(0));
                    if (indexCell != null) {
                        setCellIndentation(indexCell, (short) (level - 1));
                    }
                }
            }
        });

        getDocument().addReportSheet(reportSheet);
    }

    @Override
    public void exportFacet(FacesContext context, TreeTable table, ExCellaExporter.ColumnType columnType, ReportSheet reportSheet, List<@Nullable Object> facetColumns) {
        ColumnGroup group = table.getColumnGroup(columnType.facet());
        if (group != null && group.isRendered()) {
            exportColumnGroup(context, table, group, columnType, reportSheet, facetColumns);
            return;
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
            .allMatch(c -> !(c instanceof String) || StringUtil.isEmpty((String)c));
        if (allEmpty) {
            facetColumns.clear();
        }
    }

    protected static TreeNode<?> findNodeByRowKey(TreeNode<?> node, String rowKey) {
        TreeNode<?> foundNode = findNodeByRowKeyOrNull(node, rowKey);
        if (foundNode == null) {
            throw new IllegalArgumentException("Node for rowKey " + rowKey + " is not found");
        }
        return foundNode;
    }

    private static @Nullable TreeNode<?> findNodeByRowKeyOrNull(TreeNode<?> node, String rowKey) {
        if (node.getRowKey().equals(rowKey)) {
            return node;
        }
        if (node.getChildren() != null) {
            for (TreeNode<?> childNode : node.getChildren()) {
                TreeNode<?> foundNode = findNodeByRowKeyOrNull(childNode, rowKey);
                if (foundNode != null) {
                    return foundNode;
                }
            }
        }
        return null;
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
    public void setCurrentSheet(ReportSheet reportSheet) {
        this.currentSheet = reportSheet;
    }

    @Override
    public ExportConfiguration getExportConfiguration() {
        return exportConfiguration;
    }

    @Override
    public ColumnValue getColumnValue(FacesContext context, @SuppressWarnings("rawtypes") UITable table, UIColumn column, boolean joinComponents) {
        return getExCellaColumnValue(context, (TreeTable)table, column, joinComponents);
    }

    @Override
    // NullAway: currentSheet is set by exportTable before cells are exported.
    @SuppressWarnings("NullAway")
    protected void exportCellValue(FacesContext context, TreeTable table, UIColumn col, ColumnValue value, int index) {
        Map<String, List<@Nullable Object>> dataContainer = getDataContainer(currentSheet);
        addCellValue(context, dataContainer, table, index, col);
    }

    @Override
    protected ReportBook createDocument(FacesContext context) throws IOException {
        return new ReportBook();
    }

}
