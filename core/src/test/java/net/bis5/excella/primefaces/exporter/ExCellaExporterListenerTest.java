package net.bis5.excella.primefaces.exporter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.bbreak.excella.reports.listener.ReportProcessListener;
import org.junit.jupiter.api.Test;

class ExCellaExporterListenerTest {

    @Test
    void dataTableAddListenerRegistersListenerInAllPhases() {
        assertAddListenerRegistersInAllPhases(new DataTableExcellaExporter());
    }

    @Test
    void treeTableAddListenerRegistersListenerInAllPhases() {
        assertAddListenerRegistersInAllPhases(new TreeTableExcellaExporter());
    }

    @Test
    void dataTableResetClearsListeners() {
        assertResetClearsListeners(new DataTableExcellaExporter());
    }

    @Test
    void treeTableResetClearsListeners() {
        assertResetClearsListeners(new TreeTableExcellaExporter());
    }

    @Test
    @SuppressWarnings("removal")
    void dataTableGetListenersReturnsOnlyAddListenerRegistrationsInOrder() {
        DataTableExcellaExporter exporter = new DataTableExcellaExporter();
        NoopReportProcessListener first = new NoopReportProcessListener();
        NoopReportProcessListener second = new NoopReportProcessListener();
        exporter.addListener(first);
        exporter.addPreBookParseListener(new NoopReportProcessListener());
        exporter.addListener(second);

        assertEquals(List.of(first, second), exporter.getListeners());
        List<ReportProcessListener> listeners = exporter.getListeners();
        assertThrows(UnsupportedOperationException.class, () -> listeners.add(first));
        exporter.reset();
        assertEquals(List.of(), exporter.getListeners());
    }

    @Test
    @SuppressWarnings("removal")
    void treeTableGetListenersReturnsOnlyAddListenerRegistrationsInOrder() {
        TreeTableExcellaExporter exporter = new TreeTableExcellaExporter();
        NoopReportProcessListener first = new NoopReportProcessListener();
        NoopReportProcessListener second = new NoopReportProcessListener();
        exporter.addListener(first);
        exporter.addPostBookParseListener(new NoopReportProcessListener());
        exporter.addListener(second);

        assertEquals(List.of(first, second), exporter.getListeners());
        List<ReportProcessListener> listeners = exporter.getListeners();
        assertThrows(UnsupportedOperationException.class, () -> listeners.add(first));
        exporter.reset();
        assertEquals(List.of(), exporter.getListeners());
    }

    private static void assertAddListenerRegistersInAllPhases(ExCellaExporter<?> exporter) {
        NoopReportProcessListener listener = new NoopReportProcessListener();
        exporter.addListener(listener);

        RecordingReportProcessor processor = new RecordingReportProcessor();
        exporter.applyListeners(processor);

        assertEquals(List.of(listener), processor.preBook);
        assertEquals(List.of(listener), processor.preSheet);
        assertEquals(List.of(listener), processor.postSheet);
        assertEquals(List.of(listener), processor.postBook);
    }

    private static void assertResetClearsListeners(ExCellaExporter<?> exporter) {
        exporter.addListener(new NoopReportProcessListener());

        exporter.reset();

        RecordingReportProcessor processor = new RecordingReportProcessor();
        exporter.applyListeners(processor);
        assertEquals(List.of(), processor.preBook);
        assertEquals(List.of(), processor.preSheet);
        assertEquals(List.of(), processor.postSheet);
        assertEquals(List.of(), processor.postBook);
    }
}
