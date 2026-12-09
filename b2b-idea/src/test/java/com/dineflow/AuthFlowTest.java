/**
 * 文件：AuthFlowTest.java
 * 模块：test（集成测试）
 * 作用：验证认证流程（登录、当前用户、改密）以及 JWT 鉴权链路的正常与异常分支。
 * 主要内容：
 *   - 员工/客户登录成功返回 token 与角色信息
 *   - 密码错误、账号不存在、无 token、非法 token 返回 401
 *   - 停用客户登录返回 403
 *   - 改密成功后旧密码失效、新密码可登录；原密码错误时改密返回 400
 * 依赖：MockMvc、TestAuthSupport、MySQL 测试库（test profile）。
 * 被谁使用：无（由 Maven Surefire 执行）。
 */
package com.dineflow;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 认证流程集成测试。
 * 使用 test profile + MySQL 测试库，事务回滚保证用例间互不影响；
 * 登录角色覆盖员工（admin/OWNER）与客户（138xxxxxxx/CUSTOMER）。
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AuthFlowTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    /** 验证管理员账号登录成功，返回的 token 可用于 /me 查询到 OWNER 角色与姓名。 */
    @Test
    void admin_login_returns_owner_token() throws Exception {
        String token = TestAuthSupport.login(mvc, json, "admin", "123456", "ADMIN");

        assertThat(token).isNotBlank();
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.userId").value(1))
                .andExpect(jsonPath("$.data.role").value("OWNER"))
                .andExpect(jsonPath("$.data.displayName").value("管理员"));
    }

    /** 验证台账密码错误时登录返回 401。 */
    @Test
    void wrong_password_is_401() throws Exception {
        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"bad\",\"type\":\"ADMIN\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(401));
    }

    /** 验证账号不存在时登录返回 401。 */
    @Test
    void unknown_user_is_401() throws Exception {
        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"nobody\",\"password\":\"123456\",\"type\":\"ADMIN\"}"))
                .andExpect(status().isUnauthorized());
    }

    /** 验证不带 token 访问 /me 返回 401。 */
    @Test
    void no_token_is_401() throws Exception {
        mvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());
    }

    /** 验证携带非法 token 访问 /me 返回 401。 */
    @Test
    void invalid_token_is_401() throws Exception {
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer not-a-real-token"))
                .andExpect(status().isUnauthorized());
    }

    /** 验证客户账号登录后可查询到自身 CUSTOMER 角色与名称。 */
    @Test
    void me_returns_current_user() throws Exception {
        String token = TestAuthSupport.login(mvc, json, "13800000001", "123456", "CUSTOMER");

        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.userId").value(1))
                .andExpect(jsonPath("$.data.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.data.displayName").value("张记便利店01"));
    }

    /** 验证已停用客户（第 30 个）登录返回 403。 */
    @Test
    void disabled_customer_cannot_login() throws Exception {
        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"13800000030\",\"password\":\"123456\",\"type\":\"CUSTOMER\"}"))
                .andExpect(status().isForbidden());
    }

    /** 验证改密成功后旧密码失效、新密码可登录。 */
    @Test
    void change_password_replaces_credentials() throws Exception {
        String token = TestAuthSupport.login(mvc, json, "13800000002", "123456", "CUSTOMER");

        mvc.perform(post("/api/auth/password")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"oldPassword\":\"123456\",\"newPassword\":\"newpass123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"13800000002\",\"password\":\"newpass123\",\"type\":\"CUSTOMER\"}"))
                .andExpect(status().isOk());

        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"13800000002\",\"password\":\"123456\",\"type\":\"CUSTOMER\"}"))
                .andExpect(status().isUnauthorized());
    }

    /** 验证原密码错误时改密返回 400。 */
    @Test
    void change_password_rejects_wrong_old_password() throws Exception {
        String token = TestAuthSupport.login(mvc, json, "admin", "123456", "ADMIN");

        mvc.perform(post("/api/auth/password")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"oldPassword\":\"wrong\",\"newPassword\":\"newpass123\"}"))
                .andExpect(status().isBadRequest());
    }
}
