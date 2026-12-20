package com.studentmarketplace.services;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import com.studentmarketplace.repositories.StatisticsRepository.Report;

@Service
public class ReportExport {
    private final Path fontPath;

    public ReportExport(@Value("${MARKETPLACE_PDF_FONT:}") String font) {
        fontPath = Path.of(!font.isBlank() ? font : System.getProperty("os.name").startsWith("Windows")
                ? "C:/Windows/Fonts/arial.ttf" : "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf");
    }

    private String title(Report report) {
        return "VKU Marketplace   |   " + report.from() + "  -  " + report.to();
    }

    public byte[] excel(Report report) throws IOException {
        try (var book = new XSSFWorkbook(); var bytes = new ByteArrayOutputStream()) {
            var bold = book.createFont();
            bold.setBold(true);
            var heading = book.createCellStyle();
            heading.setFont(bold);
            for (var section : report.sections().entrySet()) {
                var sheet = book.createSheet(section.getKey());
                sheet.createRow(0).createCell(0).setCellValue(title(report));
                var headers = sheet.createRow(1);
                if (section.getValue().isEmpty()) {
                    headers.createCell(0).setCellValue("Không có dữ liệu");
                    continue;
                }
                int index = 0;
                for (var key : section.getValue().getFirst().keySet()) {
                    var cell = headers.createCell(index);
                    cell.setCellStyle(heading);
                    cell.setCellValue(key);
                    sheet.setColumnWidth(index++, 28 * 256);
                }
                sheet.createFreezePane(0,2);
                for (var item : section.getValue()) {
                    var row = sheet.createRow(sheet.getLastRowNum()+1);
                    int column = 0;
                    for (Object value : item.values()) {
                        var cell = row.createCell(column++);
                        if (value instanceof Number n) cell.setCellValue(n.doubleValue());
                        else cell.setCellValue(String.valueOf(value));
                    }
                }
            }
            book.write(bytes);
            return bytes.toByteArray();
        }
    }

    private record Line(String text, boolean heading) {}

    public byte[] pdf(Report report) throws IOException {
        if (!Files.isRegularFile(fontPath)) throw new IllegalStateException("Cần cấu hình MARKETPLACE_PDF_FONT.");
        try (var document = new PDDocument(); var bytes = new ByteArrayOutputStream()) {
            var font = PDType0Font.load(document,fontPath.toFile());
            List<Line> lines = new ArrayList<>();
            for (var section : report.sections().entrySet()) {
                lines.add(new Line(section.getKey(),true));
                if (section.getValue().isEmpty()) lines.add(new Line("Không có dữ liệu",false));
                for (var item : section.getValue()) {
                    var line = new StringBuilder();
                    String text = String.join("   |   ",item.entrySet().stream()
                            .map(entry -> entry.getKey() + ": " + entry.getValue()).toList());
                    float width = 0;
                    for (int cp : text.codePoints().toArray()) {
                        String glyph = Character.isISOControl(cp) ? " " : Character.toString(cp);
                        float size;
                        try {
                            size = font.getStringWidth(glyph);
                        } catch (IllegalArgumentException unsupported) {
                            glyph = "?";
                            size = font.getStringWidth(glyph);
                        }
                        if (width + size > 51500) {
                            lines.add(new Line(line.toString(),false));
                            line.setLength(0);
                            width = 0;
                        }
                        width += size;
                        line.append(glyph);
                    }
                    lines.add(new Line(line.toString(),false));
                }
            }
            for (int start=0; start<lines.size(); start+=40) {
                var page = new PDPage(PDRectangle.A4);
                document.addPage(page);
                try (var out = new PDPageContentStream(document,page)) {
                    out.beginText();
                    out.setFont(font,14);
                    out.newLineAtOffset(36,802);
                    out.showText(title(report) + "     /     " + document.getNumberOfPages());
                    for (var line : lines.subList(start,Math.min(start+40,lines.size()))) {
                        out.newLineAtOffset(0,-18);
                        out.setFont(font,line.heading() ? 12 : 10);
                        out.setNonStrokingColor(line.heading() ? java.awt.Color.BLUE : java.awt.Color.DARK_GRAY);
                        out.showText(line.text());
                    }
                    out.endText();
                }
            }
            document.save(bytes);
            return bytes.toByteArray();
        }
    }
}
