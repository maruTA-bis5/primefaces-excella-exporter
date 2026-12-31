package net.bis5.excella.primefaces.exporter.datatable;

import static net.bis5.excella.primefaces.exporter.Assertions.assertCell;
import static net.bis5.excella.primefaces.exporter.Assertions.assertExportArea;
import static net.bis5.excella.primefaces.exporter.Assertions.assertHeaderCell;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.apache.poi.EncryptedDocumentException;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.function.Executable;
import org.openqa.selenium.support.FindBy;
import org.primefaces.selenium.AbstractPrimePage;
import org.primefaces.selenium.AbstractPrimePageTest;
import org.primefaces.selenium.PrimeSelenium;
import org.primefaces.selenium.component.CommandLink;
import org.primefaces.showcase.view.data.datatable.BasicView;
import org.primefaces.showcase.view.data.datatable.BasicView.DataTypeCheck;

import net.bis5.excella.primefaces.exporter.Download;
import net.bis5.excella.primefaces.exporter.TakeScreenShotAfterFailure;
import net.bis5.excella.primefaces.exporter.ValueType;

@ExtendWith(TakeScreenShotAfterFailure.class)
public class DataBasicTest extends AbstractPrimePageTest {

    @Test
    void exportExcellaAjax(Page page) throws EncryptedDocumentException, IOException {
        BasicView backingBean = new BasicView();
        DataTypeCheck record = backingBean.getDataTypes().get(0);

        CommandLink link = page.commandLinkAjax;
        link.click();
        PrimeSelenium.wait(1000);

        assertFileContent(record, "cars-ajax.xlsx");
    }

    @Test
    void exportExcellaNonAjax(Page page) throws EncryptedDocumentException, IOException {
        BasicView backingBean = new BasicView();
        DataTypeCheck record = backingBean.getDataTypes().get(0);

        CommandLink link = page.commandLinkNonAjax;
        link.getRoot().click();

        assertFileContent(record, "cars-non-ajax.xlsx");
    }

    @Test
    void exportExcellaWithDataFormatOverride(Page page) throws EncryptedDocumentException, IOException {
        page.commandLinkDataFormatOverride.getRoot().click();

        Path localFile = Download.downloadFileToLocal("cars-data-format-override.xlsx");
        try (Workbook workbook = WorkbookFactory.create(localFile.toFile(), null, true)) {
            Sheet sheet = workbook.getSheetAt(0);
            assertEquals("#,##0.00", sheet.getRow(1).getCell(6).getCellStyle().getDataFormatString());
            assertEquals(ValueType.DECIMAL.getFormat(workbook),
                    sheet.getRow(1).getCell(8).getCellStyle().getDataFormat());
        }
    }

    @Test
    void exportExcellaWithColumnValueSeparatorAjax(Page page) throws EncryptedDocumentException, IOException {
        page.commandLinkColumnValueSeparatorAjax.click();
        PrimeSelenium.wait(1000);

        assertColumnValueSeparator("cars-column-value-separator-ajax.xlsx");
    }

    @Test
    void exportExcellaWithColumnValueSeparatorNonAjax(Page page) throws EncryptedDocumentException, IOException {
        page.commandLinkColumnValueSeparatorNonAjax.getRoot().click();

        assertColumnValueSeparator("cars-column-value-separator-non-ajax.xlsx");
    }

    private void assertColumnValueSeparator(String outputFileName) throws EncryptedDocumentException, IOException {
        Path localFile = Download.downloadFileToLocal(outputFileName);
        try (Workbook workbook = WorkbookFactory.create(localFile.toFile(), null, true)) {
            Row dataRow = workbook.getSheetAt(0).getRow(1);
            assertAll("Column value separator",
                    () -> assertEquals("foo, bar", dataRow.getCell(15).getStringCellValue()),
                    () -> assertEquals("foo, bar, (note)", dataRow.getCell(16).getStringCellValue()));
        }
    }

