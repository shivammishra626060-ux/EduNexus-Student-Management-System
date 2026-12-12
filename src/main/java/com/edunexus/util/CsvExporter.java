package com.edunexus.util;

import java.io.File;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** Writes a CSV file that opens correctly in Excel. */
public final class CsvExporter {
    private CsvExporter() { }

    public static void export(File file, List<String> headers, List<List<String>> rows) {
        try (PrintWriter out = new PrintWriter(
                new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8))) {
            out.print('\uFEFF'); // byte order mark so Excel reads UTF-8
            out.print(line(headers));
            for (List<String> row : rows) {
                out.print(line(row));
            }
        } catch (IOException e) {
            throw new AppException("Could not write CSV file: " + e.getMessage(), e);
        }
    }

    private static String line(List<String> cells) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < cells.size(); i++) {
            if (i > 0) sb.append(',');
            String v = cells.get(i) == null ? "" : cells.get(i);
            sb.append('"').append(v.replace("\"", "\"\"")).append('"');
        }
        return sb.append("\r\n").toString();
    }
}
