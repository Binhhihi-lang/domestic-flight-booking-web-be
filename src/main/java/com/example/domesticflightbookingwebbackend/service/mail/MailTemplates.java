package com.example.domesticflightbookingwebbackend.service.mail;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Dựng nội dung HTML + text cho 2 thư giao dịch (đặt lại mật khẩu, vé điện tử).
 *
 * <p>Dùng chung cho cả SMTP/Brevo/Mailjet để giao diện thư không lệch nhau.
 * Màu bám token của frontend (xem {@code _tokens.scss}).
 */
final class MailTemplates {

    static final String COLOR_BRAND = "#0770cd";
    static final String COLOR_BRAND_DARK = "#05285d";
    static final String COLOR_BRAND_ON_DARK = "#4da9f7";
    static final String COLOR_BRAND_SOFT = "#eaf7ff";
    static final String COLOR_ACCENT = "#ff5e1f";
    static final String COLOR_INK = "#03121a";
    static final String COLOR_MUTED = "#687176";
    static final String COLOR_BORDER = "#e2e8f0";
    static final String COLOR_BG = "#f1f5f9";
    static final String FONT = "'Segoe UI',Arial,Helvetica,sans-serif";
    static final String FONT_MONO = "Consolas,'Courier New',monospace";

    private static final Pattern TICKET_CODE = Pattern.compile("Vé\\s+([A-Za-z0-9]+-\\d+)");
    private static final Pattern FLIGHT_ROUTE =
            Pattern.compile("Chặng\\s+([A-Za-z0-9_-]+)\\s*\\(([A-Za-z]{3})\\s*(?:->|→)\\s*([A-Za-z]{3})\\)");
    private static final Pattern PASSENGER =
            Pattern.compile("Hành khách:\\s*([^|(]+?)\\s*\\(([A-Za-z_]+)\\)");

    private MailTemplates() {
    }

    static String passwordResetSubject(String appName) {
        return "[" + appName + "] Đặt lại mật khẩu";
    }

    static String bookingSubject(String appName, String bookingCode) {
        return "[" + appName + "] Xác nhận đặt vé điện tử — Mã đặt chỗ PNR: " + bookingCode;
    }

    // ------------------------------------------------------------------ text

    static String passwordResetText(String appName, MailMessage message, String expiresFormatted) {
        String greeting = (message.fullName() == null || message.fullName().isBlank())
                ? "Xin chào,"
                : "Xin chào " + message.fullName() + ",";
        return """
                %s

                Chúng tôi nhận được yêu cầu đặt lại mật khẩu cho tài khoản %s tại %s.
                Bấm liên kết dưới đây để đặt mật khẩu mới:

                %s

                Liên kết hết hạn lúc %s (15 phút kể từ khi yêu cầu).
                Nếu bạn không yêu cầu, hãy bỏ qua thư này — mật khẩu hiện tại vẫn giữ nguyên.

                Trân trọng,
                %s
                """.formatted(greeting, message.to(), appName, message.resetLink(), expiresFormatted, appName);
    }

    static String bookingText(
            String appName,
            String customerName,
            String bookingCode,
            String totalAmountFormatted,
            List<String> ticketLines) {
        String ticketBlock = ticketLines == null || ticketLines.isEmpty()
                ? "(Đang cập nhật)"
                : String.join("\n", ticketLines);
        return """
                Xin chào %s,

                Cảm ơn quý khách đã đặt vé máy bay tại %s.
                Đơn đặt vé của quý khách đã được thanh toán thành công và xuất vé điện tử:

                - Mã đặt chỗ (PNR): %s
                - Tổng thanh toán: %s

                Danh sách vé điện tử (E-Ticket):
                %s

                Quý khách vui lòng mang theo giấy tờ tùy thân hợp lệ và mã đặt chỗ (PNR)
                khi làm thủ tục tại sân bay.

                Chúc quý khách có một chuyến bay tốt đẹp!
                Trân trọng,
                %s
                """.formatted(customerName, appName, bookingCode, totalAmountFormatted, ticketBlock, appName);
    }

