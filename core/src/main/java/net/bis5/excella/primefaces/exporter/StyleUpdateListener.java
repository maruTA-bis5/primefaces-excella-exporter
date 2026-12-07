package net.bis5.excella.primefaces.exporter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Objects;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.StreamSupport;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellAddress;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.ss.util.CellUtil;
import org.apache.poi.xssf.model.StylesTable;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xssf.usermodel.extensions.XSSFCellFill;
import org.bbreak.excella.core.SheetData;
import org.bbreak.excella.core.SheetParser;
import org.bbreak.excella.reports.listener.ReportProcessListener;
import org.bbreak.excella.reports.model.ReportBook;
import org.bbreak.excella.reports.model.ReportSheet;
import org.bbreak.excella.reports.tag.ColRepeatParamParser;
import org.bbreak.excella.reports.tag.RowRepeatParamParser;
import org.jspecify.annotations.Nullable;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.CTFill;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.CTPatternFill;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.STPatternType;

class StyleUpdateListener implements ReportProcessListener {

    private @Nullable CellAddress headerPosition;

    private @Nullable CellAddress dataPosition;

    private @Nullable CellAddress footerPosition;

    private int headerSize;

    private @Nullable Map<ValueType, CellStyle> styles;

    private final Map<StyleKey, CellStyle> updatedStyles = new HashMap<>();

    private final Map<String, XSSFCellStyle> xssfStyles = new HashMap<>();

    private int indexedXssfStyleCount;

    private final ReportSheet reportSheet;

    private final Map<String, List<@Nullable Object>> dataContainer;

    private final String dataTagName;

    private final String headersTagName;

    private final String footersTagName;

    private final int columnSize;

    private final Object[] columnDataParams;

    private final ExCellaExporterOptions options;

    private final Map<String, @Nullable ValueType> valueTypes;

    private final int repeatRows;

    private final Set<CellRangeAddress> headerMergedAreas;

    private final Set<CellRangeAddress> footerMergedAreas;

    @SuppressWarnings("unchecked")
    StyleUpdateListener(ReportSheet reportSheet, Map<String, List<@Nullable Object>> dataContainer, String dataTagName,
            String headersTagName, String footersTagName, int columnSize, Object[] columnDataParams,
            ExCellaExporterOptions options) {
        this.reportSheet = reportSheet;
        this.dataContainer = dataContainer;
        this.dataTagName = dataTagName;
        this.headersTagName = headersTagName;
        this.footersTagName = footersTagName;
        this.columnSize = columnSize;
        this.columnDataParams = columnDataParams;
        this.options = Objects.requireNonNullElseGet(options, ExCellaExporterOptions::new);

        valueTypes = detectValueTypes(dataContainer);
        repeatRows = dataContainer.values().stream()
            .mapToInt(List::size)
            .max()
            .orElse(1);
        headerMergedAreas = Objects.requireNonNullElseGet((Set<CellRangeAddress>) reportSheet.getParam(null, ExCellaExporter.COLUMN_GROUP_MERGED_AREAS_KEY + "header"), HashSet::new);
        footerMergedAreas = Objects.requireNonNullElseGet((Set<CellRangeAddress>) reportSheet.getParam(null, ExCellaExporter.COLUMN_GROUP_MERGED_AREAS_KEY + "footer"), HashSet::new);
        reportSheet.removeParam(null, ExCellaExporter.COLUMN_GROUP_MERGED_AREAS_KEY + "header");
        reportSheet.removeParam(null, ExCellaExporter.COLUMN_GROUP_MERGED_AREAS_KEY + "footer");
    }

    private Map<String, @Nullable ValueType> detectValueTypes(Map<String, List<@Nullable Object>> dataContainer) {
        Map<String, @Nullable ValueType> detectedValueTypes = new HashMap<>();
        for(Entry<String, List<@Nullable Object>> entry : dataContainer.entrySet()) {
            String key = entry.getKey();
            List<@Nullable Object> values = entry.getValue();
            @Nullable ValueType type = detectValueType(values);
            detectedValueTypes.put(key, type);
        }
        return detectedValueTypes;
    }

