package net.bis5.excella.primefaces.exporter;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

class ListenerHolderTest {

    @Test
    void preservesRegistrationOrderWithinEachPhase() {
        ListenerHolder holder = new ListenerHolder();
        NoopReportProcessListener first = new NoopReportProcessListener();
        NoopReportProcessListener second = new NoopReportProcessListener();
        NoopReportProcessListener third = new NoopReportProcessListener();
        NoopReportProcessListener fourth = new NoopReportProcessListener();
        holder.addPreBookParseListener(first);
        holder.addPreBookParseListener(second);
        holder.addPreSheetParseListener(second);
        holder.addPreSheetParseListener(first);
        holder.addPostSheetParseListener(third);
        holder.addPostSheetParseListener(fourth);
        holder.addPostBookParseListener(fourth);
        holder.addPostBookParseListener(third);

        RecordingReportProcessor processor = new RecordingReportProcessor();
        holder.applyListeners(processor);

        assertEquals(List.of(first, second), processor.preBook);
        assertEquals(List.of(second, first), processor.preSheet);
        assertEquals(List.of(third, fourth), processor.postSheet);
        assertEquals(List.of(fourth, third), processor.postBook);
    }

    @Test
    void clearRemovesAllListeners() {
        ListenerHolder holder = new ListenerHolder();
        NoopReportProcessListener listener = new NoopReportProcessListener();
        holder.addPreBookParseListener(listener);
        holder.addPreSheetParseListener(listener);
        holder.addPostSheetParseListener(listener);
        holder.addPostBookParseListener(listener);
        holder.addReportProcessListener(listener);

        holder.clear();

        RecordingReportProcessor processor = new RecordingReportProcessor();
        holder.applyListeners(processor);
        assertEquals(List.of(), processor.preBook);
        assertEquals(List.of(), processor.preSheet);
        assertEquals(List.of(), processor.postSheet);
        assertEquals(List.of(), processor.postBook);
        assertEquals(List.of(), holder.getReportProcessListeners());
    }
}
