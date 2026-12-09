/**
 * 文件：GlobalExceptionHandler.java
 * 模块：common（公共基础组件）
 * 作用：全局统一异常处理切面，捕获各 Controller 抛出的业务异常、参数校验异常、
 *       权限异常与未知异常，统一包装为 ApiResponse 返回，避免异常直接透出堆栈。
 * 主要内容：
 *   - handleBiz：处理 BizException，按其携带的 HTTP 状态码返回；
 *   - handleValidation：处理参数校验失败，返回第一条字段错误信息；
 *   - handleAccessDenied：处理无权限访问，返回 403；
 *   - handleAuthentication：处理未登录/登录过期，返回 401；
 *   - handleOther：兜底处理其余异常，记录日志并返回 500。
 * 约定：所有响应都使用 ApiResponse.error 包装，前端可按 code 统一处理。
 * 被谁使用：由 Spring MVC 通过 @RestControllerAdvice 全局生效，无需显式调用。
 */
package com.dineflow.common;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 全局异常处理器。
 * 使用 {@code @RestControllerAdvice} 拦截所有 Controller 抛出的异常并转为统一响应。
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * 处理业务异常 {@link BizException}。
     *
     * @param ex 业务异常
     * @return 使用异常携带的状态码和消息构造的失败响应
     */
    @ExceptionHandler(BizException.class)
    public ResponseEntity<ApiResponse<Void>> handleBiz(BizException ex) {
        HttpStatus status = ex.getStatus();
        return ResponseEntity.status(status).body(ApiResponse.error(status.value(), ex.getMessage()));
    }

    /**
     * 处理 {@code @Valid} 参数校验失败异常。
     *
     * @param ex 参数校验异常
     * @return 400 失败响应，消息取第一条字段校验错误信息
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleValidation(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(FieldError::getDefaultMessage)
                .orElse("参数校验失败");
        return ResponseEntity.badRequest()
                .body(ApiResponse.error(HttpStatus.BAD_REQUEST.value(), message));
    }

    /**
     * 处理无权访问异常。
     *
     * @param ex 权限拒绝异常
     * @return 403 失败响应
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiResponse<Void>> handleAccessDenied(AccessDeniedException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(ApiResponse.error(HttpStatus.FORBIDDEN.value(), "无权访问"));
    }

    /**
     * 处理认证失败异常（未登录或登录已过期）。
     *
     * @param ex 认证异常
     * @return 401 失败响应
     */
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiResponse<Void>> handleAuthentication(AuthenticationException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(ApiResponse.error(HttpStatus.UNAUTHORIZED.value(), "未登录或登录已过期"));
    }

    /**
     * 兜底处理其余未捕获异常。
     *
     * @param ex 未知异常
     * @return 500 失败响应，同时记录错误日志
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleOther(Exception ex) {
        log.error("Unhandled exception", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error(HttpStatus.INTERNAL_SERVER_ERROR.value(), "服务器内部错误"));
    }
}
