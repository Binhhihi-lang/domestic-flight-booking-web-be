package com.example.domesticflightbookingwebbackend.service.mail;

/**
 * Nội dung một thư sự kiện nghiệp vụ (hủy đơn, thay đổi chuyến, voucher…).
 *
 * @param to        địa chỉ nhận
 * @param fullName  tên hiển thị trong lời chào; null thì chào chung
 * @param subject   tiêu đề thư (đã gồm tiền tố thương hiệu)
 * @param heading   dòng tiêu đề lớn trong thân thư
 * @param body      đoạn mô tả sự kiện
 * @param ctaLabel  nhãn nút hành động; rỗng thì ẩn nút
 * @param ctaUrl    liên kết tuyệt đối của nút
 * @param kind      nhóm sự kiện — quyết định màu badge/nút
 */
public record MailEventMessage(
        String to,
        String fullName,
        String subject,
        String heading,
        String body,
        String ctaLabel,
        String ctaUrl,
        Kind kind
) {

    public enum Kind {
        BOOKING,
        FLIGHT,
        VOUCHER
    }
}
