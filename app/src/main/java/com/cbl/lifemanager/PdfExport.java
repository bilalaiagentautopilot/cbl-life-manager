package com.cbl.lifemanager;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;

/**
 * Builds a clean A4 PDF with the platform PdfDocument API, so print and share need no library.
 * One report is a title, a subtitle, a table and a footer line.
 */
final class PdfExport {

    private static final int PAGE_WIDTH = 595;
    private static final int PAGE_HEIGHT = 842;
    private static final int MARGIN = 40;
    private static final int ROW_HEIGHT = 20;
    private static final int BOTTOM = PAGE_HEIGHT - MARGIN - 24;

    private static final int INK = Color.rgb(24, 32, 38);
    private static final int MUTED = Color.rgb(110, 122, 132);
    private static final int RULE = Color.rgb(222, 228, 232);

    static final class Report {
        String title = "";
        String subtitle = "";
        String footer = "";
        String[] columns = new String[0];
        /** Relative widths, one per column. Missing entries count as 1. */
        float[] widths = new float[0];
        final ArrayList<String[]> rows = new ArrayList<>();

        void row(String... cells) {
            rows.add(cells);
        }
    }

    private PdfExport() {
    }

    /** @return the finished file, or null when the phone refused to write it. */
    static File write(Context context, String fileName, Report report) {
        if (report == null) {
            return null;
        }
        PdfDocument document = new PdfDocument();
        PdfDocument.Page page = null;
        FileOutputStream output = null;
        try {
            Paint titlePaint = paint(20f, Typeface.BOLD, INK);
            Paint subPaint = paint(11f, Typeface.NORMAL, MUTED);
            Paint headPaint = paint(10f, Typeface.BOLD, INK);
            Paint cellPaint = paint(10f, Typeface.NORMAL, INK);
            Paint footPaint = paint(9f, Typeface.NORMAL, MUTED);
            Paint rulePaint = new Paint();
            rulePaint.setColor(RULE);
            rulePaint.setStrokeWidth(0.7f);

            int pageNumber = 1;
            page = document.startPage(info(pageNumber));
            Canvas canvas = page.getCanvas();
            int y = MARGIN + 18;

            canvas.drawText(report.title, MARGIN, y, titlePaint);
            y += 20;
            if (report.subtitle != null && !report.subtitle.isEmpty()) {
                canvas.drawText(report.subtitle, MARGIN, y, subPaint);
                y += 18;
            }
            y += 6;
            y = drawHeader(canvas, report, headPaint, rulePaint, y);

            float[] xs = columnStarts(report);
            for (String[] row : report.rows) {
                if (y + ROW_HEIGHT > BOTTOM) {
                    drawFooter(canvas, report.footer, footPaint, PAGE_HEIGHT - MARGIN);
                    document.finishPage(page);
                    pageNumber++;
                    page = document.startPage(info(pageNumber));
                    canvas = page.getCanvas();
                    y = MARGIN + 18;
                    canvas.drawText(report.title, MARGIN, y, subPaint);
                    y += 16;
                    y = drawHeader(canvas, report, headPaint, rulePaint, y);
                }
                if (row.length == 1) {
                    // A one-cell row is a section heading, so it spans the whole table width.
                    canvas.drawText(fit(row[0], headPaint, PAGE_WIDTH - 2f * MARGIN),
                            MARGIN, y, headPaint);
                    y += ROW_HEIGHT;
                    continue;
                }
                for (int c = 0; c < row.length && c < xs.length; c++) {
                    String text = fit(row[c], cellPaint, columnWidth(report, c));
                    canvas.drawText(text, xs[c], y, cellPaint);
                }
                y += ROW_HEIGHT;
                canvas.drawLine(MARGIN, y - 14, PAGE_WIDTH - MARGIN, y - 14, rulePaint);
            }

            drawFooter(canvas, report.footer, footPaint, y + 14);
            document.finishPage(page);
            page = null;

            File file = new File(context.getCacheDir(), fileName);
            output = new FileOutputStream(file);
            document.writeTo(output);
            output.flush();
            return file;
        } catch (IOException failure) {
            Warn.log("PdfExport.write", failure);
            return null;
        } catch (RuntimeException failure) {
            Warn.log("PdfExport.write", failure);
            return null;
        } finally {
            if (page != null) {
                document.finishPage(page);
            }
            document.close();
            if (output != null) {
                try {
                    output.close();
                } catch (IOException ignored) {
                }
            }
        }
    }

    /** The footer may hold several lines; newlines draw on separate lines above the bottom margin. */
    private static void drawFooter(Canvas canvas, String footer, Paint paint, int y) {
        if (footer == null || footer.isEmpty()) {
            return;
        }
        String[] lines = footer.split("\n");
        int lineHeight = 12;
        int top = Math.min(y, PAGE_HEIGHT - MARGIN - lineHeight * (lines.length - 1));
        for (int i = 0; i < lines.length; i++) {
            canvas.drawText(lines[i], MARGIN, top + i * lineHeight, paint);
        }
    }

    private static PdfDocument.PageInfo info(int number) {
        return new PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, number).create();
    }

    private static int drawHeader(Canvas canvas, Report report, Paint headPaint, Paint rulePaint,
                                  int y) {
        float[] xs = columnStarts(report);
        for (int c = 0; c < report.columns.length && c < xs.length; c++) {
            canvas.drawText(fit(report.columns[c], headPaint, columnWidth(report, c)), xs[c], y,
                    headPaint);
        }
        y += 6;
        canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, rulePaint);
        return y + 16;
    }

    private static float[] columnStarts(Report report) {
        float[] xs = new float[report.columns.length];
        float x = MARGIN;
        for (int c = 0; c < xs.length; c++) {
            xs[c] = x;
            x += columnWidth(report, c) + 10;
        }
        return xs;
    }

    private static float totalWeight(Report report) {
        float total = 0;
        for (int c = 0; c < report.columns.length; c++) {
            total += weight(report, c);
        }
        return total <= 0 ? 1 : total;
    }

    private static float weight(Report report, int column) {
        return report.widths != null && column < report.widths.length && report.widths[column] > 0
                ? report.widths[column] : 1f;
    }

    private static float columnWidth(Report report, int column) {
        float usable = PAGE_WIDTH - 2f * MARGIN - 10f * (report.columns.length - 1);
        return usable * weight(report, column) / totalWeight(report);
    }

    private static String fit(String text, Paint paint, float width) {
        String value = text == null ? "" : text;
        if (paint.measureText(value) <= width) {
            return value;
        }
        int count = paint.breakText(value, true, width - paint.measureText("…"), null);
        return value.substring(0, Math.max(count, 0)) + "…";
    }

    private static Paint paint(float size, int style, int color) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setTextSize(size);
        paint.setTypeface(Typeface.create(Typeface.SANS_SERIF, style));
        paint.setColor(color);
        return paint;
    }
}
