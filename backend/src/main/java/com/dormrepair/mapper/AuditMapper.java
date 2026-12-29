package com.dormrepair.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

@Mapper
public interface AuditMapper {
    int insert(@Param("actorId") Long actorId,
               @Param("actorUsername") String actorUsername,
               @Param("actorName") String actorName,
               @Param("actorRole") String actorRole,
               @Param("action") String action,
               @Param("entityType") String entityType,
               @Param("entityId") Long entityId,
               @Param("oldValues") String oldValues,
               @Param("newValues") String newValues,
               @Param("remoteAddr") String remoteAddr);

    List<Map<String, Object>> listRecent(@Param("limit") int limit);
}
