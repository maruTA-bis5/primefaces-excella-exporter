package net.bis5.excella.primefaces.exporter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.bbreak.excella.core.SheetData;
import org.bbreak.excella.core.SheetParser;
import org.bbreak.excella.core.listener.PostSheetParseListener;
import org.bbreak.excella.core.listener.PreSheetParseListener;
import org.bbreak.excella.reports.listener.PostBookParseListener;
import org.bbreak.excella.reports.listener.PreBookParseListener;
import org.bbreak.excella.reports.listener.ReportProcessListener;
import org.bbreak.excella.reports.model.ReportBook;
import org.bbreak.excella.reports.processor.ReportProcessor;
import org.junit.jupiter.api.Test;

class ListenerHolderTest {

    /** Records the listeners registered per phase. */
    private static class RecordingProcessor extends ReportProcessor {
        final List<Object> preBook = new ArrayList<>();
        final List<Object> preSheet = new ArrayList<>();
        final List<Object> postSheet = new ArrayList<>();
        final List<Object> postBook = new ArrayList<>();

        @Override
        public void addListener(PreBookParseListener listener) {
            preBook.add(listener);
        }

        @Override
        public void addListener(PreSheetParseListener listener) {
            preSheet.add(listener);
        }

        @Override
        public void addListener(PostSheetParseListener listener) {
            postSheet.add(listener);
        }

        @Override
        public void addListener(PostBookParseListener listener) {
            postBook.add(listener);
        }

        boolean isEmpty() {
            return preBook.isEmpty() && preSheet.isEmpty() && postSheet.isEmpty() && postBook.isEmpty();
        }
    }

    private static class NoopListener implements ReportProcessListener {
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

    @Test
    void preservesRegistrationOrderWithinEachPhase() {
        ListenerHolder holder = new ListenerHolder();
        NoopListener first = new NoopListener();
        NoopListener second = new NoopListener();
        NoopListener third = new NoopListener();
        NoopListener fourth = new NoopListener();
        holder.addPreBookParseListener(first);
        holder.addPreBookParseListener(second);
        holder.addPreSheetParseListener(second);
        holder.addPreSheetParseListener(first);
        holder.addPostSheetParseListener(third);
        holder.addPostSheetParseListener(fourth);
        holder.addPostBookParseListener(fourth);
        holder.addPostBookParseListener(third);

        RecordingProcessor processor = new RecordingProcessor();
        holder.applyListeners(processor);

        assertEquals(Arrays.asList(first, second), processor.preBook);
        assertEquals(Arrays.asList(second, first), processor.preSheet);
        assertEquals(Arrays.asList(third, fourth), processor.postSheet);
        assertEquals(Arrays.asList(fourth, third), processor.postBook);
    }

    @Test
    void addListenerRegistersListenerInAllPhases() {
        DataTableExcellaExporter exporter = new DataTableExcellaExporter();
        NoopListener listener = new NoopListener();
        exporter.addListener(listener);

        RecordingProcessor processor = new RecordingProcessor();
        exporter.applyListeners(processor);

        assertEquals(Arrays.<Object>asList(listener), processor.preBook);
        assertEquals(Arrays.<Object>asList(listener), processor.preSheet);
        assertEquals(Arrays.<Object>asList(listener), processor.postSheet);
        assertEquals(Arrays.<Object>asList(listener), processor.postBook);
    }

    @Test
    void clearRemovesAllListeners() {
        ListenerHolder holder = new ListenerHolder();
        NoopListener listener = new NoopListener();
        holder.addPreBookParseListener(listener);
        holder.addPreSheetParseListener(listener);
        holder.addPostSheetParseListener(listener);
        holder.addPostBookParseListener(listener);

        holder.clear();

        RecordingProcessor processor = new RecordingProcessor();
        holder.applyListeners(processor);
        assertTrue(processor.isEmpty());
    }

    @Test
    void resetClearsListenersOfExporters() {
        DataTableExcellaExporter dataTable = new DataTableExcellaExporter();
        dataTable.addListener(new NoopListener());
        dataTable.reset();
        RecordingProcessor dataTableProcessor = new RecordingProcessor();
        dataTable.applyListeners(dataTableProcessor);
        assertTrue(dataTableProcessor.isEmpty());

        TreeTableExcellaExporter treeTable = new TreeTableExcellaExporter();
        treeTable.addListener(new NoopListener());
        treeTable.reset();
        RecordingProcessor treeTableProcessor = new RecordingProcessor();
        treeTable.applyListeners(treeTableProcessor);
        assertTrue(treeTableProcessor.isEmpty());
    }
}
