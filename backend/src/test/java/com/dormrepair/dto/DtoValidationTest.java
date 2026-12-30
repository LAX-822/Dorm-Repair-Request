package com.dormrepair.dto;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 【代码分类】接口层（DTO 参数校验单元测试）—— 成员 2 负责
 * 【核心功能】验证核心请求 DTO 的 Bean Validation 校验注解与空值规范化规则。
 */
class DtoValidationTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void initValidator() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void closeValidator() {
        if (factory != null) {
            factory.close();
        }
    }

    @Test
    void userDtosNormalizeBlankAndTrimmedOptionalEmail() {
        UserCreateRequest create = new UserCreateRequest();
        create.setUsername("20241009");
        create.setPassword("123456");
        create.setRealName("测试学生");
        create.setRole("STUDENT");
        create.setEmail("   ");

        assertNull(create.getEmail());
        assertTrue(validator.validate(create).isEmpty());

        UserUpdateRequest update = new UserUpdateRequest(
                "测试学生", "STUDENT", null, "  student@dormrepair.local  ", 1, null, null);
        assertEquals("student@dormrepair.local", update.email());
        assertTrue(validator.validate(update).isEmpty());
    }

    @Test
    void invalidUsernameAndBlankFieldsReturnChineseMessages() {
        UserCreateRequest create = new UserCreateRequest();
        create.setUsername("bad space");
        create.setPassword("123456");
        create.setRealName("测试");
        create.setRole("STUDENT");

        Set<ConstraintViolation<UserCreateRequest>> violations = validator.validate(create);
        assertEquals(1, violations.size());
        assertEquals("账号仅支持 3 到 50 位字母、数字及 . _ @ -", violations.iterator().next().getMessage());

        Set<ConstraintViolation<DormBuildingRequest>> buildingViolations =
                validator.validate(new DormBuildingRequest("  ", null, 1));
        assertEquals(1, buildingViolations.size());
        assertEquals("请输入楼栋名称", buildingViolations.iterator().next().getMessage());
    }
}
