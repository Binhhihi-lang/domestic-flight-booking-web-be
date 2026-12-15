package com.example.domesticflightbookingwebbackend.entity.redis;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.redis.core.RedisHash;
import org.springframework.data.redis.core.TimeToLive;

import java.io.Serializable;

/**
 * Mốc thời gian (epoch seconds) thu hồi toàn bộ access token cũ của một user.
 *
 * <p>Ghi khi khóa/xóa user, đổi role user, khóa/xóa role, đổi quyền role hoặc
 * khóa permission. Mọi access token có {@code iat <= revokedAtEpochSec} sẽ bị
 * {@code CustomJwtDecoder} từ chối với HTTP 401 (code 1002) để FE đưa về trang đăng nhập.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@RedisHash(value = "USER_FORCE_LOGOUT")
public class RevokedUserSession implements Serializable {

    @Id
    private String userId;

    private Long revokedAtEpochSec;

    @TimeToLive
    private Long ttl;
}
