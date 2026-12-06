package net.bis5.excella.primefaces.exporter;

import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.bbreak.excella.core.SheetData;
import org.bbreak.excella.core.SheetParser;
import org.bbreak.excella.reports.listener.ReportProcessListener;
import org.bbreak.excella.reports.model.ReportBook;

/** Test double listener that does nothing. */
class NoopReportProcessListener implements ReportProcessListener {
    @Override
    public void preBookParse(Workbook workbook, ReportBook reportBook) {
        // noop
    }

    @Override
    public void preParse(Sheet sheet, SheetParser sheetParser) {
        // noop
    }

    @Override
    public void postParse(Sheet sheet, SheetParser sheetParser, SheetData sheetData) {
        // noop
    }

    @Override
    public void postBookParse(Workbook workbook, ReportBook reportBook) {
        // noop
    }
}