    // ------------------------------------------------------------------ html

    static String passwordResetHtml(String appName, String logoUrl, MailMessage message, String expiresFormatted) {
        String greeting = message.fullName() == null || message.fullName().isBlank()
                ? "Xin chào,"
                : "Xin chào <strong style=\"color:" + COLOR_INK + ";\">" + escapeHtml(message.fullName()) + "</strong>,";
        String safeLink = escapeHtml(message.resetLink());

        String content = """
                <h1 style="margin:0 0 8px;font-size:24px;line-height:1.25;color:%s;font-family:%s;font-weight:700;">
                  Đặt lại mật khẩu
                </h1>
                <p style="margin:0 0 24px;font-size:14px;line-height:1.6;color:%s;">
                  Yêu cầu đặt lại mật khẩu cho tài khoản <strong style="color:%s;">%s</strong>.
                </p>

                <p style="margin:0 0 16px;font-size:15px;line-height:1.6;color:%s;">%s</p>
                <p style="margin:0 0 28px;font-size:15px;line-height:1.6;color:%s;">
                  Chúng tôi nhận được yêu cầu đặt lại mật khẩu tại <strong style="color:%s;">%s</strong>.
                  Bấm nút bên dưới để tạo mật khẩu mới.
                </p>

                <table role="presentation" cellpadding="0" cellspacing="0" style="margin:0 0 28px;">
                  <tr>
                    <td style="border-radius:10px;background:%s;">
                      <a href="%s" style="display:inline-block;padding:14px 32px;font-family:%s;font-size:15px;font-weight:700;color:#ffffff;text-decoration:none;border-radius:10px;">
                        Đặt lại mật khẩu mới
                      </a>
                    </td>
                  </tr>
                </table>

                <p style="margin:0 0 8px;font-size:12px;color:%s;">Hoặc sao chép liên kết sau vào trình duyệt:</p>
                <div style="margin:0 0 26px;padding:12px 14px;background:%s;border:1px solid %s;border-radius:8px;word-break:break-all;">
                  <a href="%s" style="font-family:%s;font-size:12px;color:%s;text-decoration:none;">%s</a>
                </div>

                <div style="padding:14px 16px;background:%s;border-left:4px solid %s;border-radius:6px;">
                  <p style="margin:0;font-size:13px;line-height:1.6;color:%s;">
                    Liên kết có hiệu lực đến <strong>%s</strong> (15 phút kể từ khi yêu cầu).
                    Nếu bạn không yêu cầu, hãy bỏ qua thư này — mật khẩu hiện tại vẫn giữ nguyên.
                  </p>
                </div>
                """.formatted(
                COLOR_INK, FONT,
                COLOR_MUTED,
                COLOR_INK, escapeHtml(message.to()),
                COLOR_MUTED, greeting, // greeting đã được escape ở trên, không escape lần 2
                COLOR_MUTED, COLOR_INK, escapeHtml(appName),
                COLOR_BRAND,
                safeLink, FONT,
                COLOR_MUTED,
                COLOR_BG, COLOR_BORDER,
                safeLink, FONT_MONO, COLOR_BRAND, safeLink,
                COLOR_BRAND_SOFT, COLOR_ACCENT,
                COLOR_MUTED, escapeHtml(expiresFormatted));

        return layout(appName, logoUrl,
                "Đặt lại mật khẩu " + escapeHtml(appName) + " — liên kết hết hạn sau 15 phút.",
                content);
    }

