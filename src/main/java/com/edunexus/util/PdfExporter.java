package com.edunexus.util;

import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import java.awt.Color;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Creates PDF reports and receipts using OpenPDF. */
public final class PdfExporter {
    private static final Color PRIMARY = new Color(0x4F, 0x46, 0xE5);
    private static final Color STRIPE = new Color(0xF3, 0xF4, 0xFB);

    private PdfExporter() { }

    /** A table report: title, generated time, header row and data rows. */
    public static void exportTable(File file, String title, List<String> headers, List<List<String>> rows) {
        Document doc = new Document(headers.size() > 6 ? PageSize.A4.rotate() : PageSize.A4, 36, 36, 40, 36);
        try (FileOutputStream out = new FileOutputStream(file)) {
            PdfWriter.getInstance(doc, out);
            doc.open();
            doc.add(new Paragraph(title, FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18, PRIMARY)));
            doc.add(new Paragraph("EduNexus  |  Generated on "
                    + LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm")),
                    FontFactory.getFont(FontFactory.HELVETICA, 9, Color.GRAY)));
            doc.add(Chunk.NEWLINE);

            Font headFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Color.WHITE);
            Font bodyFont = FontFactory.getFont(FontFactory.HELVETICA, 9, Color.BLACK);
            PdfPTable table = new PdfPTable(headers.size());
            table.setWidthPercentage(100);
            for (String h : headers) {
                PdfPCell cell = new PdfPCell(new Phrase(h, headFont));
                cell.setBackgroundColor(PRIMARY);
                cell.setPadding(6);
                table.addCell(cell);
            }
            table.setHeaderRows(1);
            int r = 0;
            for (List<String> row : rows) {
                for (String v : row) {
                    PdfPCell cell = new PdfPCell(new Phrase(v == null ? "" : v, bodyFont));
                    cell.setPadding(5);
                    if (r % 2 == 1) cell.setBackgroundColor(STRIPE);
                    table.addCell(cell);
                }
                r++;
            }
            doc.add(table);
            doc.add(new Paragraph("\nTotal records: " + rows.size(), bodyFont));
            doc.close();
        } catch (DocumentException | IOException e) {
            throw new AppException("Could not create PDF: " + e.getMessage(), e);
        }
    }

    /** A one-page fee payment receipt. */
    public static void exportReceipt(File file, String receiptNo, String studentName, String studentCode,
                                     String feeTitle, double paidAmount, double totalAmount, LocalDate date) {
        Document doc = new Document(PageSize.A5.rotate(), 40, 40, 36, 36);
        try (FileOutputStream out = new FileOutputStream(file)) {
            PdfWriter.getInstance(doc, out);
            doc.open();
            Paragraph head = new Paragraph("EDUNEXUS", FontFactory.getFont(FontFactory.HELVETICA_BOLD, 22, PRIMARY));
            head.setAlignment(Element.ALIGN_CENTER);
            doc.add(head);
            Paragraph sub = new Paragraph("FEE PAYMENT RECEIPT", FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12));
            sub.setAlignment(Element.ALIGN_CENTER);
            doc.add(sub);
            doc.add(Chunk.NEWLINE);

            Font label = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11);
            Font value = FontFactory.getFont(FontFactory.HELVETICA, 11);
            PdfPTable t = new PdfPTable(2);
            t.setWidthPercentage(90);
            String[][] rows = {
                {"Receipt No", receiptNo},
                {"Date", date.format(DateTimeFormatter.ofPattern("dd MMM yyyy"))},
                {"Student", studentName + " (" + studentCode + ")"},
                {"Fee", feeTitle},
                {"Total fee", String.format("Rs. %.2f", totalAmount)},
                {"Amount paid", String.format("Rs. %.2f", paidAmount)},
                {"Balance", String.format("Rs. %.2f", Math.max(0, totalAmount - paidAmount))}
            };
            for (String[] r : rows) {
                PdfPCell a = new PdfPCell(new Phrase(r[0], label));
                PdfPCell b = new PdfPCell(new Phrase(r[1], value));
                a.setPadding(7);
                b.setPadding(7);
                t.addCell(a);
                t.addCell(b);
            }
            doc.add(t);
            Paragraph foot = new Paragraph("\nThis is a computer generated receipt.",
                    FontFactory.getFont(FontFactory.HELVETICA_OBLIQUE, 9, Color.GRAY));
            foot.setAlignment(Element.ALIGN_CENTER);
            doc.add(foot);
            doc.close();
        } catch (DocumentException | IOException e) {
            throw new AppException("Could not create receipt: " + e.getMessage(), e);
        }
    }
}
