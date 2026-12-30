package com.dormrepair;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 【代码分类】后端核心业务与智能服务层（应用启动入口）—— 成员 3 负责
 * 【核心功能】DormCare 学生宿舍报修系统 Spring Boot 后端启动主类。
 * <p>
 * 核心职责：
 * 1. {@code @SpringBootApplication}：开启组件自动扫描、自动装配与配置属性绑定；
 * 2. {@code @MapperScan("com.dormrepair.mapper")}：扫描并注册所有原生 MyBatis Mapper 数据访问接口；
 * 3. {@code @EnableScheduling}：启用后台定时调度器（用于 {@code SlaNotificationScheduler} 每分钟扫描超时工单）。
 */
@SpringBootApplication
@MapperScan("com.dormrepair.mapper")
@EnableScheduling
public class DormRepairApplication {

    /**
     * 应用程序主入口，引导启动嵌入式 Tomcat 容器与 Spring 上下文。
     */
    public static void main(String[] args) {
        SpringApplication.run(DormRepairApplication.class, args);
    }
}
