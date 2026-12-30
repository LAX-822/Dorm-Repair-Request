package com.dormrepair.mapper;

import com.dormrepair.entity.DormBuilding;
import com.dormrepair.entity.DormRoom;
import com.dormrepair.entity.RepairOrder;
import com.dormrepair.entity.RepairCategory;
import com.dormrepair.entity.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * 【代码分类】数据库设计与数据持久层（MyBatis Mapper 接口）—— 成员 5 负责
 * 【核心功能】报修工单、宿舍楼/房间、分类、派单、处理记录、评价与 SLA 超时扫描的核心数据访问接口，SQL 见 RepairMapper.xml。
 */
@Mapper
public interface RepairMapper {
    List<DormBuilding> listBuildings();
    List<DormBuilding> listAllBuildings();
    DormBuilding findBuilding(@Param("id") Long id);
    DormBuilding findBuildingByName(@Param("name") String name);
    int insertBuilding(DormBuilding building);
    int updateBuilding(DormBuilding building);
    List<DormRoom> listRooms(@Param("buildingId") Long buildingId);
    List<DormRoom> listAllRooms(@Param("buildingId") Long buildingId);
    DormRoom findRoom(@Param("roomId") Long roomId);
    DormRoom findRoomById(@Param("id") Long id);
    DormRoom findRoomByBuildingAndNo(@Param("buildingId") Long buildingId, @Param("roomNo") String roomNo);
    int insertRoom(DormRoom room);
    int updateRoom(DormRoom room);
    long countOrdersByRoom(@Param("roomId") Long roomId);
    List<User> listWorkers();
    List<Map<String, Object>> listWorkerPerformance(@Param("activeOnly") boolean activeOnly);
    List<RepairCategory> listCategories();
    List<RepairCategory> listEnabledCategories();
    RepairCategory findCategoryByName(@Param("name") String name);
    RepairCategory findCategoryById(@Param("id") Long id);
    int insertCategory(RepairCategory category);
    int updateCategory(RepairCategory category);
    int deleteCategory(@Param("id") Long id);
    long countOrdersByCategory(@Param("category") String category);
    int renameOrdersCategory(@Param("oldName") String oldName, @Param("newName") String newName);

    int insertOrder(RepairOrder order);
    RepairOrder findById(@Param("id") Long id);
    Long lockOrderById(@Param("id") Long id);
    long countActiveOrdersByWorker(@Param("workerId") Long workerId);
    List<RepairOrder> listAll();
    List<RepairOrder> listByStudent(@Param("studentId") Long studentId);
    List<RepairOrder> listByWorker(@Param("workerId") Long workerId);
    List<RepairOrder> findActiveOrdersByRoom(@Param("roomId") Long roomId, @Param("category") String category);
    long countAll();
    long countAllByStatus(@Param("status") String status);
    long countByStudent(@Param("studentId") Long studentId);
    long countByStudentAndStatus(@Param("studentId") Long studentId, @Param("status") String status);
    long countByWorker(@Param("workerId") Long workerId);
    long countByWorkerAndStatus(@Param("workerId") Long workerId, @Param("status") String status);
    int updateStatus(@Param("id") Long id, @Param("status") String status);
    int updateLastRemindTime(@Param("id") Long id, @Param("remindTime") java.time.LocalDateTime remindTime);

    int insertAssignment(@Param("orderId") Long orderId,
                         @Param("workerId") Long workerId,
                         @Param("assignedBy") Long assignedBy,
                         @Param("remark") String remark);
    int deleteAssignment(@Param("orderId") Long orderId);
    Long findAssignedWorkerId(@Param("orderId") Long orderId);

    int insertHandling(@Param("orderId") Long orderId,
                       @Param("workerId") Long workerId,
                       @Param("handleStatus") String handleStatus,
                       @Param("handleResult") String handleResult);
    List<Map<String, Object>> listHandling(@Param("orderId") Long orderId);
    Map<String, Object> findEvaluation(@Param("orderId") Long orderId);
    int insertEvaluation(@Param("orderId") Long orderId,
                         @Param("studentId") Long studentId,
                         @Param("rating") Integer rating,
                         @Param("comment") String comment);
    List<Map<String, Object>> findOverdueSubmittedOrders(@Param("cutoff") java.time.LocalDateTime cutoff);
    List<Map<String, Object>> findOverdueAssignedOrders(@Param("cutoff") java.time.LocalDateTime cutoff);
    List<Map<String, Object>> findOverdueProcessingOrders(@Param("cutoff") java.time.LocalDateTime cutoff);
}
