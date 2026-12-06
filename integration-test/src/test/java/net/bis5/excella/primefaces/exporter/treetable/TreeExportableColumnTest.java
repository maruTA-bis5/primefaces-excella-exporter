package net.bis5.excella.primefaces.exporter.treetable;

import static net.bis5.excella.primefaces.exporter.Assertions.assertBlankCells;
import static net.bis5.excella.primefaces.exporter.Assertions.assertCell;
import static net.bis5.excella.primefaces.exporter.Assertions.assertExportArea;
import static net.bis5.excella.primefaces.exporter.Assertions.assertHeaderCell;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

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
import org.primefaces.model.TreeNode;
import org.primefaces.selenium.AbstractPrimePage;
import org.primefaces.selenium.AbstractPrimePageTest;
import org.primefaces.selenium.PrimeSelenium;
import org.primefaces.selenium.component.CommandLink;
import org.primefaces.showcase.view.data.treetable.BasicView;
import org.primefaces.showcase.view.data.treetable.BasicView.DataTypeCheck;

import net.bis5.excella.primefaces.exporter.Download;
import net.bis5.excella.primefaces.exporter.TakeScreenShotAfterFailure;
import net.bis5.excella.primefaces.exporter.ValueType;

@ExtendWith(TakeScreenShotAfterFailure.class)
class TreeExportableColumnTest extends AbstractPrimePageTest {

    @Test
    void exportExcellaAjax(Page page) throws EncryptedDocumentException, IOException {
        BasicView backingBean = new BasicView();
        backingBean.initialize();
        TreeNode<DataTypeCheck> parentNode = backingBean.getRoot().getChildren().get(0);
        TreeNode<DataTypeCheck> childNode = parentNode.getChildren().get(0);

        DataTypeCheck parentRecord = (DataTypeCheck) parentNode.getData();
        DataTypeCheck childRecord = (DataTypeCheck) childNode.getData();

        CommandLink link = page.commandLinkAjax;
        link.click();
        PrimeSelenium.wait(1000);

        assertFileContent(parentRecord, childRecord, "exportable-tt-cars-ajax.xlsx", false);
    }

    @Test
    void exportExcellaNonAjax(Page page) throws EncryptedDocumentException, IOException {
        BasicView backingBean = new BasicView();
        backingBean.initialize();
        TreeNode<DataTypeCheck> parentNode = backingBean.getRoot().getChildren().get(0);
        TreeNode<DataTypeCheck> childNode = parentNode.getChildren().get(0);

        DataTypeCheck parentRecord = (DataTypeCheck) parentNode.getData();
        DataTypeCheck childRecord = (DataTypeCheck) childNode.getData();

        CommandLink link = page.commandLinkNonAjax;
        link.getRoot().click();

        assertFileContent(parentRecord, childRecord, "exportable-tt-cars-non-ajax.xlsx", false);
    }

    @Test
    void exportExcellaAjaxVisibleOnly(Page page) throws EncryptedDocumentException, IOException {
        BasicView backingBean = new BasicView();
        backingBean.initialize();
        TreeNode<DataTypeCheck> parentNode = backingBean.getRoot().getChildren().get(0);
        TreeNode<DataTypeCheck> childNode = parentNode.getChildren().get(0);

        DataTypeCheck parentRecord = (DataTypeCheck) parentNode.getData();
        DataTypeCheck childRecord = (DataTypeCheck) childNode.getData();

        CommandLink link = page.commandLinkAjaxVisibleOnly;
        link.click();
        PrimeSelenium.wait(1000);

        assertFileContent(parentRecord, childRecord, "exportable-tt-cars-ajax-visible.xlsx", true);
    }

