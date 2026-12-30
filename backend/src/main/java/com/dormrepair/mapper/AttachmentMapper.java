package com.dormrepair.mapper;

import com.dormrepair.entity.RepairAttachment;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 【代码分类】数据库设计与数据持久层（MyBatis Mapper 接口）—— 成员 5 负责
 * 【核心功能】repair_attachment 表数据访问接口，提供附件新增、按工单查询、阶段计数与删除，SQL 见 AttachmentMapper.xml。
 */
@Mapper
public interface AttachmentMapper {
    int insert(RepairAttachment attachment);
    List<RepairAttachment> listByOrder(@Param("orderId") Long orderId);
    RepairAttachment findById(@Param("id") Long id);
    long countByOrder(@Param("orderId") Long orderId);
    long countByOrderAndStage(@Param("orderId") Long orderId, @Param("stage") String stage);
    int deleteById(@Param("id") Long id);
}
