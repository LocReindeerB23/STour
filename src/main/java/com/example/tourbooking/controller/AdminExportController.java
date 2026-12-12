package com.example.tourbooking.controller;

import com.example.tourbooking.repository.AccountRepository;
import com.example.tourbooking.service.OrderService;
import com.example.tourbooking.service.TourService;
import com.lowagie.text.*;
import com.lowagie.text.pdf.*;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.*;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;
import java.util.List; // tránh trùng với com.lowagie.text.List

@Controller
@RequestMapping("/admin/export")
public class AdminExportController {
    @Autowired private OrderService orderService;
    @Autowired private TourService tourService;
    @Autowired private AccountRepository accountRepo;

    private record Sheet2(String title, List<String> head, List<List<Object>> rows) {}

    @GetMapping
    public String page() { return "admin/export"; }

    @PostMapping
    public ResponseEntity<byte[]> export(@RequestParam(required = false) List<String> sections,
                                         @RequestParam String format) throws IOException {
        if (sections == null || sections.isEmpty()) return ResponseEntity.badRequest().build();
        List<Sheet2> data = sections.stream().map(this::load).toList();
        byte[] body = switch (format) {
            case "xlsx" -> excel(data);
            case "csv" -> csv(data);
            case "pdf" -> pdf(data);
            default -> throw new IllegalArgumentException("Định dạng không hỗ trợ");
        };
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=stour-" + LocalDate.now() + "." + format)
            .contentType(MediaType.APPLICATION_OCTET_STREAM)
            .body(body);
    }

    private Sheet2 load(String key) {
        return switch (key) {
            case "orders" -> new Sheet2("Đơn hàng",
                List.of("Mã", "Khách hàng", "SĐT", "Tour", "Người lớn", "Trẻ em", "Tổng tiền", "Trạng thái"),
                orderService.getAllOrders().stream().map(o -> row(o.getOrderCode(), o.getFullName(), o.getPhone(),
                    o.getTour() == null ? "" : o.getTour().getName(), o.getAdultTickets(), o.getChildrenTickets(),
                    o.getTotal(), o.getStatus())).toList());
            case "tours" -> new Sheet2("Tour",
                List.of("ID", "Tên", "Danh mục", "Khởi hành", "Giá NL", "Giá TE", "Trạng thái"),
                tourService.getAllTours().stream().map(t -> row(t.getId(), t.getName(), t.getCategory(),
                    t.getDepartureDate(), t.getPriceAdult(), t.getPriceChildren(), t.getStatus())).toList());
            case "accounts" -> new Sheet2("Tài khoản", // cố ý không xuất mật khẩu
                List.of("ID", "Họ tên", "Email", "SĐT", "Vai trò", "Trạng thái"),
                accountRepo.findAll().stream().map(a -> row(a.getId(), a.getFullName(), a.getEmail(),
                    a.getPhone(), a.getRole(), a.getStatus())).toList());
            case "revenue" -> {
                Map<String, Double> m = new TreeMap<>();
                orderService.getAllOrders().stream()
                    .filter(o -> "CONFIRMED".equals(o.getStatus()) || "PAID".equals(o.getStatus()))
                    .forEach(o -> m.merge(o.getTour() == null ? "Khác" : o.getTour().getName(),
                        o.getTotal() == null ? 0.0 : o.getTotal(), Double::sum));
                yield new Sheet2("Doanh thu", List.of("Tour", "Doanh thu (VNĐ)"),
                    m.entrySet().stream().map(e -> row(e.getKey(), e.getValue())).toList());
            }
            default -> throw new IllegalArgumentException("Mục không hợp lệ");
        };
    }

    private static List<Object> row(Object... v) { return Arrays.asList(v); }

    private static String text(Object v) {
        if (v == null) return "";
        return v instanceof Double d ? String.format("%.0f", d) : v.toString();
    }

    private byte[] excel(List<Sheet2> data) throws IOException {
        try (Workbook wb = new XSSFWorkbook(); var out = new ByteArrayOutputStream()) {
            CellStyle bold = wb.createCellStyle();
            var font = wb.createFont();
            font.setBold(true);
            bold.setFont(font);
            CellStyle money = wb.createCellStyle();
            money.setDataFormat(wb.createDataFormat().getFormat("#,##0"));
            for (Sheet2 s : data) {
                var sheet = wb.createSheet(s.title());
                var head = sheet.createRow(0);
                for (int i = 0; i < s.head().size(); i++) {
                    var c = head.createCell(i);
                    c.setCellValue(s.head().get(i));
                    c.setCellStyle(bold);
                    sheet.setColumnWidth(i, 22 * 256);
                }
                int r = 1;
                for (var values : s.rows()) {
                    var line = sheet.createRow(r++);
                    for (int i = 0; i < values.size(); i++) {
                        var c = line.createCell(i);
                        if (values.get(i) instanceof Number n) {
                            c.setCellValue(n.doubleValue());
                            if (n instanceof Double) c.setCellStyle(money);
                        } else c.setCellValue(text(values.get(i)));
                    }
                }
            }
            wb.write(out);
            return out.toByteArray();
        }
    }

    private byte[] csv(List<Sheet2> data) {
        var sb = new StringBuilder("\uFEFF");
        for (Sheet2 s : data) {
            sb.append(s.title()).append("\r\n");
            line(sb, new ArrayList<>(s.head()));
            s.rows().forEach(r -> line(sb, r));
            sb.append("\r\n");
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private void line(StringBuilder sb, List<?> values) {
        sb.append(String.join(",", values.stream().map(v -> {
            String t = text(v);
            if (t.matches("(?s)^[=+\\-@\\t\\r].*")) t = "'" + t; // chặn CSV injection
            return "\"" + t.replace("\"", "\"\"") + "\"";
        }).toList())).append("\r\n");
    }

    private byte[] pdf(List<Sheet2> data) throws IOException {
        byte[] ttf = new ClassPathResource("fonts/DejaVuSans.ttf").getInputStream().readAllBytes();
        BaseFont bf = BaseFont.createFont("DejaVuSans.ttf", BaseFont.IDENTITY_H, BaseFont.EMBEDDED, false, ttf, null);
        var normal = new com.lowagie.text.Font(bf, 8);
        var title = new com.lowagie.text.Font(bf, 14);
        var out = new ByteArrayOutputStream();
        var doc = new Document(PageSize.A4.rotate());
        PdfWriter.getInstance(doc, out);
        doc.open();
        for (Sheet2 s : data) {
            doc.add(new Paragraph(s.title(), title));
            var table = new PdfPTable(s.head().size());
            table.setWidthPercentage(100);
            table.setSpacingBefore(8);
            table.setSpacingAfter(16);
            table.setHeaderRows(1);
            s.head().forEach(h -> table.addCell(new Phrase(h, normal)));
            s.rows().forEach(r -> r.forEach(v -> table.addCell(new Phrase(text(v), normal))));
            doc.add(table);
        }
        doc.close();
        return out.toByteArray();
    }
}
