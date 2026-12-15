package com.example.domesticflightbookingwebbackend.service;

import com.example.domesticflightbookingwebbackend.entity.NewsItem;
import com.example.domesticflightbookingwebbackend.entity.NewsStatus;
import com.example.domesticflightbookingwebbackend.exception.ResourceNotFoundException;
import com.example.domesticflightbookingwebbackend.repository.NewsCategoryMappingRepository;
import com.example.domesticflightbookingwebbackend.repository.NewsCategoryRepository;
import com.example.domesticflightbookingwebbackend.repository.NewsItemRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Test chặn đọc bài DRAFT ở vùng khách (lỗ hổng 4.9-A API v0.4).
 * Vùng admin đọc mọi trạng thái qua {@code getById} của base.
 */
@DisplayName("NewsService — Phân tách quyền đọc bài DRAFT/UNPUBLISHED/PUBLISHED giữa khách và Admin")
class NewsServiceTest {

    private NewsItemRepository repository;
    private NewsCategoryMappingRepository mappingRepository;
    private NewsService service;

    @BeforeEach
    void setUp() {
        repository = mock(NewsItemRepository.class);
        mappingRepository = mock(NewsCategoryMappingRepository.class);
        service = new NewsService(repository, mock(NewsCategoryRepository.class), mappingRepository);
    }

    private void givenNews(NewsStatus status) {
        NewsItem item = new NewsItem();
        item.setId(5L);
        item.setTitle("Bài viết");
        item.setContent("<p>Nội dung</p>");
        item.setStatus(status);
        item.setIsDeleted(false);

        when(repository.findById(5L)).thenReturn(Optional.of(item));
        when(mappingRepository.findByNewsId(5L)).thenReturn(List.of());
    }

    @Test
    @DisplayName("getPublicById: khách đọc bài ở trạng thái DRAFT bị trả 404 (1004)")
    void getPublicById_baiVietDraft_nem1004() {
        givenNews(NewsStatus.DRAFT);

        assertThatThrownBy(() -> service.getPublicById(5L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("getPublicById: khách đọc bài ở trạng thái UNPUBLISHED bị trả 404 (1004)")
    void getPublicById_baiVietUnpublished_nem1004() {
        givenNews(NewsStatus.UNPUBLISHED);

        assertThatThrownBy(() -> service.getPublicById(5L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("getPublicById: khách đọc bài đã PUBLISHED trả về nội dung bình thường")
    void getPublicById_baiVietPublished_traVeBinhThuong() {
        givenNews(NewsStatus.PUBLISHED);

        assertThat(service.getPublicById(5L).title()).isEqualTo("Bài viết");
    }

    @Test
    @DisplayName("getById: Admin đọc được bài viết đang ở trạng thái DRAFT")
    void getById_baiVietDraft_adminDocBinhThuong() {
        givenNews(NewsStatus.DRAFT);

        assertThat(service.getById(5L).status()).isEqualTo("DRAFT");
    }
}