    static String bookingHtml(
            String appName,
            String logoUrl,
            String customerName,
            String bookingCode,
            String totalAmountFormatted,
            List<String> ticketLines) {
        String displayName = (customerName == null || customerName.isBlank()) ? "Quý khách" : customerName;
        List<TicketView> tickets = parseTickets(ticketLines);

        StringBuilder cards = new StringBuilder();
        if (tickets.isEmpty()) {
            cards.append("<p style=\"margin:0;font-size:14px;color:").append(COLOR_MUTED)
                    .append(";\">(Đang cập nhật)</p>");
        } else {
            for (TicketView t : tickets) {
                cards.append(ticketCard(t));
            }
        }

        String content = """
                <div style="display:inline-block;margin:0 0 14px;padding:6px 12px;background:#e8f7ee;border-radius:999px;font-family:%s;font-size:12px;font-weight:700;color:#15803d;">
                  ✓ Thanh toán thành công
                </div>
                <h1 style="margin:0 0 10px;font-size:24px;line-height:1.25;color:%s;font-family:%s;font-weight:700;">
                  Vé điện tử của bạn đã sẵn sàng
                </h1>
                <p style="margin:0 0 26px;font-size:15px;line-height:1.6;color:%s;">
                  Xin chào <strong style="color:%s;">%s</strong>, cảm ơn quý khách đã đặt vé tại
                  <strong style="color:%s;">%s</strong>.
                </p>

                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0"
                       style="margin:0 0 28px;background:%s;border:1px solid %s;border-radius:12px;">
                  <tr>
                    <td style="padding:20px 22px;">
                      <p style="margin:0 0 4px;font-family:%s;font-size:11px;font-weight:700;letter-spacing:1px;text-transform:uppercase;color:%s;">
                        Mã đặt chỗ (PNR)
                      </p>
                      <p style="margin:0;font-family:%s;font-size:26px;font-weight:700;letter-spacing:3px;color:%s;">
                        %s
                      </p>
                    </td>
                    <td align="right" style="padding:20px 22px;border-left:1px dashed %s;">
                      <p style="margin:0 0 4px;font-family:%s;font-size:11px;font-weight:700;letter-spacing:1px;text-transform:uppercase;color:%s;">
                        Tổng thanh toán
                      </p>
                      <p style="margin:0;font-family:%s;font-size:20px;font-weight:700;color:%s;">
                        %s
                      </p>
                    </td>
                  </tr>
                </table>

                <h2 style="margin:0 0 14px;font-family:%s;font-size:15px;font-weight:700;color:%s;">
                  Danh sách vé điện tử
                </h2>
                %s

                <div style="margin:24px 0 0;padding:14px 16px;background:%s;border-left:4px solid %s;border-radius:6px;">
                  <p style="margin:0;font-size:13px;line-height:1.6;color:%s;">
                    Quý khách vui lòng mang theo giấy tờ tùy thân hợp lệ và mã đặt chỗ (PNR)
                    khi làm thủ tục tại sân bay.
                  </p>
                </div>
                """.formatted(
                FONT,
                COLOR_INK, FONT,
                COLOR_MUTED,
                COLOR_INK, escapeHtml(displayName),
                COLOR_INK, escapeHtml(appName),
                COLOR_BRAND_SOFT, COLOR_BORDER,
                FONT, COLOR_MUTED,
                FONT_MONO, COLOR_BRAND, escapeHtml(bookingCode),
                COLOR_BORDER,
                FONT, COLOR_MUTED,
                FONT, COLOR_INK, escapeHtml(totalAmountFormatted),
                FONT, COLOR_INK,
                cards,
                COLOR_BRAND_SOFT, COLOR_ACCENT,
                COLOR_MUTED);

        return layout(appName, logoUrl,
                "Vé điện tử PNR " + escapeHtml(bookingCode) + " — tổng thanh toán " + escapeHtml(totalAmountFormatted) + ".",
                content);
    }

