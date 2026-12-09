/**
 * 文件：RefGuard.java
 * 模块：common（公共基础组件）
 * 作用：软删除/物理删除前的引用校验工具，调用方先统计各关联表中引用记录数，
 *       再交给本类判断，只要存在引用就拒绝删除操作，保证数据一致性。
 * 主要内容：
 *   - ensureUnreferenced：校验多个引用计数，任一大于 0 即抛出 409 业务异常。
 * 约定：调用方负责提供准确的引用计数；存在引用时以 HTTP 409 冲突响应。
 * 被谁使用：CustomerAddressService、VehicleService、RegionService 等删除逻辑。
 */
package com.dineflow.common;

import org.springframework.http.HttpStatus;

/**
 * 删除操作引用校验工具类。
 * 类为 final 且构造器私有，仅提供静态方法。
 */
public final class RefGuard {

    /**
     * 私有构造器，禁止实例化。
     */
    private RefGuard() {
    }

    /**
     * 校验引用计数，任一计数大于 0 时抛出 409 业务异常。
     *
     * @param message         拒绝删除时的错误提示信息
     * @param referenceCounts 各关联表中的引用记录数
     * @throws BizException 当存在引用时抛出，状态码为 409 CONFLICT
     */
    public static void ensureUnreferenced(String message, long... referenceCounts) {
        for (long count : referenceCounts) {
            if (count > 0) {
                throw new BizException(HttpStatus.CONFLICT, message);
            }
        }
    }
}
