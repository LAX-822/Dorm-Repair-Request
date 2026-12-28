package com.dormrepair.mapper;

import com.dormrepair.entity.DormBuilding;
import com.dormrepair.entity.DormRoom;
import com.dormrepair.entity.RepairOrder;
import com.dormrepair.entity.RepairCategory;
import com.dormrepair.entity.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface RepairMapper {
    List<DormBuilding> listBuildings();
    List<DormRoom> listRooms(@Param("buildingId") Long buildingId);
    DormRoom findRoom(@Param("roomId") Long roomId);
    List<User> listWorkers();
    List<RepairCategory> listCategories();
    int insertCategory(RepairCategory category);
    int updateCategory(RepairCategory category);
    int deleteCategory(@Param("id") Long id);

    int insertOrder(RepairOrder order);
    RepairOrder findById(@Param("id") Long id);
    List<RepairOrder> listAll();
    List<RepairOrder> listByStudent(@Param("studentId") Long studentId);
    List<RepairOrder> listByWorker(@Param("workerId") Long workerId);
    long countAll();
    long countAllByStatus(@Param("status") String status);
    long countByStudent(@Param("studentId") Long studentId);
    long countByStudentAndStatus(@Param("studentId") Long studentId, @Param("status") String status);
    long countByWorker(@Param("workerId") Long workerId);
    long countByWorkerAndStatus(@Param("workerId") Long workerId, @Param("status") String status);
    int updateStatus(@Param("id") Long id, @Param("status") String status);

    int insertAssignment(@Param("orderId") Long orderId,
                         @Param("workerId") Long workerId,
                         @Param("assignedBy") Long assignedBy,
                         @Param("remark") String remark);
    Long findAssignedWorkerId(@Param("orderId") Long orderId);

    int insertHandling(@Param("orderId") Long orderId,
                       @Param("workerId") Long workerId,
                       @Param("handleStatus") String handleStatus,
                       @Param("handleResult") String handleResult);
}