    private static String ticketCard(TicketView t) {
        String route = (t.from().isBlank() || t.to().isBlank())
                ? ""
                : """
                  <div style="margin:0 0 10px;font-family:%s;font-size:19px;font-weight:700;color:%s;letter-spacing:1px;">
                    %s <span style="color:%s;font-weight:400;">→</span> %s
                  </div>
                  """.formatted(FONT, COLOR_INK, escapeHtml(t.from()), COLOR_MUTED, escapeHtml(t.to()));

        String flightChip = t.flight().isBlank()
                ? ""
                : "<span style=\"display:inline-block;margin-right:8px;padding:3px 8px;background:%s;border-radius:999px;font-family:%s;font-size:11px;font-weight:700;color:%s;\">%s</span>"
                .formatted(COLOR_BRAND_SOFT, FONT, COLOR_BRAND, escapeHtml(t.flight()));

        String passenger = t.passenger().isBlank()
                ? ""
                : "<p style=\"margin:8px 0 0;font-size:13px;color:%s;\">Hành khách: <strong style=\"color:%s;\">%s</strong> <span style=\"color:%s;\">(%s)</span></p>"
                .formatted(COLOR_MUTED, COLOR_INK, escapeHtml(t.passenger()), COLOR_MUTED, escapeHtml(t.passengerType()));

        String seat = t.seat().isBlank()
                ? ""
                : "<p style=\"margin:4px 0 0;font-size:13px;color:%s;\">Chỗ ngồi: <strong style=\"color:%s;\">%s</strong></p>"
                .formatted(COLOR_MUTED, COLOR_INK, escapeHtml(t.seat()));

        String codeRow = """
                <div style="margin:0 0 10px;">
                  <span style="font-family:%s;font-size:19px;font-weight:700;letter-spacing:1px;color:%s;">%s</span>
                  %s
                </div>
                """.formatted(FONT, COLOR_INK, escapeHtml(t.code()), flightChip);

        return """
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0"
                       style="margin:0 0 12px;border:1px solid %s;border-radius:12px;background:#ffffff;">
                  <tr>
                    <td style="padding:16px 18px;border-left:4px solid %s;border-radius:12px;">
                      %s
                      %s
                      %s
                      %s
                    </td>
                  </tr>
                </table>
                """.formatted(COLOR_BORDER, COLOR_BRAND, codeRow, route, passenger, seat);
    }

    private static String layout(String appName, String logoUrl, String preheader, String content) {
        String safeApp = escapeHtml(appName);
        return """
                <!doctype html>
                <html lang="vi">
                <head>
                  <meta charset="utf-8">
                  <meta name="viewport" content="width=device-width,initial-scale=1">
                  <meta name="x-apple-disable-message-reformatting">
                  <title>%s</title>
                </head>
                <body style="margin:0;padding:0;background:%s;">
                  <div style="display:none;max-height:0;max-width:0;overflow:hidden;opacity:0;color:transparent;">%s</div>

                  <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background:%s;">
                    <tr>
                      <td align="center" style="padding:28px 12px;">
                        <table role="presentation" width="600" cellpadding="0" cellspacing="0"
                               style="width:100%%;max-width:600px;background:#ffffff;border:1px solid %s;border-radius:16px;overflow:hidden;font-family:%s;">

                          <tr>
                            <td style="background:%s;padding:20px 32px;">
                              <table role="presentation" width="100%%" cellpadding="0" cellspacing="0">
                                <tr>
                                  <td style="vertical-align:middle;">
                                    <table role="presentation" cellpadding="0" cellspacing="0">
                                      <tr>
                                        %s
                                        <td style="vertical-align:middle;font-family:%s;font-size:19px;font-weight:700;color:#ffffff;letter-spacing:.2px;white-space:nowrap;">
                                          %s
                                        </td>
                                      </tr>
                                    </table>
                                  </td>
                                  <td align="right" style="vertical-align:middle;font-family:%s;font-size:12px;color:#a7c6e8;">
                                    Vé máy bay nội địa
                                  </td>
                                </tr>
                              </table>
                            </td>
                          </tr>
                          <tr><td style="height:4px;background:%s;font-size:0;line-height:0;">&nbsp;</td></tr>

                          <tr>
                            <td style="padding:32px;">
                              %s
                            </td>
                          </tr>

                          <tr>
                            <td style="padding:20px 32px 28px;border-top:1px solid %s;">
                              <p style="margin:0 0 6px;font-family:%s;font-size:12px;line-height:1.6;color:%s;">
                                Thư tự động từ <strong style="color:%s;">%s</strong> — vui lòng không trả lời thư này.
                              </p>
                              <p style="margin:0;font-family:%s;font-size:12px;line-height:1.6;color:%s;">
                                Cần hỗ trợ? Liên hệ bộ phận chăm sóc khách hàng của chúng tôi.
                              </p>
                              <p style="margin:14px 0 0;font-family:%s;font-size:11px;color:#9aa4ad;">
                                © %s — Hệ thống đặt vé máy bay nội địa
                              </p>
                            </td>
                          </tr>

                        </table>
                      </td>
                    </tr>
                  </table>
                </body>
                </html>
                """.formatted(
                safeApp,
                COLOR_BG,
                preheader,
                COLOR_BG,
                COLOR_BORDER, FONT,
                COLOR_BRAND_DARK,
                logoTd(appName, logoUrl), FONT, wordmark(appName), FONT,
                COLOR_ACCENT,
                content,
                COLOR_BORDER,
                FONT, COLOR_MUTED, COLOR_INK, safeApp,
                FONT, COLOR_MUTED,
                FONT, safeApp);
    }