    @Test
    void exportExcellaNonAjaxVisibleOnly(Page page) throws EncryptedDocumentException, IOException {
        BasicView backingBean = new BasicView();
        backingBean.initialize();
        TreeNode<DataTypeCheck> parentNode = backingBean.getRoot().getChildren().get(0);
        TreeNode<DataTypeCheck> childNode = parentNode.getChildren().get(0);

        DataTypeCheck parentRecord = (DataTypeCheck) parentNode.getData();
        DataTypeCheck childRecord = (DataTypeCheck) childNode.getData();

        CommandLink link = page.commandLinkNonAjaxVisibleOnly;
        link.getRoot().click();

        assertFileContent(parentRecord, childRecord, "exportable-tt-cars-non-ajax-visible.xlsx", true);
    }

    @Test
    void exportExcellaAjaxNoHeader(Page page) throws EncryptedDocumentException, IOException {
        BasicView backingBean = new BasicView();
        backingBean.initialize();
        TreeNode<DataTypeCheck> parentNode = backingBean.getRoot().getChildren().get(0);
        DataTypeCheck parentRecord = (DataTypeCheck) parentNode.getData();
        DataTypeCheck childRecord = (DataTypeCheck) parentNode.getChildren().get(0).getData();

        page.commandLinkAjaxNoHeader.click();
        PrimeSelenium.wait(1000);

        assertFileContentWithHeaderFooterOptions(parentRecord, childRecord, "exportable-tt-cars-ajax-no-header.xlsx", false, true);
    }

    @Test
    void exportExcellaNonAjaxNoHeader(Page page) throws EncryptedDocumentException, IOException {
        BasicView backingBean = new BasicView();
        backingBean.initialize();
        TreeNode<DataTypeCheck> parentNode = backingBean.getRoot().getChildren().get(0);
        DataTypeCheck parentRecord = (DataTypeCheck) parentNode.getData();
        DataTypeCheck childRecord = (DataTypeCheck) parentNode.getChildren().get(0).getData();

        page.commandLinkNonAjaxNoHeader.getRoot().click();

        assertFileContentWithHeaderFooterOptions(parentRecord, childRecord, "exportable-tt-cars-non-ajax-no-header.xlsx", false, true);
    }

    @Test
    void exportExcellaAjaxNoFooter(Page page) throws EncryptedDocumentException, IOException {
        BasicView backingBean = new BasicView();
        backingBean.initialize();
        TreeNode<DataTypeCheck> parentNode = backingBean.getRoot().getChildren().get(0);
        DataTypeCheck parentRecord = (DataTypeCheck) parentNode.getData();
        DataTypeCheck childRecord = (DataTypeCheck) parentNode.getChildren().get(0).getData();

        page.commandLinkAjaxNoFooter.click();
        PrimeSelenium.wait(1000);

        assertFileContentWithHeaderFooterOptions(parentRecord, childRecord, "exportable-tt-cars-ajax-no-footer.xlsx", true, false);
    }

    @Test
    void exportExcellaNonAjaxNoFooter(Page page) throws EncryptedDocumentException, IOException {
        BasicView backingBean = new BasicView();
        backingBean.initialize();
        TreeNode<DataTypeCheck> parentNode = backingBean.getRoot().getChildren().get(0);
        DataTypeCheck parentRecord = (DataTypeCheck) parentNode.getData();
        DataTypeCheck childRecord = (DataTypeCheck) parentNode.getChildren().get(0).getData();

        page.commandLinkNonAjaxNoFooter.getRoot().click();

        assertFileContentWithHeaderFooterOptions(parentRecord, childRecord, "exportable-tt-cars-non-ajax-no-footer.xlsx", true, false);
    }

    @Test
    void exportExcellaAjaxNoHeaderFooter(Page page) throws EncryptedDocumentException, IOException {
        BasicView backingBean = new BasicView();
        backingBean.initialize();
        TreeNode<DataTypeCheck> parentNode = backingBean.getRoot().getChildren().get(0);
        DataTypeCheck parentRecord = (DataTypeCheck) parentNode.getData();
        DataTypeCheck childRecord = (DataTypeCheck) parentNode.getChildren().get(0).getData();

        page.commandLinkAjaxNoHeaderFooter.click();
        PrimeSelenium.wait(1000);

        assertFileContentWithHeaderFooterOptions(parentRecord, childRecord, "exportable-tt-cars-ajax-no-header-footer.xlsx", false, false);
    }

