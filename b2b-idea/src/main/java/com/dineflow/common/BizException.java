/**
 * 文件：BizException.java
 * 模块：common（公共基础组件）
 * 作用：定义业务异常类型，携带应当返回给前端的 HTTP 状态码，供各 Service 在
 *       校验失败、资源冲突、权限不足等业务错误场景抛出。
 * 主要内容：
 *   - BizException：继承 RuntimeException 的业务异常；
 *   - getStatus：返回该异常对应的 HTTP 状态码。
 * 依赖：org.springframework.http.HttpStatus。
 * 被谁使用：各业务 Service 抛出，由 GlobalExceptionHandler 统一捕获并转换为响应。
 */
package com.dineflow.common;

import org.springframework.http.HttpStatus;

/**
 * 业务异常，携带应返回给客户端的 HTTP 状态码。
 * 抛出后由 {@link GlobalExceptionHandler} 统一处理，最终包装为 {@link ApiResponse}。
 */
public class BizException extends RuntimeException {

    /**
     * 异常对应的 HTTP 状态码，例如 409（冲突）、404（不存在）等。
     */
    private final HttpStatus status;

    /**
     * 构造业务异常。
     *
     * @param status  HTTP 状态码，决定接口最终返回的状态码
     * @param message 错误提示信息
     */
    public BizException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    /**
     * 获取异常对应的 HTTP 状态码。
     *
     * @return HTTP 状态码
     */
    public HttpStatus getStatus() {
        return status;
    }
}
