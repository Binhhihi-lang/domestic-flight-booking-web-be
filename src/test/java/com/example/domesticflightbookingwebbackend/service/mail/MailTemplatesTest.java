package com.example.domesticflightbookingwebbackend.service.mail;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MailTemplatesTest {

    @Test
    void parseTickets_docDungMaVeChangHanhKhachVaGhe() {
        List<MailTemplates.TicketView> tickets = MailTemplates.parseTickets(List.of(
                "  * Vé 738-1234567 | Chặng VN210 (SGN -> HAN) | Hành khách: CHU BINH (ADULT) | Ghế 12A",
                "  * Vé 926-7654321 | Chặng QH204 (HAN -> DAD) | Hành khách: LE AN (CHILD) | Chưa chọn ghế / Ngồi cùng NL"));

        assertThat(tickets).hasSize(2);

        MailTemplates.TicketView first = tickets.get(0);
        assertThat(first.code()).isEqualTo("738-1234567");
        assertThat(first.flight()).isEqualTo("VN210");
        assertThat(first.from()).isEqualTo("SGN");
        assertThat(first.to()).isEqualTo("HAN");
        assertThat(first.passenger()).isEqualTo("CHU BINH");
        assertThat(first.passengerType()).isEqualTo("ADULT");
        assertThat(first.seat()).isEqualTo("Ghế 12A");

        assertThat(tickets.get(1).code()).isEqualTo("926-7654321");
        assertThat(tickets.get(1).seat()).isEqualTo("Chưa chọn ghế / Ngồi cùng NL");
    }

    @Test
    void parseTickets_dongLaKhongDungDinhDang_vanGiuNguyenNoiDung() {
        List<MailTemplates.TicketView> tickets = MailTemplates.parseTickets(List.of("Vé đang cập nhật"));

        assertThat(tickets).hasSize(1);
        assertThat(tickets.get(0).code()).isEqualTo("Vé đang cập nhật");
        assertThat(tickets.get(0).flight()).isEmpty();
    }

    @Test
    void bookingHtml_duMaLienKetVaChongXss() {
        String html = MailTemplates.bookingHtml(
                "VinaFly",
                "https://vinafly.vn/logo-vinafly.png",
                "<script>alert(1)</script>",
                "AB3K9F",
                "1.725.000đ",
                List.of("  * Vé 738-1234567 | Chặng VN210 (SGN -> HAN) | Hành khách: CHU BINH (ADULT) | Ghế 12A"));

        assertThat(html)
                .contains("AB3K9F")
                .contains("1.725.000đ")
                .contains("738-1234567")
                .contains("VN210")
                .contains("SGN")
                .contains("HAN")
                .contains("Ghế 12A")
                .contains("<!doctype html>");
        assertThat(html).doesNotContain("<script>alert(1)</script>");
        assertThat(html).contains("&lt;script&gt;");
    }

    @Test
    void bookingText_luonCoBanTextDuPhong() {
        String text = MailTemplates.bookingText(
                "VinaFly", "Chu Bình", "AB3K9F", "1.725.000đ",
                List.of("  * Vé 738-1234567 | Chặng VN210 (SGN -> HAN)"));

        assertThat(text)
                .contains("Chu Bình")
                .contains("AB3K9F")
                .contains("1.725.000đ")
                .contains("738-1234567");
    }

    @Test
    void passwordResetHtml_chuaLienKetVaHanSuDung() {
        String html = MailTemplates.passwordResetHtml(
                "VinaFly",
                "https://vinafly.vn/logo-vinafly.png",
                new MailMessage("khach@vinafly.vn", "Nguyễn Văn A",
                        "https://vinafly.vn/forgot-password?token=abc123",
                        Instant.parse("2026-11-29T15:00:00Z")),
                "22:00 29/11/2026");

        assertThat(html)
                .contains("https://vinafly.vn/forgot-password?token=abc123")
                .contains("22:00 29/11/2026")
                .contains("Xin chào <strong style=\"color:#03121a;\">Nguyễn Văn A</strong>,")
                .contains("Đặt lại mật khẩu mới");
        assertThat(html).doesNotContain("&lt;strong");
    }

    @Test
    void passwordResetHtml_chongXssTrongTenKhachHang() {
        String html = MailTemplates.passwordResetHtml(
                "VinaFly",
                "",
                new MailMessage("khach@vinafly.vn", "<script>alert(1)</script>",
                        "https://datvemaybaynd.me/forgot-password?token=abc",
                        Instant.parse("2026-11-29T15:00:00Z")),
                "22:00 29/11/2026");

        assertThat(html)
                .contains("<strong style=\"color:#03121a;\">&lt;script&gt;alert(1)&lt;/script&gt;</strong>")
                .doesNotContain("<script>alert(1)</script>");
    }

    @Test
    void eventHtml_duNoiDungNutVaChongXss() {
        String html = MailTemplates.eventHtml("VinaFly", "http://103.74.100.134/logo-vinafly.png",
                new MailEventMessage(
                        "khach@vinafly.vn", "Chu Tiến Bình",
                        "[VinaFly] Đơn đặt vé DH-1049 đã huỷ",
                        "Đơn đặt vé <DH-1049> đã huỷ",
                        "Đơn đã huỷ theo yêu cầu của bạn.",
                        "Xem đơn đặt vé",
                        "http://103.74.100.134/account/bookings/12",
                        MailEventMessage.Kind.BOOKING));

        assertThat(html)
                .contains("Đơn đặt vé")
                .contains("Xem đơn đặt vé")
                .contains("http://103.74.100.134/account/bookings/12")
                .contains("Đơn đặt vé")
                .contains("<!doctype html>")
                .contains("http://103.74.100.134/logo-vinafly.png");
        assertThat(html).contains("&lt;DH-1049&gt;");
        assertThat(html).doesNotContain("<DH-1049>");
    }

    @Test
    void eventHtml_chuyenBay_dungMauAmberVaBadgeChuyenBay() {
        String html = MailTemplates.eventHtml("VinaFly", "",
                new MailEventMessage("khach@vinafly.vn", null, "Chuyến QH 204 đã huỷ",
                        "Chuyến QH 204 đã huỷ", "Chuyến bay đã bị huỷ.", "Xem chuyến bay",
                        "http://x/y", MailEventMessage.Kind.FLIGHT));

        assertThat(html).contains("Chuyến bay").contains("#b45309");
    }

    @Test
    void eventText_coBanTextVaLink() {
        String text = MailTemplates.eventText("VinaFly",
                new MailEventMessage("khach@vinafly.vn", "Chu Tiến Bình", "s",
                        "Đơn đặt vé DH-1049 đã huỷ", "Đơn đã huỷ.",
                        "Xem đơn đặt vé", "http://103.74.100.134/account/bookings/12",
                        MailEventMessage.Kind.BOOKING));

        assertThat(text)
                .contains("Đơn đặt vé DH-1049 đã huỷ")
                .contains("Xem đơn đặt vé: http://103.74.100.134/account/bookings/12")
                .contains("VinaFly");
    }

    @Test
    void escapeHtml_thoatDungKyTuNhap() {
        assertThat(MailTemplates.escapeHtml("<a href=\"x\">Tom & Jerry's</a>"))
                .isEqualTo("&lt;a href=&quot;x&quot;&gt;Tom &amp; Jerry&#39;s&lt;/a&gt;");
        assertThat(MailTemplates.escapeHtml(null)).isEmpty();
    }
}
