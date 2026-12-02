package net.bis5.excella.primefaces.exporter.datatable;

import static net.bis5.excella.primefaces.exporter.PasswordExportAssertions.assertExport;

import java.io.IOException;
import java.nio.file.Path;

import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.FindBy;
import org.primefaces.selenium.AbstractPrimePage;
import org.primefaces.selenium.AbstractPrimePageTest;
import org.primefaces.selenium.PrimeSelenium;
import org.primefaces.selenium.component.CommandLink;

import net.bis5.excella.primefaces.exporter.Download;
import net.bis5.excella.primefaces.exporter.TakeScreenShotAfterFailure;

@ExtendWith(TakeScreenShotAfterFailure.class)
class DataTablePasswordExportTest extends AbstractPrimePageTest {

    @Test
    void exportsAllRowsWithEachPasswordPolicy(Page page) throws IOException {
        clickAndAssertExport(page.allDefault, "password-datatable-all-default.xlsx", 3, true, "", " ");
        clickAndAssertExport(page.allMasked, "password-datatable-all-masked.xlsx", 3, true, "", " | ");
        clickAndAssertExport(page.allCustom, "password-datatable-all-custom.xlsx", 3, true, "MASKED", " | ");
        clickAndAssertExport(page.allExported, "password-datatable-all-exported.xlsx", 3, false, "", " | ");
    }

    @Test
    void exportsCurrentPageWithEachPasswordPolicy(Page page) throws IOException {
        clickAndAssertExport(page.pageDefault, "password-datatable-page-default.xlsx", 1, true, "", " ");
        clickAndAssertExport(page.pageMasked, "password-datatable-page-masked.xlsx", 1, true, "", " | ");
        clickAndAssertExport(page.pageCustom, "password-datatable-page-custom.xlsx", 1, true, "MASKED", " | ");
        clickAndAssertExport(page.pageExported, "password-datatable-page-exported.xlsx", 1, false, "", " | ");
    }

    @Test
    void exportsSelectedRowsWithEachPasswordPolicy(Page page) throws IOException {
        page.tableBody.findElement(By.cssSelector("tr td:nth-child(2)")).click();
        PrimeSelenium.wait(1000);

        clickAndAssertExport(page.selectionDefault, "password-datatable-selection-default.xlsx", 1, true, "", " ");
        clickAndAssertExport(page.selectionMasked, "password-datatable-selection-masked.xlsx", 1, true, "", " | ");
        clickAndAssertExport(page.selectionCustom, "password-datatable-selection-custom.xlsx", 1, true, "MASKED", " | ");
        clickAndAssertExport(page.selectionExported, "password-datatable-selection-exported.xlsx", 1, false, "", " | ");
    }

    private void clickAndAssertExport(CommandLink link, String fileName, int dataRowCount,
            boolean masked, String replacement, String separator) throws IOException {
        link.getRoot().click();
        Path localFile = Download.downloadFileToLocal(fileName);
        try (Workbook workbook = WorkbookFactory.create(localFile.toFile(), null, true)) {
            assertExport(workbook, "data", dataRowCount, masked, replacement, separator);
        }
    }

    public static class Page extends AbstractPrimePage {

        @FindBy(id = "form:allDefault")
        CommandLink allDefault;

        @FindBy(id = "form:allMasked")
        CommandLink allMasked;

        @FindBy(id = "form:allCustom")
        CommandLink allCustom;

        @FindBy(id = "form:allExported")
        CommandLink allExported;

        @FindBy(id = "form:pageDefault")
        CommandLink pageDefault;

        @FindBy(id = "form:pageMasked")
        CommandLink pageMasked;

        @FindBy(id = "form:pageCustom")
        CommandLink pageCustom;

        @FindBy(id = "form:pageExported")
        CommandLink pageExported;

        @FindBy(id = "form:selectionDefault")
        CommandLink selectionDefault;

        @FindBy(id = "form:selectionMasked")
        CommandLink selectionMasked;

        @FindBy(id = "form:selectionCustom")
        CommandLink selectionCustom;

        @FindBy(id = "form:selectionExported")
        CommandLink selectionExported;

        @FindBy(id = "form:tbl_data")
        WebElement tableBody;

        @Override
        public String getLocation() {
            return "ui/data/datatable/passwordExport.xhtml";
        }
    }
}
