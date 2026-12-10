package com.example.domesticflightbookingwebbackend.common;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ListQuery — Chuẩn hóa tham số phân trang, tìm kiếm và sắp xếp")
class ListQueryTest {

    @Test
    @DisplayName("page và size mặc định lần lượt là 1 và 20 khi không truyền tham số")
    void getPageVaSizeOrDefault_khongTruyenThamSo_traVePage1Size20() {
        ListQuery query = new ListQuery();

        assertThat(query.getPageOrDefault()).isEqualTo(1);
        assertThat(query.getSizeOrDefault()).isEqualTo(20);
    }

    @Test
    @DisplayName("getPageOrDefault: page nhỏ hơn 1 tự động đưa về mặc định 1")
    void getPageOrDefault_pageNhoHon1_traVeMacDinhPage1() {
        ListQuery query = new ListQuery();
        query.setPage(0);

        assertThat(query.getPageOrDefault()).isEqualTo(1);
    }

    @Test
    @DisplayName("getSizeOrDefault: kẹp kích thước trang tối đa 100 bản ghi")
    void getSizeOrDefault_vuotQua100_biKepToiDa100() {
        ListQuery query = new ListQuery();
        query.setSize(500);

        assertThat(query.getSizeOrDefault()).isEqualTo(100);
    }

    @Test
    @DisplayName("getKeywordOrNull: từ khóa chỉ có khoảng trắng được chuẩn hóa thành null")
    void getKeywordOrNull_chuoiKhoangTrang_traVeNull() {
        ListQuery query = new ListQuery();
        query.setKeyword("   ");

        assertThat(query.getKeywordOrNull()).isNull();
    }

    @Test
    @DisplayName("getKeywordOrNull: cắt bỏ khoảng trắng thừa hai đầu từ khóa")
    void getKeywordOrNull_coKhoangTrangHaiDau_duocTrimSach() {
        ListQuery query = new ListQuery();
        query.setKeyword("  vietnam  ");

        assertThat(query.getKeywordOrNull()).isEqualTo("vietnam");
    }

    @Test
    @DisplayName("getSortField & getSortDirection: tách đúng tên trường và hướng sắp xếp")
    void parseSort_dinhDangHopLe_tachDungFieldVaDirection() {
        ListQuery query = new ListQuery();
        query.setSort("airline_name,desc");

        assertThat(query.getSortField()).isEqualTo("airline_name");
        assertThat(query.getSortDirection()).isEqualTo("desc");
    }

    @Test
    @DisplayName("isSortAllowed: chuỗi sort thiếu hướng sắp xếp bị coi là không hợp lệ")
    void isSortAllowed_sortThieuHuongSapXep_coiLaKhongHopLe() {
        ListQuery query = new ListQuery();
        query.setSort("airline_name");

        assertThat(query.getSortField()).isNull();
        assertThat(query.isSortAllowed("airline_name")).isFalse();
    }

    @Test
    @DisplayName("isSortAllowed: chỉ cho phép trường nằm trong whitelist")
    void isSortAllowed_doiChieuWhitelist_kiemTraDungHopLe() {
        ListQuery query = new ListQuery();
        query.setSort("airline_code,asc");

        assertThat(query.isSortAllowed("airline_code", "airline_name")).isTrue();
        assertThat(query.isSortAllowed("city_code")).isFalse();
    }
}
