package com.dineflow.order;

import com.dineflow.common.BizException;
import com.dineflow.common.enums.OrderStatus;
import org.springframework.http.HttpStatus;

import java.util.Map;
import java.util.Set;

import static com.dineflow.common.enums.OrderStatus.*;

/**
 * 订单状态机：只负责判断两个状态之间是否允许流转。
 */
public final class TaskStateMachine {

    private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED = Map.of(
            PENDING_PAYMENT, Set.of(PENDING_ASSIGN, CANCELED, ABNORMAL),
            PENDING_ASSIGN, Set.of(ASSIGNED, CANCELED, ABNORMAL),
            ASSIGNED, Set.of(DELIVERING, ABNORMAL),
            DELIVERING, Set.of(COMPLETED, ABNORMAL),
            ABNORMAL, Set.of(PENDING_ASSIGN, CANCELED),
            // 旧状态兼容：种子数据里还有 PENDING_DELIVERY
            PENDING_DELIVERY, Set.of(ASSIGNED, DELIVERING, CANCELED, ABNORMAL)
    );

    private TaskStateMachine() {
    }

    public static void assertTransition(OrderStatus from, OrderStatus to) {
        if (from == null || to == null) {
            throw new BizException(HttpStatus.CONFLICT, "订单状态不能为空");
        }
        if (!ALLOWED.getOrDefault(from, Set.of()).contains(to)) {
            throw new BizException(HttpStatus.CONFLICT,
                    "订单状态不允许从 " + from + " 变更为 " + to);
        }
    }
}
