package com.dormrepair.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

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
