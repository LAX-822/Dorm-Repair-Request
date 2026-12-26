package com.dormrepair.mapper;

import com.dormrepair.entity.User;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

/**
 * sys_user 表的数据访问接口，SQL 定义见 resources/mapper/UserMapper.xml。
 */
public interface UserMapper {

    User findByUsername(@Param("username") String username);

    User findById(@Param("id") Long id);

    int updateLastLoginTime(@Param("id") Long id, @Param("lastLoginTime") LocalDateTime lastLoginTime);

    /**
     * 数据库连通性探针，健康检查使用。
     */
    Integer ping();
}
