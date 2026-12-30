package com.dormrepair.service;

import com.dormrepair.mapper.AuditMapper;
import com.dormrepair.security.UserPrincipal;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * 【代码分类】后端核心业务与智能服务层 —— 成员 3 负责
 * 【核心功能】不可变操作审计服务。
 * 在关键写操作（登录、资料变更、派单、退回、催单、完工、评价、后台治理）时记录操作人快照、
 * 客户端 IP 及变更前后 JSON 数据至 audit_event 表。
 */
@Service
public class AuditService {
    private final AuditMapper auditMapper;
    private final ObjectMapper objectMapper;

    public AuditService(AuditMapper auditMapper, ObjectMapper objectMapper) {
        this.auditMapper = auditMapper;
        this.objectMapper = objectMapper;
    }

    public void record(UserPrincipal actor,
                       String action,
                       String entityType,
                       Long entityId,
                       Object oldValues,
                       Object newValues) {
        String remoteAddr = null;
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            remoteAddr = attributes.getRequest().getRemoteAddr();
        }
        auditMapper.insert(
                actor.getId(),
                actor.getUsername(),
                actor.getRealName(),
                actor.getRole(),
                action,
                entityType,
                entityId,
                serialize(oldValues),
                serialize(newValues),
                remoteAddr
        );
    }

    public java.util.List<java.util.Map<String, Object>> listRecent(int limit) {
        return auditMapper.listRecent(Math.max(1, Math.min(limit, 200)));
    }

    private String serialize(Object value) {
        if (value == null) return null;
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new IllegalArgumentException("无法序列化审计数据", ex);
        }
    }
}
