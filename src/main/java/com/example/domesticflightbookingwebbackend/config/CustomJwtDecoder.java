package com.example.domesticflightbookingwebbackend.config;

import com.example.domesticflightbookingwebbackend.entity.redis.RevokedUserSession;
import com.example.domesticflightbookingwebbackend.repository.redis.InvalidatedTokenRepository;
import com.example.domesticflightbookingwebbackend.repository.redis.RevokedUserSessionRepository;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;

import javax.crypto.spec.SecretKeySpec;
import java.text.ParseException;
import java.util.Date;

/**
 * Giải mã access token: kiểm tra blacklist Redis + mốc force-logout theo userId TRƯỚC khi verify chữ ký,
 * sau đó giao cho {@link NimbusJwtDecoder} verify HS256 + hạn dùng.
 */
@Component
public class CustomJwtDecoder implements JwtDecoder {

    private final InvalidatedTokenRepository invalidatedTokenRepository;
    private final RevokedUserSessionRepository revokedUserSessionRepository;
    private final String signerKey;
    private NimbusJwtDecoder nimbusJwtDecoder;

    public CustomJwtDecoder(InvalidatedTokenRepository invalidatedTokenRepository,
                            RevokedUserSessionRepository revokedUserSessionRepository,
                            @Value("${jwt.signer-key}") String signerKey) {
        this.invalidatedTokenRepository = invalidatedTokenRepository;
        this.revokedUserSessionRepository = revokedUserSessionRepository;
        this.signerKey = signerKey;
    }

    @Override
    public Jwt decode(String token) throws JwtException {
        String jwtId;
        String subject;
        Date issueTime;
        try {
            JWTClaimsSet claims = SignedJWT.parse(token).getJWTClaimsSet();
            jwtId = claims.getJWTID();
            subject = claims.getSubject();
            issueTime = claims.getIssueTime();
        } catch (ParseException e) {
            throw new JwtException("Token không hợp lệ");
        }

        if (jwtId != null && invalidatedTokenRepository.existsById(jwtId)) {
            throw new JwtException("Token đã bị thu hồi");
        }

        if (subject != null && !subject.isBlank() && issueTime != null) {
            RevokedUserSession revoked = revokedUserSessionRepository.findById(subject).orElse(null);
            long iatEpochSec = issueTime.toInstant().getEpochSecond();
            if (revoked != null && revoked.getRevokedAtEpochSec() != null
                    && iatEpochSec <= revoked.getRevokedAtEpochSec()) {
                throw new JwtException("Phiên đăng nhập đã bị thu hồi do thay đổi trạng thái hoặc phân quyền");
            }
        }

        if (nimbusJwtDecoder == null) {
            SecretKeySpec key = new SecretKeySpec(signerKey.getBytes(), "HS256");
            nimbusJwtDecoder = NimbusJwtDecoder.withSecretKey(key)
                    .macAlgorithm(MacAlgorithm.HS256)
                    .build();
        }
        return nimbusJwtDecoder.decode(token);
    }
}
