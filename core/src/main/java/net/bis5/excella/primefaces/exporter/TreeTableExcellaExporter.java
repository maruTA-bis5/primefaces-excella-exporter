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

import org.apache.commons.math3.util.Pair;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.bbreak.excella.core.SheetData;
import org.bbreak.excella.core.SheetParser;
import org.bbreak.excella.core.util.StringUtil;
import org.bbreak.excella.reports.listener.ReportProcessListener;
import org.bbreak.excella.reports.model.ReportBook;
import org.bbreak.excella.reports.model.ReportSheet;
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
import org.primefaces.util.LangUtils;

public class TreeTableExcellaExporter extends TreeTableExporter<ReportBook, ExCellaExporterOptions> implements ExCellaExporter<TreeTable> {

    private static final String TREE_LEVEL_KEY = "TREE_LEVEL_KEY";

    private static final String DEFAULT_DATA_COLUMNS_TAG = "dataColumns";

    private static final String DEFAULT_HEADERS_TAG = "headers";

    private static final String DEFAULT_FOOTERS_TAG = "footers";

    private final List<ReportProcessListener> listeners = new ArrayList<>();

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
        listeners.add(listener);
    }

    @Override
    public List<ReportProcessListener> getListeners() {
        return listeners;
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
        listeners.clear();
    }

    @Override
    public void exportTable(FacesContext facesContext, TreeTable table, int index) throws IOException {
        ExCellaExporter.super.exportTable(facesContext, table, index);
    }

    // copied from TreeTableExporter
    @Override
    public void exportSelectionOnly(FacesContext context, TreeTable table) {
        Object selection = table.getSelection();
        String var = table.getVar(); // NOSONAR
        String nodeVar = table.getNodeVar(); // added

        if (selection != null) {
            List<String> selectedRowKeys = Arrays.asList(table.getSelectedRowKeysAsString().split(",")); // added
            Map<String, Object> requestMap = context.getExternalContext().getRequestMap();

            if (selection.getClass().isArray()) {
                int size = Array.getLength(selection);

                for (int i = 0; i < size; i++) {
                    // begin: modified
                    var data = Array.get(selection, i);
                    requestMap.put(var, data);
                    var node = findNodeByRowKey(table.getValue(), selectedRowKeys.get(i));
                    if (LangUtils.isNotEmpty(nodeVar)) {
                        requestMap.put(nodeVar, node);
                    }
                    exportSelectedRow(context, table, node);
                    // end: modified
                }
            }
            else if (Collection.class.isAssignableFrom(selection.getClass())) {
                // begin: modified
                var selectionList = new ArrayList<Object>((Collection<?>)selection);
                for (int i = 0; i < selectionList.size(); i++) {
                    Object obj = selectionList.get(i);
                    var node = findNodeByRowKey(table.getValue(), selectedRowKeys.get(i));
                    if (LangUtils.isNotEmpty(nodeVar)) {
                        requestMap.put(nodeVar, node);
                    }
                    // end: modified

                    if (obj instanceof TreeNode) {
                        requestMap.put(var, node.getData());
                    }
                    else {
                        requestMap.put(var, obj);
                    }
                    exportSelectedRow(context, table, node); // modified
                }
            }
            else {
                var node = findNodeByRowKey(table.getValue(), selectedRowKeys.get(0));
                requestMap.put(var, selection);
                if (LangUtils.isNotEmpty(nodeVar)) {
                    requestMap.put(nodeVar, node);
                }
                exportSelectedRow(context, table, node); // modified
            }
        }
    }


    private void exportSelectedRow(FacesContext context, TreeTable table, TreeNode<?> node) {
        int level = 0;
        TreeNode<?> parent = node.getParent();
        while (parent != null) {
            level++;
            parent = parent.getParent();
        }
        exportRow(context, table, node, level);
    }

    @Override
    public boolean isSelectionEmpty(TreeTable table) {
        return StringUtil.isEmpty(table.getSelectedRowKeysAsString());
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
        listeners.add(new StyleUpdateListener(reportSheet, dataContainer, dataTag(), headersTagName, footersTagName,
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

    @Override
    protected void exportRow(FacesContext context, TreeTable table, int rowIndex) {
        Map<String, Object> requestMap = context.getExternalContext().getRequestMap();
        TreeNode<?> currentNode = traverseTreeNode(table.getValue(), rowIndex).getKey();
        var nodeVar = table.getNodeVar();
        if (LangUtils.isNotEmpty(nodeVar)) {
            requestMap.put(nodeVar, currentNode);
        }

        int level = 0;
        TreeNode<?> node = currentNode;
        while(true) {
            if (node.getParent() == null) {
                break;
            }
            node = node.getParent();
            level++;
        }

        exportRow(context, table, currentNode, level, rowIndex);

        if (LangUtils.isNotEmpty(nodeVar)) {
            requestMap.remove(nodeVar);
        }
    }

    private void exportRow(FacesContext context, TreeTable table, TreeNode<?> node, int level) {
        exportRow(context, table, node, level, -1);
    }

    // NullAway: currentSheet is set by exportTable before rows are exported.
    @SuppressWarnings("NullAway")
    private void exportRow(FacesContext context, TreeTable table, TreeNode<?> node, int level, int rowIndex) {
        Map<String, List<@Nullable Object>> dataContainer = getDataContainer(currentSheet);
        dataContainer.computeIfAbsent(TREE_LEVEL_KEY, ignore -> new ArrayList<>()).add(level);

        if (rowIndex == -1) {
            // selectionOnly mode - detect rowIndex
            rowIndex = resolveRowIndex(table, node);
        }

        super.exportRow(context, table, rowIndex);
    }

    private int resolveRowIndex(TreeTable table, TreeNode<?> node) {
        Integer rowIndex = resolveRowIndexOrNull(table.getValue(), node, new MutableInt(-1));
        if (rowIndex == null) {
            throw new IllegalArgumentException("Node for rowKey " + node.getRowKey() + " is not found");
        }
        return rowIndex;
    }

    private static @Nullable Integer resolveRowIndexOrNull(TreeNode<?> currentNode, TreeNode<?> targetNode, MutableInt rowIndex) {
        if (currentNode.getRowKey().equals(targetNode.getRowKey())) {
            return rowIndex.getValue();
        }
        if (currentNode.getChildren() != null) {
            for (TreeNode<?> childNode : currentNode.getChildren()) {
                rowIndex.increment();
                Integer foundIndex = resolveRowIndexOrNull(childNode, targetNode, rowIndex);
                if (foundIndex != null) {
                    return foundIndex;
                }
            }
        }
        return null;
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

    protected static Pair<TreeNode<?>, Integer> traverseTreeNode(TreeNode<?> node, int dataRowIndex) {
        return Objects.requireNonNull(traverseTreeNode(node, new MutableInt(dataRowIndex + 1), 0), () -> "Node for dataRowIndex " + dataRowIndex + " is not found");
    }

    protected static @Nullable Pair<TreeNode<?>, Integer> traverseTreeNode(TreeNode<?> node, MutableInt rowIndex, int level) {

        int index = rowIndex.getValue();
        rowIndex.decrement();
        if (index <= 0) {
            return Pair.create(node, level);
        }

        if (node.getChildren() != null) {
            @Nullable Pair<TreeNode<?>, Integer> returnNode = null;
            for (TreeNode<?> childNode : node.getChildren()) {
                returnNode = traverseTreeNode(childNode, rowIndex, level + 1);
                if (returnNode != null) {
                    break;
                }
            }
            return returnNode;
        }
        else {
            return null;
        }

    }

    private static class MutableInt {

        private int value;

        public MutableInt(int value) {
            super();
            this.value = value;
        }

        public int getValue() {
            return this.value;
        }

        public void decrement() {
            value--;
        }

        public void increment() {
            value++;
        }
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
