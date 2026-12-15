package com.example.domesticflightbookingwebbackend.common;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Test sanitize HTML chống XSS (open item #3). */
@DisplayName("HtmlSanitizer — Làm sạch HTML chống XSS")
class HtmlSanitizerTest {

    @Test
    @DisplayName("sanitize: loại bỏ thẻ <script> chống XSS nhưng giữ lại nội dung HTML an toàn")
    void sanitize_chuaTheScript_loaiBoScriptChongXss() {
        String out = HtmlSanitizer.sanitize("<p>Nội dung</p><script>alert('xss')</script>");

        assertThat(out).contains("<p>Nội dung</p>");
        assertThat(out).doesNotContain("<script>");
        assertThat(out).doesNotContain("alert");
    }

    @Test
    @DisplayName("sanitize: loại bỏ thuộc tính sự kiện như onerror để chặn thực thi JS")
    void sanitize_chuaEventHandler_loaiBoThuocTinhOnError() {
        String out = HtmlSanitizer.sanitize("<img src=\"x.jpg\" onerror=\"alert('xss')\">");

        assertThat(out).doesNotContain("onerror");
    }

    @Test
    @DisplayName("sanitize: loại bỏ thẻ <iframe> độc hại và giữ lại đoạn văn bản hợp lệ")
    void sanitize_chuaTheIframe_loaiBoIframeVaGiuNoiDungAnToan() {
        String out = HtmlSanitizer.sanitize("<iframe src=\"http://evil.com\"></iframe><p>ok</p>");

        assertThat(out).doesNotContain("<iframe");
        assertThat(out).contains("<p>ok</p>");
    }

    @Test
    @DisplayName("sanitize: giữ nguyên các thẻ định dạng văn bản an toàn như h2, strong, em")
    void sanitize_chuaTheDinhDangHtml_giuNguyenTheAnToan() {
        String out = HtmlSanitizer.sanitize("<h2>Tiêu đề</h2><p><strong>đậm</strong> và <em>nghiêng</em></p>");

        assertThat(out).contains("<h2>");
        assertThat(out).contains("<strong>");
        assertThat(out).contains("<em>");
    }

    @Test
    @DisplayName("sanitize: chuỗi null hoặc chỉ chứa khoảng trắng trả về chuỗi rỗng")
    void sanitize_chuoiNullHoacKhoangTrang_traVeChuoiRong() {
        assertThat(HtmlSanitizer.sanitize(null)).isEmpty();
        assertThat(HtmlSanitizer.sanitize("   ")).isEmpty();
    }
}
