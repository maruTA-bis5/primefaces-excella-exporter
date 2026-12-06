package net.bis5.excella.primefaces.exporter;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.function.Function;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.CellRangeAddress;

public class Assertions {

    public static void assertHeaderCell(int colIndex, Cell cell, String expectedValue) {
        assertCell("Column[" + colIndex+ "]: " + expectedValue, cell, CellType.STRING, ValueType.STRING, expectedValue, Cell::getStringCellValue);
    }

    public static <T> void assertCell(String description, Cell cell, CellType expectedCellType, ValueType expectedValueType, T expectedValue, Function<Cell, T> actualValueMapper) {
        var workbook = cell.getRow().getSheet().getWorkbook();
        String expectedDataFormat = workbook.createDataFormat().getFormat(expectedValueType.getFormat(workbook));
        String actualDataFormat = cell.getCellStyle().getDataFormatString();

        assertAll(description,
            () -> assertEquals(expectedCellType, cell.getCellType(), "cell type is incorrect"),
            () -> assertEquals(expectedValue, actualValueMapper.apply(cell), "cell value is incorrect"),
            () -> assertEquals(expectedDataFormat, actualDataFormat, "data format is incorrect")
        );
    }

    public static void assertMergedRegion(Sheet sheet, int fromRowIndex, int fromColIndex, int toRowIndex, int toColIndex) {
        CellRangeAddress expectedRange = new CellRangeAddress(fromRowIndex, toRowIndex, fromColIndex, toColIndex);
        List<CellRangeAddress> mergedRegions = sheet.getMergedRegions();
        assertTrue(mergedRegions.contains(expectedRange), () -> "Cell range [" + expectedRange + "] is not merged. merged regions: " + mergedRegions);
    }

    public static void assertBlankCell(String description, Cell cell) {
        assertEquals(CellType.BLANK, cell.getCellType(), () -> description + ": Cell[" + cell.getAddress() + "] is not blank");
    }

    /**
     * Assert that the row exists and that every cell in the given range is blank.
     * A cell that POI does not materialize (null) is also treated as blank: only the template's tag cell
     * is rewritten by ExCella, so the other cells of an emptied header/footer row are absent.
     */
    public static void assertBlankCells(String description, Row row, int fromColIndex, int toColIndex) {
        assertNotNull(row, description + ": row is absent");
        for (int i = fromColIndex; i <= toColIndex; i++) {
            Cell cell = row.getCell(i);
            if (cell != null) {
                assertBlankCell(description, cell);
            }
        }
    }

    public static void assertExportArea(Sheet sheet, int expectedFirstRowIndex, int expectedLastRowIndex, int expectedFirstColIndex, int expectedLastColIndex) {
        assertEquals(expectedFirstRowIndex, sheet.getFirstRowNum(), "first row index is incorrect");
        assertEquals(expectedLastRowIndex, sheet.getLastRowNum(), "last row index is incorrect");

        int actualFirstColIndex = Integer.MAX_VALUE;
        int actualLastColIndex = Integer.MIN_VALUE;
        for (int i = expectedFirstRowIndex; i <= expectedLastRowIndex; i++) {
            var row = sheet.getRow(i);
            if (row == null) {
                continue;
            }
            if (row.getFirstCellNum() >= 0) {
                actualFirstColIndex = Math.min(actualFirstColIndex, row.getFirstCellNum());
            }
            if (row.getLastCellNum() >= 0) {
                actualLastColIndex = Math.max(actualLastColIndex, row.getLastCellNum() - 1);
            }
        }
        if (actualFirstColIndex == Integer.MAX_VALUE) {
            actualFirstColIndex = -1;
        }
        if (actualLastColIndex == Integer.MIN_VALUE) {
            actualLastColIndex = -1;
        }

        assertEquals(expectedFirstColIndex, actualFirstColIndex, "first column index is incorrect");
        assertEquals(expectedLastColIndex, actualLastColIndex, "last column index is incorrect");
    }
}