    private void assertFileContent(DataTypeCheck record, String outputFileName) throws EncryptedDocumentException, IOException {
        Path localFile = Download.downloadFileToLocal(outputFileName);
        try (Workbook workbook = WorkbookFactory.create(localFile.toFile(), null, true)) {
            assertFileContent(record, workbook);
        }
    }

    void assertFileContent(DataTypeCheck record, Workbook workbook) {
        Sheet sheet = workbook.getSheetAt(0);
        List<String> headers = Arrays.asList(
            "String",
            "YearMonth",
            "j.u.Date (date)",
            "j.u.Date (datetime)",
            "LocalDate",
            "LocalDateTime",
            "Integer (int)",
            "Integer (BigDecimal scale=2)",
            "Decimal (double)",
            "Decimal (BigDecimal)",
            "Link (value specified)",
            "Link (value not specified)",
            "header line break",
            "exportable component",
            "exportable component(value null)",
            "Composite Component",
            "Composite + Normal Component",
            "String time (1:00)",
            "LocalTime (23:59)",
            "String time (24:01)",
            "LocalTime with fraction (23:59:30.123)",
            "String time (24:00)",
            "String time (1500:00)",
            "Export converter"
        );

        Row headerRow = sheet.getRow(0);
        Row dataRow = sheet.getRow(1);
        Row footerRow = sheet.getRow(2);

        assertAll(
            () -> {
                List<Executable> assertions = new ArrayList<>();
                for (int i = 0; i < headers.size(); i++) {
                    Cell cell = headerRow.getCell(i);
                    String expectedHeaderValue = headers.get(i);
                    var index = i;
                    assertions.add(() -> assertHeaderCell(index, cell, expectedHeaderValue));
                }
                assertAll("Header row", assertions.toArray(Executable[]::new));
            },
            () -> assertAll("Data row",
                () -> assertCell("String cell", dataRow.getCell(0), CellType.STRING, ValueType.STRING, record.getStringProperty(), Cell::getStringCellValue),
                () -> assertCell("YearMonth cell", dataRow.getCell(1), CellType.NUMERIC, ValueType.YEAR_MONTH, record.getYearMonthProperty().atDay(1).atStartOfDay(), Cell::getLocalDateTimeCellValue),
                () -> assertCell("Date cell", dataRow.getCell(2), CellType.NUMERIC, ValueType.DATE, record.getDateProperty(), Cell::getDateCellValue),
                () -> assertCell("Date time cell", dataRow.getCell(3), CellType.NUMERIC, ValueType.DATE_TIME, record.getDateTimeProperty(), Cell::getDateCellValue),
                () -> assertCell("LocalDate cell", dataRow.getCell(4), CellType.NUMERIC, ValueType.DATE, record.getLocalDateProperty().atStartOfDay(), Cell::getLocalDateTimeCellValue),
                () -> assertCell("LocalDateTime cell", dataRow.getCell(5), CellType.NUMERIC, ValueType.DATE_TIME, record.getLocalDateTimeProperty(), Cell::getLocalDateTimeCellValue),
                () -> assertCell("integer cell", dataRow.getCell(6), CellType.NUMERIC, ValueType.INTEGER, Double.valueOf(record.getIntProperty()), Cell::getNumericCellValue),
                () -> assertCell("BigDecimal as integer cell", dataRow.getCell(7), CellType.NUMERIC, ValueType.INTEGER, record.getBigDecimalIntProperty().doubleValue(), Cell::getNumericCellValue),
                () -> assertCell("decimal cell", dataRow.getCell(8), CellType.NUMERIC, ValueType.DECIMAL, record.getDoubleProperty(), Cell::getNumericCellValue),
                () -> assertCell("BigDecimal as decimal cell", dataRow.getCell(9), CellType.NUMERIC, ValueType.DECIMAL, record.getBigDecimalDecimalProperty().doubleValue(), Cell::getNumericCellValue),
                () -> assertCell("Link value specified", dataRow.getCell(10), CellType.STRING, ValueType.STRING, "Link", Cell::getStringCellValue),
                () -> assertCell("Link value not specified", dataRow.getCell(11), CellType.NUMERIC, ValueType.DECIMAL, record.getBigDecimalDecimalProperty().doubleValue(), Cell::getNumericCellValue),
                () -> assertCell("remove br tag", dataRow.getCell(12), CellType.STRING, ValueType.STRING, "value row line break", Cell::getStringCellValue),
                () -> assertCell("exportable value holder", dataRow.getCell(13), CellType.STRING, ValueType.STRING, "Export text1", Cell::getStringCellValue),
                () -> assertCell("exportable value holder(value null)", dataRow.getCell(14), CellType.STRING, ValueType.STRING, "Export text2", Cell::getStringCellValue),
                () -> assertCell("Composite Component", dataRow.getCell(15), CellType.STRING, ValueType.STRING, "foo bar", Cell::getStringCellValue),
                () -> assertCell("Composite + Normal Component", dataRow.getCell(16), CellType.STRING, ValueType.STRING, "foo bar (note)", Cell::getStringCellValue),
                () -> assertCell("String time cell", dataRow.getCell(17), CellType.NUMERIC, ValueType.TIME, 1.0 / 24, Cell::getNumericCellValue),
                () -> assertCell("LocalTime cell", dataRow.getCell(18), CellType.NUMERIC, ValueType.TIME, 1439.0 / 1440, Cell::getNumericCellValue),
                () -> assertCell("Extended string time cell", dataRow.getCell(19), CellType.NUMERIC, ValueType.TIME, 1.0 + 1.0 / 1440, Cell::getNumericCellValue),
                () -> assertCell("LocalTime with fractional seconds cell", dataRow.getCell(20), CellType.NUMERIC, ValueType.TIME, record.getLocalTimeWithFractionProperty().toNanoOfDay() / 86_400_000_000_000d, Cell::getNumericCellValue),
                () -> assertCell("24:00 string time cell", dataRow.getCell(21), CellType.NUMERIC, ValueType.TIME, 1.0, Cell::getNumericCellValue),
                () -> assertCell("1500:00 string time cell", dataRow.getCell(22), CellType.NUMERIC, ValueType.TIME, 1500.0 / 24, Cell::getNumericCellValue),
                () -> assertCell("Export converter", dataRow.getCell(23), CellType.STRING, ValueType.STRING, String.valueOf(record.getIntProperty()), Cell::getStringCellValue),
                () -> assertEquals("[h]:mm", dataRow.getCell(19).getCellStyle().getDataFormatString(), "extended time format is incorrect")
            ),
            () -> {
                List<Executable> assertions = new ArrayList<>();
                for (int i = 0; i < headers.size(); i++) {
                    Cell cell = footerRow.getCell(i);
                    String expectedFooterValue = headers.get(i);
                    var index = i;
                    assertions.add(() -> assertHeaderCell(index, cell, expectedFooterValue));
                }
                assertAll("Footer row", assertions.toArray(Executable[]::new));
            },
            () -> assertExportArea(sheet, 0, 2, 0, headers.size() - 1)
        );
    }

    public static class Page extends AbstractPrimePage {

        @FindBy(id = "form:excellaExportNonAjax")
        CommandLink commandLinkNonAjax;

        @FindBy(id = "form:excellaExportAjax")
        CommandLink commandLinkAjax;

        @FindBy(id = "form:excellaExportDataFormatOverride")
        CommandLink commandLinkDataFormatOverride;

        @FindBy(id = "form:excellaExportColumnValueSeparatorNonAjax")
        CommandLink commandLinkColumnValueSeparatorNonAjax;

        @FindBy(id = "form:excellaExportColumnValueSeparatorAjax")
        CommandLink commandLinkColumnValueSeparatorAjax;

        @Override
        public String getLocation() {
            return "ui/data/datatable/basic.xhtml";
        }

    }

}
