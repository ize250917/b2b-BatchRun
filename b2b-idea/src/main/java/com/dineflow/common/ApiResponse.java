/**
 * 文件：ApiResponse.java
 * 模块：common（公共基础组件）
 * 作用：定义所有 REST 接口的统一响应包装格式，避免各接口返回结构不一致。
 *       固定包含三部分：业务状态码 code、提示信息 message、业务数据 data。
 * 主要内容：
 *   - ApiResponse：通用响应 record，泛型 T 表示 data 的类型；
 *   - ok(T data)：成功响应并携带数据；
 *   - ok()：成功响应且无数据（用于删除、修改等只需确认结果的接口）；
 *   - error(int code, String message)：失败响应，data 为 null。
 * 约定：code = 0 表示成功，非 0 表示失败（通常复用 HTTP 状态码）。
 * 被谁使用：所有 Controller 的返回值，以及 GlobalExceptionHandler 的异常响应。
 */
package com.dineflow.common;

/**
 * 统一 API 响应体。
 *
 * @param code    业务状态码，0 表示成功，非 0 表示失败
 * @param message 提示信息，成功时为 "ok"，失败时为具体错误原因
 * @param data    业务数据，失败时为 null
 * @param <T>     业务数据类型
 */
public record ApiResponse<T>(int code, String message, T data) {

    /**
     * 构造成功响应并携带业务数据。
     *
     * @param data 返回给前端的数据
     * @return code=0、message="ok" 的成功响应
     */
    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(0, "ok", data);
    }

    /**
     * 构造无数据的成功响应，用于删除、修改、重置密码等只需确认操作成功的接口。
     *
     * @return code=0、message="ok"、data=null 的成功响应
     */
    public static ApiResponse<Void> ok() {
        return new ApiResponse<>(0, "ok", null);
    }

    /**
     * 构造失败响应。
     *
     * @param code    业务状态码，通常与 HTTP 状态码一致
     * @param message 错误提示信息
     * @return data 为 null 的失败响应
     */
    public static <T> ApiResponse<T> error(int code, String message) {
        return new ApiResponse<>(code, message, null);
    }
}
