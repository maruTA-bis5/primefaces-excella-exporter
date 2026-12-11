package net.bis5.excella.primefaces.exporter.treetable;

import static net.bis5.excella.primefaces.exporter.Assertions.assertHeaderCell;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Path;

import org.apache.poi.EncryptedDocumentException;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.openqa.selenium.support.FindBy;
import org.primefaces.selenium.AbstractPrimePage;
import org.primefaces.selenium.AbstractPrimePageTest;
import org.primefaces.selenium.PrimeSelenium;
import org.primefaces.selenium.component.CommandLink;

import net.bis5.excella.primefaces.exporter.Download;
import net.bis5.excella.primefaces.exporter.TakeScreenShotAfterFailure;

/**
 * GitHub issue #50: header/footer facets whose text refers to a ui:param variable are exported as blank.
 */
@ExtendWith(TakeScreenShotAfterFailure.class)
class TreeUiParamFacetTest extends AbstractPrimePageTest {

    @Test
    void exportExcellaAjax(Page page) throws EncryptedDocumentException, IOException {
        page.commandLinkAjax.click();
        PrimeSelenium.wait(1000);

        assertFileContent("tt-ui-param-facet-ajax.xlsx");
    }

    @Test
    void exportExcellaNonAjax(Page page) throws EncryptedDocumentException, IOException {
        page.commandLinkNonAjax.getRoot().click();

        assertFileContent("tt-ui-param-facet-non-ajax.xlsx");
    }

    @Test
    void exportExcellaIncludeAjax(Page page) throws EncryptedDocumentException, IOException {
        page.commandLinkIncludeAjax.click();
        PrimeSelenium.wait(1000);

        assertFileContent("tt-ui-param-facet-include-ajax.xlsx");
    }

    @Test
    void exportExcellaIncludeNonAjax(Page page) throws EncryptedDocumentException, IOException {
        page.commandLinkIncludeNonAjax.getRoot().click();

        assertFileContent("tt-ui-param-facet-include-non-ajax.xlsx");
    }

    private void assertFileContent(String outputFileName) throws EncryptedDocumentException, IOException {
        Path localFile = Download.downloadFileToLocal(outputFileName);
        try (Workbook workbook = WorkbookFactory.create(localFile.toFile(), null, true)) {
            Sheet sheet = workbook.getSheetAt(0);
            Row headerRow = sheet.getRow(0);
            Row dataRow = sheet.getRow(1);
            Row footerRow = sheet.getRow(sheet.getLastRowNum());

            assertAll(
                () -> assertHeaderCell(0, headerRow.getCell(0), "Header Text"),
                () -> assertHeaderCell(1, headerRow.getCell(1), "Header Facet"),
                () -> assertEquals("Cell Text", dataRow.getCell(1).getStringCellValue(), "Data cell"),
                () -> assertEquals("Padded Text", dataRow.getCell(2).getStringCellValue(), "whitespace around an EL value is stripped like in a browser"),
                () -> assertEquals("Padded Text", dataRow.getCell(3).getStringCellValue(), "whitespace around an EL value next to markup is stripped like in a browser"),
                () -> assertEquals("Padded Text", dataRow.getCell(4).getStringCellValue(), "whitespace around an EL value next to a comment is stripped like in a browser"),
                () -> assertEquals("Hello Cell Text", dataRow.getCell(5).getStringCellValue(), "text after a component inside a link keeps its separating space"),
                () -> assertEquals("Hello World", dataRow.getCell(6).getStringCellValue(), "literal text after a component inside a link keeps its separating space"),
                () -> assertEquals("Hello Cell Text", dataRow.getCell(7).getStringCellValue(), "multiline link label collapses the whitespace between its children"),
                () -> assertHeaderCell(0, footerRow.getCell(0), "Footer Text"),
                () -> assertHeaderCell(1, footerRow.getCell(1), "Footer Facet")
            );
        }
    }

    public static class Page extends AbstractPrimePage {

        @FindBy(id = "form:excellaExportNonAjax")
        CommandLink commandLinkNonAjax;

        @FindBy(id = "form:excellaExportAjax")
        CommandLink commandLinkAjax;

        @FindBy(id = "form:excellaExportIncludeNonAjax")
        CommandLink commandLinkIncludeNonAjax;

        @FindBy(id = "form:excellaExportIncludeAjax")
        CommandLink commandLinkIncludeAjax;

        @Override
        public String getLocation() {
            return "ui/data/treetable/uiParamFacet.xhtml";
        }
    }
}