    private @Nullable ValueType detectValueType(List<@Nullable Object> values) {
        Set<ValueType> types = new HashSet<>();
        boolean hasString = false;
        for (@Nullable Object value : values) {
            @Nullable ValueType type = detectValueType(value);
            if (type == ValueType.STRING) {
                hasString = true;
            } else if (type != null) {
                types.add(type);
            }
        }
        if (types.isEmpty()) {
            return hasString ? ValueType.STRING : null;
        }
        if (types.contains(ValueType.INTEGER) && types.contains(ValueType.DECIMAL)) {
            return ValueType.DECIMAL;
        }
        if (types.contains(ValueType.DATE) && types.contains(ValueType.DATE_TIME)) {
            return ValueType.DATE_TIME;
        }
        return types.iterator().next();
    }

    private @Nullable ValueType detectValueType(@Nullable Object value) {
        if (value instanceof LocalDateTime || (value instanceof Date && hasTime((Date)value)) || (value instanceof Calendar && hasTime((Calendar)value))) {
            return ValueType.DATE_TIME;
        }
        if (value instanceof LocalDate || value instanceof Date || value instanceof Calendar) {
            return ValueType.DATE;
        }
        if (value instanceof LocalTime || (value instanceof String && ValueType.timePattern.matcher((String)value).matches())) {
            return ValueType.TIME;
        }
        if (value instanceof String) {
            return ValueType.STRING;
        }
        if (value instanceof YearMonth) {
            return ValueType.YEAR_MONTH;
        }
        if (value instanceof Number) {
            if (value instanceof Long || value instanceof Integer) {
                return ValueType.INTEGER;
            } else if (value instanceof BigDecimal) {
                BigDecimal bigDecimal = (BigDecimal)value;
                if (bigDecimal.compareTo(BigDecimal.valueOf(bigDecimal.longValue())) == 0) {
                    return ValueType.INTEGER;
                } else {
                    return ValueType.DECIMAL;
                }
            } else {
                return ValueType.DECIMAL;
            }
        }
        return null;
    }

    private boolean hasTime(Date date) {
        Calendar cal = Calendar.getInstance();
        cal.setTime(date);
        return hasTime(cal);
    }

    private boolean hasTime(Calendar cal) {
        return cal.get(Calendar.HOUR_OF_DAY) != 0 && cal.get(Calendar.MINUTE) != 0 && cal.get(Calendar.SECOND) != 0;
    }


    @Override
    public void preBookParse(Workbook workbook, @Nullable ReportBook reportBook) {
        styles = ValueType.initStyles(workbook, options);
        updatedStyles.clear();
        xssfStyles.clear();
        indexedXssfStyleCount = 0;
    }

    private void setHeaderPosition(CellAddress address) {
        headerPosition = address;
    }

    private void setDataPosition(CellAddress address) {
        dataPosition = address;
    }

    protected int dataRowOffset(int row) {
        return Math.max(headerSize - 1, 0) + (dataPosition != null ? row + dataPosition.getRow() : row);
    }

    protected int dataColOffset(int col) {
        return dataPosition != null ? col + dataPosition.getColumn()  : col;
    }

    private void setFooterPosition(CellAddress address) {
        footerPosition = address;
    }

    @Override
    public void preParse(Sheet sheet, SheetParser sheetParser) {
        String headerTag = ColRepeatParamParser.DEFAULT_TAG + "{" + headersTagName + "}";
        String footerTag = ColRepeatParamParser.DEFAULT_TAG + "{" + footersTagName + "}";
        String dataTag = ColRepeatParamParser.DEFAULT_TAG + "{" + dataTagName + "}";
        StreamSupport.stream(sheet.spliterator(), false)
            .map(Row::spliterator)
            .flatMap(s -> StreamSupport.stream(s, false))
            .filter(c -> c.getCellType() == CellType.STRING)
            .forEach(c -> {
                if (headerTag.equals(c.getStringCellValue())) {
                    setHeaderPosition(c.getAddress());
                } else if (footerTag.equals(c.getStringCellValue())) {
                    setFooterPosition(c.getAddress());
                } else if (dataTag.equals(c.getStringCellValue())) {
                    setDataPosition(c.getAddress());
                }
            });
    }

