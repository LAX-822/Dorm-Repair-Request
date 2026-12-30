package com.dormrepair.mapper;

import com.dormrepair.entity.User;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 【代码分类】数据库设计与数据持久层（MyBatis Mapper 接口）—— 成员 5 负责
 * 【核心功能】sys_user 表的数据访问接口，SQL 定义见 resources/mapper/UserMapper.xml。
 */
public interface UserMapper {

    User findByUsername(@Param("username") String username);

    User findById(@Param("id") Long id);

    int updateLastLoginTime(@Param("id") Long id, @Param("lastLoginTime") LocalDateTime lastLoginTime);

    List<User> listUsers();
    List<Long> listActiveUserIdsByRole(@Param("role") String role);
    long countActiveByRole(@Param("role") String role);
    int updateStatus(@Param("id") Long id, @Param("status") Integer status);
    int insertUser(User user);
    int updateUser(User user);
    int updatePassword(@Param("id") Long id, @Param("password") String password);
    int renameUsersBuildingName(@Param("oldName") String oldName, @Param("newName") String newName);

    /**
     * 数据库连通性探针，健康检查使用。
     */
    Integer ping();
}
