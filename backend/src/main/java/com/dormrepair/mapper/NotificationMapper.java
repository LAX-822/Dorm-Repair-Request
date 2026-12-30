package com.dormrepair.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * 【代码分类】数据库设计与数据持久层（MyBatis Mapper 接口）—— 成员 5 负责
 * 【核心功能】repair_notification 站内通知表数据访问接口（含幂等去重写库与未读统计），SQL 见 NotificationMapper.xml。
 */
@Mapper
public interface NotificationMapper {
    int insert(@Param("userId") Long userId,
               @Param("orderId") Long orderId,
               @Param("type") String type,
               @Param("title") String title,
               @Param("content") String content,
               @Param("dedupeKey") String dedupeKey);

    List<Map<String, Object>> listForUser(@Param("userId") Long userId,
                                          @Param("unreadOnly") boolean unreadOnly,
                                          @Param("limit") int limit);
    long countUnread(@Param("userId") Long userId);
    int markRead(@Param("id") Long id, @Param("userId") Long userId);
    int markAllRead(@Param("userId") Long userId);
    int existsForUser(@Param("id") Long id, @Param("userId") Long userId);
    int releaseDedupeByPrefix(@Param("prefix") String prefix);
}
