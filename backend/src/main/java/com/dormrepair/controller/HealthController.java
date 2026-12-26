package com.dormrepair.controller;

import com.dormrepair.common.ApiResponse;
import com.dormrepair.mapper.UserMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 公开的健康检查接口，用于确认后端进程与数据库连接是否正常。
 */
@RestController
public class HealthController {

    private static final Logger log = LoggerFactory.getLogger(HealthController.class);

    private final UserMapper userMapper;

    public HealthController(UserMapper userMapper) {
        this.userMapper = userMapper;
    }

    @GetMapping("/api/health")
    public ResponseEntity<ApiResponse<Map<String, Object>>> health() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("service", "dorm-repair-api");
        data.put("timestamp", LocalDateTime.now().withNano(0));
        try {
            userMapper.ping();
            data.put("status", "UP");
            data.put("database", "UP");
            return ResponseEntity.ok(ApiResponse.success("服务运行正常", data));
        } catch (Exception ex) {
            log.error("数据库健康检查失败", ex);
            // 返回结构化状态，便于前端区分“后端不可达”和“后端在线但数据库异常”；
            // 不向外暴露 SQL / 连接串等内部细节。
            data.put("status", "DOWN");
            data.put("database", "DOWN");
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(new ApiResponse<>(503, "数据库连接异常，请稍后重试", data));
        }
    }
}
