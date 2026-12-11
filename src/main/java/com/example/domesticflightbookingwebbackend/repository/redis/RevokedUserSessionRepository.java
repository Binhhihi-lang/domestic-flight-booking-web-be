package com.example.domesticflightbookingwebbackend.repository.redis;

import com.example.domesticflightbookingwebbackend.entity.redis.RevokedUserSession;
import org.springframework.data.repository.CrudRepository;

public interface RevokedUserSessionRepository extends CrudRepository<RevokedUserSession, String> {
}