    /** Ô logo trong header. Thiếu URL thì giữ biểu tượng máy bay thay vì ảnh vỡ. */
    private static String logoTd(String appName, String logoUrl) {
        if (logoUrl == null || logoUrl.isBlank()) {
            return "<td style=\"padding-right:10px;vertical-align:middle;font-size:22px;line-height:1;\">✈</td>";
        }
        return "<td style=\"padding-right:10px;vertical-align:middle;\">"
                + "<img src=\"" + escapeHtml(logoUrl.trim()) + "\" width=\"36\" height=\"36\""
                + " alt=\"" + escapeHtml(appName) + "\""
                + " style=\"display:block;width:36px;height:36px;border:0;outline:none;text-decoration:none;\">"
                + "</td>";
    }

    /** "VinaFly" -> "Vina" trắng + "Fly" xanh sáng, giống wordmark trên web. */
    private static String wordmark(String appName) {
        String safe = escapeHtml(appName);
        if (safe.length() > 3 && safe.endsWith("Fly")) {
            return safe.substring(0, safe.length() - 3)
                    + "<span style=\"color:" + COLOR_BRAND_ON_DARK + ";\">Fly</span>";
        }
        return safe;
    }

    // ------------------------------------------------------- event emails

    static String eventText(String appName, MailEventMessage message) {
        StringBuilder text = new StringBuilder();
        text.append(message.heading() == null ? "" : message.heading()).append("\n\n");
        text.append(message.body() == null ? "" : message.body()).append("\n");
        if (message.ctaUrl() != null && !message.ctaUrl().isBlank()) {
            String label = (message.ctaLabel() == null || message.ctaLabel().isBlank())
                    ? "Xem chi tiết" : message.ctaLabel();
            text.append("\n").append(label).append(": ").append(message.ctaUrl()).append("\n");
        }
        text.append("\nNếu cần hỗ trợ, vui lòng liên hệ bộ phận chăm sóc khách hàng.\n")
                .append("\nTrân trọng,\n").append(appName).append("\n");
        return text.toString();
    }

