package com.example.domesticflightbookingwebbackend.dto.response.rbac;

import java.util.List;

/** Kết quả PATCH hàng loạt: xử lý độc lập từng id, một id lỗi không làm hỏng các id còn lại. */
public record BulkResultResponse(int total, int successCount, int failedCount, List<Item> items) {

    public record Item(Long id, boolean success, String message) {
    }

    public static BulkResultResponse of(List<Item> items) {
        int ok = (int) items.stream().filter(Item::success).count();
        return new BulkResultResponse(items.size(), ok, items.size() - ok, items);
    }
}