    @Test
    void exportExcellaNonAjaxNoHeaderFooter(Page page) throws EncryptedDocumentException, IOException {
        BasicView backingBean = new BasicView();
        backingBean.initialize();
        TreeNode<DataTypeCheck> parentNode = backingBean.getRoot().getChildren().get(0);
        DataTypeCheck parentRecord = (DataTypeCheck) parentNode.getData();
        DataTypeCheck childRecord = (DataTypeCheck) parentNode.getChildren().get(0).getData();

        page.commandLinkNonAjaxNoHeaderFooter.getRoot().click();

        assertFileContentWithHeaderFooterOptions(parentRecord, childRecord, "exportable-tt-cars-non-ajax-no-header-footer.xlsx", false, false);
    }

    private void assertFileContentWithHeaderFooterOptions(DataTypeCheck parentRecord, DataTypeCheck childRecord, String outputFileName, boolean exportHeader, boolean exportFooter) throws EncryptedDocumentException, IOException {
        Path localFile = Download.downloadFileToLocal(outputFileName);
        try (Workbook workbook = WorkbookFactory.create(localFile.toFile(), null, true)) {
            Sheet sheet = workbook.getSheetAt(0);
            List<String> headers = Arrays.asList("String", "invisible", "j.u.Date (date)");

            Row headerRow = sheet.getRow(0);
            Row parentNodeRow = sheet.getRow(1);
            Row childNodeRow = sheet.getRow(2);
            Row footerRow = sheet.getRow(3);

            assertAll(
                () -> {
                    if (exportHeader) {
                        for (int i = 0; i < headers.size(); i++) {
                            assertHeaderCell(i, headerRow.getCell(i), headers.get(i));
                        }
                    } else {
                        assertBlankCells("Header row", headerRow, 0, headers.size() - 1);
                    }
                },
                () -> assertAll("Parent node row",
                    () -> assertEquals(0, parentNodeRow.getCell(0).getCellStyle().getIndention(), "indention"),
                    () -> assertCell("String cell", parentNodeRow.getCell(0), CellType.STRING, ValueType.STRING, parentRecord.getStringProperty(), Cell::getStringCellValue),
                    () -> assertCell("invisible cell", parentNodeRow.getCell(1), CellType.STRING, ValueType.STRING, "invisible cell", Cell::getStringCellValue),
                    () -> assertCell("Date cell", parentNodeRow.getCell(2), CellType.NUMERIC, ValueType.DATE, parentRecord.getDateProperty(), Cell::getDateCellValue)
                ),
                () -> assertAll("Child node row",
                    () -> assertEquals(1, childNodeRow.getCell(0).getCellStyle().getIndention(), "indention"),
                    () -> assertCell("String cell", childNodeRow.getCell(0), CellType.STRING, ValueType.STRING, childRecord.getStringProperty(), Cell::getStringCellValue),
                    () -> assertCell("invisible cell", childNodeRow.getCell(1), CellType.STRING, ValueType.STRING, "invisible cell", Cell::getStringCellValue),
                    () -> assertCell("Date cell", childNodeRow.getCell(2), CellType.NUMERIC, ValueType.DATE, childRecord.getDateProperty(), Cell::getDateCellValue)
                ),
                () -> {
                    if (exportFooter) {
                        for (int i = 0; i < headers.size(); i++) {
                            assertHeaderCell(i, footerRow.getCell(i), headers.get(i));
                        }
                    } else {
                        assertBlankCells("Footer row", footerRow, 0, headers.size() - 1);
                    }
                },
                () -> assertExportArea(sheet, 0, 3, 0, headers.size() - 1)
            );
        }
    }