    static String eventHtml(String appName, String logoUrl, MailEventMessage message) {
        String accent;
        String badgeText;
        String badgeBackground;
        switch (message.kind()) {
            case FLIGHT -> {
                accent = "#b45309";
                badgeText = "Chuyến bay";
                badgeBackground = "#fef3c7";
            }
            case VOUCHER -> {
                accent = "#15803d";
                badgeText = "Ưu đãi";
                badgeBackground = "#dcfce7";
            }
            default -> {
                accent = COLOR_BRAND;
                badgeText = "Đơn đặt vé";
                badgeBackground = COLOR_BRAND_SOFT;
            }
        }

        String safeHeading = escapeHtml(message.heading());
        String cta = "";
        if (message.ctaUrl() != null && !message.ctaUrl().isBlank()) {
            String url = escapeHtml(message.ctaUrl());
            String label = (message.ctaLabel() == null || message.ctaLabel().isBlank())
                    ? "Xem chi tiết" : escapeHtml(message.ctaLabel());
            cta = """
                    <table role="presentation" cellpadding="0" cellspacing="0" style="margin:0 0 24px;">
                      <tr>
                        <td style="border-radius:10px;background:%s;">
                          <a href="%s" style="display:inline-block;padding:14px 30px;font-family:%s;font-size:15px;font-weight:700;color:#ffffff;text-decoration:none;border-radius:10px;">%s</a>
                        </td>
                      </tr>
                    </table>
                    <p style="margin:0 0 8px;font-size:12px;color:%s;">Hoặc sao chép liên kết sau vào trình duyệt:</p>
                    <div style="margin:0 0 24px;padding:12px 14px;background:%s;border:1px solid %s;border-radius:8px;word-break:break-all;">
                      <a href="%s" style="font-family:%s;font-size:12px;color:%s;text-decoration:none;">%s</a>
                    </div>
                    """.formatted(accent, url, FONT, label, COLOR_MUTED,
                    COLOR_BG, COLOR_BORDER, url, FONT_MONO, accent, url);
        }

        String content = """
                <div style="display:inline-block;margin:0 0 14px;padding:6px 12px;background:%s;border-radius:999px;font-family:%s;font-size:12px;font-weight:700;color:%s;">
                  %s
                </div>
                <h1 style="margin:0 0 10px;font-size:23px;line-height:1.3;color:%s;font-family:%s;font-weight:700;">
                  %s
                </h1>
                <p style="margin:0 0 24px;font-size:15px;line-height:1.6;color:%s;">%s</p>
                %s
                <div style="padding:14px 16px;background:%s;border-left:4px solid %s;border-radius:6px;">
                  <p style="margin:0;font-size:13px;line-height:1.6;color:%s;">
                    Nếu cần hỗ trợ, vui lòng liên hệ bộ phận chăm sóc khách hàng của chúng tôi.
                  </p>
                </div>
                """.formatted(
                badgeBackground, FONT, accent, badgeText,
                COLOR_INK, FONT, safeHeading,
                COLOR_MUTED, escapeHtml(message.body()),
                cta,
                COLOR_BRAND_SOFT, accent, COLOR_MUTED);

        return layout(appName, logoUrl, safeHeading, content);
    }

    // --------------------------------------------------------------- parsing

    static List<TicketView> parseTickets(List<String> ticketLines) {
        List<TicketView> views = new ArrayList<>();
        if (ticketLines == null) {
            return views;
        }
        for (String raw : ticketLines) {
            if (raw == null || raw.isBlank()) {
                continue;
            }
            views.add(parseTicket(raw));
        }
        return views;
    }

    private static TicketView parseTicket(String raw) {
        String code = match(TICKET_CODE, raw, 1);
        String flight = "";
        String from = "";
        String to = "";
        Matcher route = FLIGHT_ROUTE.matcher(raw);
        if (route.find()) {
            flight = route.group(1);
            from = route.group(2).toUpperCase();
            to = route.group(3).toUpperCase();
        }
        String passenger = "";
        String passengerType = "";
        Matcher pax = PASSENGER.matcher(raw);
        if (pax.find()) {
            passenger = pax.group(1).trim();
            passengerType = pax.group(2);
        }
        String seat = "";
        int lastBar = raw.lastIndexOf('|');
        if (lastBar >= 0) {
            seat = raw.substring(lastBar + 1).trim();
        }
        if (code.isBlank()) {
            code = raw.replaceFirst("^\\s*\\*\\s*", "").trim();
        }
        return new TicketView(code, flight, from, to, passenger, passengerType, seat);
    }

    private static String match(Pattern pattern, String input, int group) {
        Matcher m = pattern.matcher(input);
        return m.find() ? m.group(group).trim() : "";
    }

    record TicketView(
            String code,
            String flight,
            String from,
            String to,
            String passenger,
            String passengerType,
            String seat) {
    }

    static String escapeHtml(String input) {
        if (input == null) {
            return "";
        }
        return input
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