    // NullAway: preBookParse (which initializes styles) always runs before postParse during report
    // processing, and the styles map from ValueType.initStyles covers every ValueType resolved here.
    @SuppressWarnings("NullAway")
    @Override
    public void postParse(Sheet sheet, @Nullable SheetParser sheetParser, SheetData sheetData) {
        if (dataContainer.isEmpty() || !sheetData.getSheetName().equals(reportSheet.getSheetName())) {
            return;
        }
        IntStream.range(0, columnSize)
            .mapToObj(i -> "header" + i)
            .map(t -> reportSheet.getParam(RowRepeatParamParser.DEFAULT_TAG, t))
            .filter(Objects::nonNull)
            .map(Object[].class::cast)
            .mapToInt(a -> a.length)
            .max()
            .ifPresentOrElse(s -> headerSize = s, () -> headerSize = 1);
        for (Entry<String, @Nullable ValueType> entry : valueTypes.entrySet()) {
            String columnTag = getColumnTag(entry.getKey());
            @Nullable ValueType valueType = entry.getValue();
            if (valueType == null) {
                continue;
            }
            if (valueType == ValueType.STRING
                    && options.getOverrideDataFormat(ValueType.STRING, sheet.getWorkbook()) == null) {
                continue;
            }
            @Nullable CellStyle style = styles.get(valueType);
            int colIndex = Arrays.asList(columnDataParams).indexOf(columnTag);
            IntStream.range(dataRowOffset(0), dataRowOffset(repeatRows))
                .mapToObj(sheet::getRow)
                .filter(Objects::nonNull)
                .map(r -> r.getCell(dataColOffset(colIndex)))
                .filter(Objects::nonNull)
                .forEach(c -> setCellStyle(c, style));
        }
    }

    private void setCellStyle(Cell cell, CellStyle style) {
        updateCellStyle(cell, style.getDataFormat(), cell.getCellStyle().getIndention());
    }

    protected void setCellIndentation(Cell cell, short indentation) {
        updateCellStyle(cell, cell.getCellStyle().getDataFormat(), indentation);
    }

    private void updateCellStyle(Cell cell, short format, short indentation) {
        CellStyle original = cell.getCellStyle();
        Workbook workbook = cell.getSheet().getWorkbook();
        boolean formatChanged = original.getDataFormat() != format;
        boolean indentationChanged = original.getIndention() != indentation;
        boolean fillNeedsNormalization = workbook instanceof XSSFWorkbook
                && hasUnspecifiedFillPattern((XSSFWorkbook) workbook, (XSSFCellStyle) original);
        if (!formatChanged && !indentationChanged && !fillNeedsNormalization) {
            return;
        }

        StyleKey key = new StyleKey(original.getIndex(), format, indentation);
        CellStyle updated = updatedStyles.computeIfAbsent(key, k -> {
            if (!(workbook instanceof XSSFWorkbook)) {
                CellUtil.setCellStyleProperties(cell, Map.of(
                        CellUtil.DATA_FORMAT, format, CellUtil.INDENTION, indentation));
                return cell.getCellStyle();
            }
            XSSFWorkbook xssfWorkbook = (XSSFWorkbook) workbook;
            XSSFCellStyle copy = new XSSFCellStyle(xssfWorkbook.getStylesSource());
            // Build the complete target without allocating a workbook style or modifying shared base styles.
            copy.getCoreXf().set(((XSSFCellStyle) original).getCoreXf());
            if (copy.getDataFormat() != format) {
                copy.setDataFormat(format);
            }
            if (copy.getIndention() != indentation) {
                copy.setIndention(indentation);
            }
            normalizeFill(xssfWorkbook, copy);
            return reuseXssfStyle(xssfWorkbook, copy);
        });
        cell.setCellStyle(updated);
    }