    private void assertFileContent(DataTypeCheck parentRecord, DataTypeCheck childRecord, String outputFileName, boolean visibleOnly) throws EncryptedDocumentException, IOException {
        Path localFile = Download.downloadFileToLocal(outputFileName);
        try (Workbook workbook = WorkbookFactory.create(localFile.toFile(), null, true)) {
            Sheet sheet = workbook.getSheetAt(0);
            List<String> headers = visibleOnly ? Arrays.asList("String", "j.u.Date (date)") : Arrays.asList("String", "invisible", "j.u.Date (date)");

            Row headerRow = sheet.getRow(0);
            Row parentNodeRow = sheet.getRow(1);
            Row childNodeRow = sheet.getRow(2);
            Row footerRow = sheet.getRow(3);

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
                () -> {
                    List<Executable> assertions = new ArrayList<>();
                    assertions.add(() -> assertEquals(0, parentNodeRow.getCell(0).getCellStyle().getIndention(), "indention"));
                    var idx = new AtomicInteger();
                    assertions.add(() -> assertCell("String cell", parentNodeRow.getCell(idx.getAndIncrement()), CellType.STRING, ValueType.STRING, parentRecord.getStringProperty(), Cell::getStringCellValue));
                    if (!visibleOnly) {
                        assertions.add(() -> assertCell("invisible cell", parentNodeRow.getCell(idx.getAndIncrement()), CellType.STRING, ValueType.STRING, "invisible cell", Cell::getStringCellValue));
                    }
                    assertions.add(() -> assertCell("Date cell", parentNodeRow.getCell(idx.getAndIncrement()), CellType.NUMERIC, ValueType.DATE, parentRecord.getDateProperty(), Cell::getDateCellValue));
                    assertAll("Parent node row", assertions.toArray(Executable[]::new));
                },
                () -> {
                    List<Executable> assertions = new ArrayList<>();
                    assertions.add(() -> assertEquals(1, childNodeRow.getCell(0).getCellStyle().getIndention(), "indention"));
                    var idx = new AtomicInteger();
                    assertions.add(() -> assertCell("String cell", childNodeRow.getCell(idx.getAndIncrement()), CellType.STRING, ValueType.STRING, childRecord.getStringProperty(), Cell::getStringCellValue));
                    if (!visibleOnly) {
                        assertions.add(() -> assertCell("invisible cell", childNodeRow.getCell(idx.getAndIncrement()), CellType.STRING, ValueType.STRING, "invisible cell", Cell::getStringCellValue));
                    }
                    assertions.add(() -> assertCell("Date cell", childNodeRow.getCell(idx.getAndIncrement()), CellType.NUMERIC, ValueType.DATE, childRecord.getDateProperty(), Cell::getDateCellValue));
                    assertAll("Child node row", assertions.toArray(Executable[]::new));
                },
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
                () -> assertExportArea(sheet, 0, 3, 0, headers.size() - 1)
            );
        }
    }

    public static class Page extends AbstractPrimePage {

        @FindBy(id = "form:excellaExportNonAjax")
        CommandLink commandLinkNonAjax;

        @FindBy(id = "form:excellaExportAjax")
        CommandLink commandLinkAjax;

        @FindBy(id = "form:excellaExportNonAjaxVisibleOnly")
        CommandLink commandLinkNonAjaxVisibleOnly;

        @FindBy(id = "form:excellaExportAjaxVisibleOnly")
        CommandLink commandLinkAjaxVisibleOnly;

        @FindBy(id = "form:excellaExportNonAjaxNoHeader")
        CommandLink commandLinkNonAjaxNoHeader;

        @FindBy(id = "form:excellaExportAjaxNoHeader")
        CommandLink commandLinkAjaxNoHeader;

        @FindBy(id = "form:excellaExportNonAjaxNoFooter")
        CommandLink commandLinkNonAjaxNoFooter;

        @FindBy(id = "form:excellaExportAjaxNoFooter")
        CommandLink commandLinkAjaxNoFooter;

        @FindBy(id = "form:excellaExportNonAjaxNoHeaderFooter")
        CommandLink commandLinkNonAjaxNoHeaderFooter;

        @FindBy(id = "form:excellaExportAjaxNoHeaderFooter")
        CommandLink commandLinkAjaxNoHeaderFooter;

        @Override
        public String getLocation() {
            return "ui/data/treetable/exportable.xhtml";
        }

    }

}
