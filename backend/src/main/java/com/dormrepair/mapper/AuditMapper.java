package com.dormrepair.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * 【代码分类】数据库设计与数据持久层（MyBatis Mapper 接口）—— 成员 5 负责
 * 【核心功能】audit_event 不可变操作审计表数据访问接口，SQL 见 AuditMapper.xml。
 */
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
