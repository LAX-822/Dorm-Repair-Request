package com.dormrepair.mapper;

import com.dormrepair.entity.RepairAttachment;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface AttachmentMapper {
    int insert(RepairAttachment attachment);
    List<RepairAttachment> listByOrder(@Param("orderId") Long orderId);
    RepairAttachment findById(@Param("id") Long id);
    long countByOrder(@Param("orderId") Long orderId);
    long countByOrderAndStage(@Param("orderId") Long orderId, @Param("stage") String stage);
    int deleteById(@Param("id") Long id);
}
