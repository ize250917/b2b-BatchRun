package com.dineflow;

import com.dineflow.common.BizException;
import com.dineflow.order.TaskStateMachine;
import org.junit.jupiter.api.Test;

import static com.dineflow.common.enums.OrderStatus.*;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TaskStateMachineTest {

    @Test
    void allowsLegalTransitions() {
        assertThatCode(() -> TaskStateMachine.assertTransition(PENDING_PAYMENT, PENDING_ASSIGN))
                .doesNotThrowAnyException();
        assertThatCode(() -> TaskStateMachine.assertTransition(PENDING_ASSIGN, ASSIGNED))
                .doesNotThrowAnyException();
        assertThatCode(() -> TaskStateMachine.assertTransition(ASSIGNED, DELIVERING))
                .doesNotThrowAnyException();
        assertThatCode(() -> TaskStateMachine.assertTransition(DELIVERING, COMPLETED))
                .doesNotThrowAnyException();
        assertThatCode(() -> TaskStateMachine.assertTransition(ABNORMAL, PENDING_ASSIGN))
                .doesNotThrowAnyException();
        assertThatCode(() -> TaskStateMachine.assertTransition(PENDING_ASSIGN, CANCELED))
                .doesNotThrowAnyException();
        assertThatCode(() -> TaskStateMachine.assertTransition(ABNORMAL, CANCELED))
                .doesNotThrowAnyException();
        assertThatCode(() -> TaskStateMachine.assertTransition(PENDING_DELIVERY, ASSIGNED))
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsIllegalTransitions() {
        assertThatThrownBy(() -> TaskStateMachine.assertTransition(COMPLETED, DELIVERING))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("不允许");
        assertThatThrownBy(() -> TaskStateMachine.assertTransition(CANCELED, PENDING_ASSIGN))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("不允许");
        assertThatThrownBy(() -> TaskStateMachine.assertTransition(DELIVERING, PENDING_ASSIGN))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("不允许");
        assertThatThrownBy(() -> TaskStateMachine.assertTransition(PENDING_ASSIGN, COMPLETED))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("不允许");
        assertThatThrownBy(() -> TaskStateMachine.assertTransition(PENDING_PAYMENT, ASSIGNED))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("不允许");
    }
}
