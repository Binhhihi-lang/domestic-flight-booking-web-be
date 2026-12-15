package com.example.domesticflightbookingwebbackend.api;

import com.example.domesticflightbookingwebbackend.config.CustomAccessDeniedHandler;
import com.example.domesticflightbookingwebbackend.config.CustomJwtDecoder;
import com.example.domesticflightbookingwebbackend.config.JwtAuthenticationEntryPoint;
import com.example.domesticflightbookingwebbackend.config.SecurityConfig;
import com.example.domesticflightbookingwebbackend.controller.RbacController;
import com.example.domesticflightbookingwebbackend.controller.UserController;
import com.example.domesticflightbookingwebbackend.dto.response.rbac.BulkResultResponse;
import com.example.domesticflightbookingwebbackend.dto.response.rbac.RoleDetailResponse;
import com.example.domesticflightbookingwebbackend.exception.BusinessException;
import com.example.domesticflightbookingwebbackend.exception.GlobalExceptionHandler;
import com.example.domesticflightbookingwebbackend.security.UserDetailsServiceImpl;
import com.example.domesticflightbookingwebbackend.service.RbacService;
import com.example.domesticflightbookingwebbackend.service.UserService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Ma trận phân quyền HTTP cho API quản trị RBAC mới (role CRUD, gán quyền, khóa, bulk, audit). */
@WebMvcTest({RbacController.class, UserController.class})
@Import({
        SecurityConfig.class,
        GlobalExceptionHandler.class,
        JwtAuthenticationEntryPoint.class,
        CustomAccessDeniedHandler.class
})
@DisplayName("RbacAdminApiIntegration — Phân quyền HTTP cho API quản trị RBAC")
class RbacAdminApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RbacService rbacService;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private CustomJwtDecoder customJwtDecoder;

    @MockitoBean
    private UserDetailsServiceImpl userDetailsService;

    private static final String ROLE_BODY = "{\"name\":\"TICKET_MANAGER\",\"description\":\"Quản lý vé\",\"permission_ids\":[1,2]}";

    // ---------- 401 / 403 ----------

    @Test
    @DisplayName("POST /roles: chưa đăng nhập → 401 (1002)")
    void createRole_khongToken_401() throws Exception {
        mockMvc.perform(post("/api/admin/roles").contentType(MediaType.APPLICATION_JSON).content(ROLE_BODY))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(1002));
    }

    @Test
    @WithMockUser(authorities = "ROLE_READ")
    @DisplayName("POST /roles: chỉ có ROLE_READ → 403 (1003)")
    void createRole_thieuQuyen_403() throws Exception {
        mockMvc.perform(post("/api/admin/roles").contentType(MediaType.APPLICATION_JSON).content(ROLE_BODY))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1003));
    }

    @Test
    @WithMockUser(authorities = "ROLE_READ")
    @DisplayName("PUT /roles/{id}, DELETE /roles/{id}, PUT /roles/{id}/permissions: thiếu quyền ghi → 403")
    void roleWrites_thieuQuyen_403() throws Exception {
        mockMvc.perform(put("/api/admin/roles/7").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/admin/roles/7")).andExpect(status().isForbidden());
        mockMvc.perform(put("/api/admin/roles/7/permissions").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"permission_ids\":[]}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/admin/roles/7/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"is_active\":false}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/admin/roles/bulk/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ids\":[7],\"is_active\":false}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(authorities = "ROLE_READ")
    @DisplayName("PATCH permissions/status + bulk, audit logs: thiếu quyền → 403")
    void permissionAndAudit_thieuQuyen_403() throws Exception {
        mockMvc.perform(patch("/api/admin/permissions/5/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"is_active\":false}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/admin/permissions/bulk/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ids\":[1],\"is_active\":false}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/rbac-audit-logs")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(authorities = "USER_UPDATE")
    @DisplayName("PATCH users/{id}/status, bulk/status, bulk/roles: có USER_UPDATE nhưng thiếu USER_LOCK / USER_ASSIGN_ROLE → 403")
    void userPatches_thieuQuyen_403() throws Exception {
        mockMvc.perform(patch("/api/admin/users/9/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"INACTIVE\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/admin/users/bulk/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ids\":[9],\"status\":\"INACTIVE\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/admin/users/bulk/roles").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ids\":[9],\"roles\":[\"STAFF\"]}"))
                .andExpect(status().isForbidden());
    }

    // ---------- 2xx ----------

    @Test
    @WithMockUser(authorities = "ROLE_CREATE")
    @DisplayName("POST /roles: đủ quyền → 201 và gọi service với tên role")
    void createRole_duQuyen_201() throws Exception {
        when(rbacService.createRole(any())).thenReturn(
                new RoleDetailResponse(9L, "TICKET_MANAGER", "Quản lý vé", false, true, 0, List.of()));

        mockMvc.perform(post("/api/admin/roles").contentType(MediaType.APPLICATION_JSON).content(ROLE_BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.name").value("TICKET_MANAGER"))
                .andExpect(jsonPath("$.data.is_system").value(false))
                .andExpect(jsonPath("$.data.user_count").value(0));
    }

    @Test
    @WithMockUser(authorities = "ROLE_CREATE")
    @DisplayName("POST /roles: tên role sai định dạng → 400 (1001)")
    void createRole_tenSai_400() throws Exception {
        mockMvc.perform(post("/api/admin/roles").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"abc def\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(1001));
    }

    @Test
    @WithMockUser(authorities = "ROLE_DELETE")
    @DisplayName("DELETE /roles/{id}: vi phạm nghiệp vụ (role đang có user) → 409 (1006)")
    void deleteRole_conUser_409() throws Exception {
        doThrow(new BusinessException("Role đang được gán cho 3 người dùng")).when(rbacService).deleteRole(7L);

        mockMvc.perform(delete("/api/admin/roles/7"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(1006));
    }

    @Test
    @WithMockUser(authorities = "PERMISSION_UPDATE")
    @DisplayName("PATCH permissions/bulk/status: trả kết quả từng id")
    void bulkPermissionStatus_200() throws Exception {
        when(rbacService.bulkSetPermissionActive(eq(List.of(1L, 2L)), eq(false))).thenReturn(
                BulkResultResponse.of(List.of(
                        new BulkResultResponse.Item(1L, true, "Đã khóa"),
                        new BulkResultResponse.Item(2L, false, "Không thể khóa quyền hệ thống"))));

        mockMvc.perform(patch("/api/admin/permissions/bulk/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ids\":[1,2],\"is_active\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.success_count").value(1))
                .andExpect(jsonPath("$.data.failed_count").value(1))
                .andExpect(jsonPath("$.data.items[1].success").value(false));
    }

    @Test
    @DisplayName("PATCH users/bulk/status: có USER_LOCK → 200, actor lấy từ token")
    void bulkUserStatus_200_actorTuToken() throws Exception {
        when(userService.bulkUpdateStatus(any(), anyString(), any())).thenReturn(
                BulkResultResponse.of(List.of(new BulkResultResponse.Item(9L, true, "Đã khóa"))));

        mockMvc.perform(patch("/api/admin/users/bulk/status")
                        .with(jwt().jwt(j -> j.subject("1")).authorities(
                                new org.springframework.security.core.authority.SimpleGrantedAuthority("USER_LOCK")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ids\":[9],\"status\":\"INACTIVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.success_count").value(1));

        verify(userService).bulkUpdateStatus(eq(List.of(9L)), eq("INACTIVE"), eq(1L));
    }

    @Test
    @DisplayName("PATCH users/bulk/roles: ids rỗng → 400 (1001)")
    void bulkRoles_idsRong_400() throws Exception {
        mockMvc.perform(patch("/api/admin/users/bulk/roles")
                        .with(jwt().jwt(j -> j.subject("1")).authorities(
                                new org.springframework.security.core.authority.SimpleGrantedAuthority("USER_ASSIGN_ROLE")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ids\":[],\"roles\":[\"STAFF\"]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(1001));
    }
}