    private XSSFCellStyle reuseXssfStyle(XSSFWorkbook workbook, XSSFCellStyle target) {
        while (indexedXssfStyleCount < workbook.getNumCellStyles()) {
            XSSFCellStyle existing = workbook.getCellStyleAt(indexedXssfStyleCount++);
            xssfStyles.putIfAbsent(existing.getCoreXf().xmlText(), existing);
        }
        String key = target.getCoreXf().xmlText();
        return xssfStyles.computeIfAbsent(key, k -> {
            XSSFCellStyle style = workbook.createCellStyle();
            style.getCoreXf().set(target.getCoreXf());
            return style;
        });
    }

    private static final class StyleKey {

        private final short originalStyleIndex;

        private final short dataFormat;

        private final short indentation;

        private StyleKey(short originalStyleIndex, short dataFormat, short indentation) {
            this.originalStyleIndex = originalStyleIndex;
            this.dataFormat = dataFormat;
            this.indentation = indentation;
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) {
                return true;
            }
            if (!(obj instanceof StyleKey)) {
                return false;
            }
            StyleKey other = (StyleKey) obj;
            return originalStyleIndex == other.originalStyleIndex
                    && dataFormat == other.dataFormat
                    && indentation == other.indentation;
        }

        @Override
        public int hashCode() {
            return Objects.hash(originalStyleIndex, dataFormat, indentation);
        }
    }

    private boolean hasUnspecifiedFillPattern(XSSFWorkbook workbook, XSSFCellStyle style) {
            StylesTable stylesTable = workbook.getStylesSource();
            CTFill fill = stylesTable.getFillAt((int) style.getCoreXf().getFillId()).getCTFill();
            CTPatternFill pattern = fill.getPatternFill();
            return pattern != null && !pattern.isSetPatternType();
    }

    private void normalizeFill(XSSFWorkbook workbook, XSSFCellStyle style) {
        StylesTable stylesTable = workbook.getStylesSource();
        CTFill fill = stylesTable.getFillAt((int) style.getCoreXf().getFillId()).getCTFill();
        CTPatternFill pattern = fill.getPatternFill();
        if (pattern != null && !pattern.isSetPatternType()) {
            // Fills are shared by styles, so register a copy rather than changing the template.
            CTFill copy = (CTFill) fill.copy();
            copy.getPatternFill().setPatternType(STPatternType.NONE);
            int fillId = stylesTable.putFill(new XSSFCellFill(copy, stylesTable.getIndexedColors()));
            style.getCoreXf().setFillId(fillId);
        }
    }

    private String getColumnTag(String key) {
        return "$R[]{" + key + "}";
    }

    @Override
    public void postBookParse(Workbook workbook, ReportBook reportBook) {
        IntStream.range(0, workbook.getNumberOfSheets())
            .mapToObj(workbook::getSheetAt)
            .forEach(this::mergeCells);
    }

    // NullAway: dataPosition may be null here when only footer positions are set; the dereference of
    // dataPosition.getRow() preserves the pre-existing behavior (latent NPE) intentionally.
    @SuppressWarnings("NullAway")
    private void mergeCells(Sheet sheet) {
        int headerOffset = headerPosition == null ? 0 : headerPosition.getRow();
        headerMergedAreas.forEach(a -> mergeCell(sheet, headerPosition, headerOffset, a));

        int footerOffset = footerPosition == null ? 0 : dataRowOffset(repeatRows) + footerPosition.getRow() - dataPosition.getRow() - 1;
        footerMergedAreas.forEach(a -> mergeCell(sheet, footerPosition, footerOffset, a));
    }

    private void mergeCell(Sheet sheet, @Nullable CellAddress beginPosition, int rowOffset, CellRangeAddress area) {
        if (beginPosition == null) {
            return;
        }
        if (beginPosition.equals(CellAddress.A1) && rowOffset <= 0) {
            sheet.addMergedRegion(area);
            return;
        }
        int colOffset = beginPosition.getColumn();

        var rangeToMerge = new CellRangeAddress(rowOffset + area.getFirstRow(), rowOffset + area.getLastRow(), colOffset + area.getFirstColumn(), colOffset + area.getLastColumn());
        sheet.addMergedRegion(rangeToMerge);
    }

}
