package net.bis5.excella.primefaces.exporter;

import java.util.ArrayList;
import java.util.List;

import org.bbreak.excella.core.listener.PostSheetParseListener;
import org.bbreak.excella.core.listener.PreSheetParseListener;
import org.bbreak.excella.reports.listener.PostBookParseListener;
import org.bbreak.excella.reports.listener.PreBookParseListener;
import org.bbreak.excella.reports.processor.ReportProcessor;

/** Test double that records the listeners registered per phase. */
class RecordingReportProcessor extends ReportProcessor {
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
}
