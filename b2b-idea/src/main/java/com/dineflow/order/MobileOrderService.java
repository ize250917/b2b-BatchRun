package com.dineflow.order;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.dineflow.common.BizException;
import com.dineflow.common.cache.CacheService;
import com.dineflow.common.enums.OrderStatus;
import com.dineflow.common.enums.OriginType;
import com.dineflow.common.enums.PayStatus;
import com.dineflow.common.enums.ProductStatus;
import com.dineflow.customer.entity.CustomerAddress;
import com.dineflow.customer.entity.CustomerPrice;
import com.dineflow.customer.mapper.CustomerAddressMapper;
import com.dineflow.customer.mapper.CustomerPriceMapper;
import com.dineflow.order.dto.MobileOrderCreateRequest;
import com.dineflow.order.dto.MobileOrderDetailResponse;
import com.dineflow.order.entity.CartItem;
import com.dineflow.order.entity.Order;
import com.dineflow.order.entity.OrderItem;
import com.dineflow.order.entity.OrderStatusLog;
import com.dineflow.order.mapper.CartItemMapper;
import com.dineflow.order.mapper.OrderItemMapper;
import com.dineflow.order.mapper.OrderMapper;
import com.dineflow.order.mapper.OrderStatusLogMapper;
import com.dineflow.product.entity.Product;
import com.dineflow.product.mapper.ProductMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 小程序下单业务：读取当前商户勾选的购物车，校验商品/库存/地址，整单事务落库。
 */
@Service
@RequiredArgsConstructor
public class MobileOrderService {

    private final CustomerAddressMapper addressMapper;
    private final CustomerPriceMapper customerPriceMapper;
    private final CartItemMapper cartItemMapper;
    private final ProductMapper productMapper;
    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final OrderStatusLogMapper orderStatusLogMapper;
    private final OrderNoGenerator orderNoGenerator;
    private final DeliveryDateResolver deliveryDateResolver;
    /** 缓存服务：取消/改派后删除订单详情缓存 */
    private final CacheService cacheService;

    @Transactional
    public MobileOrderDetailResponse create(MobileOrderCreateRequest request, Long customerId) {
        if (request == null || request.addressId() == null) {
            throw new BizException(HttpStatus.BAD_REQUEST, "请选择收货地址");
        }

        CustomerAddress address = requireOwnAddress(request.addressId(), customerId);
        if (address.getLongitude() == null || address.getLatitude() == null) {
            throw new BizException(HttpStatus.BAD_REQUEST, "地址缺少经纬度，无法分单");
        }

        LocalDate defaultDate = deliveryDateResolver.resolve();
        LocalDateTime start = request.appointmentStart() != null
                ? request.appointmentStart() : defaultDate.atTime(9, 0);
        LocalDateTime end = request.appointmentEnd() != null
                ? request.appointmentEnd() : start.toLocalDate().atTime(18, 0);
        if (!start.isBefore(end) || start.isBefore(LocalDateTime.now())) {
            throw new BizException(HttpStatus.BAD_REQUEST, "预约时间不合法");
        }

        List<CartItem> checked = cartItemMapper.selectList(new LambdaQueryWrapper<CartItem>()
                .eq(CartItem::getCustomerId, customerId)
                .eq(CartItem::getChecked, true));
        if (checked.isEmpty()) {
            throw new BizException(HttpStatus.BAD_REQUEST, "请先勾选要下单的商品");
        }

        Order order = new Order();
        List<OrderItem> items = new ArrayList<>();
        BigDecimal totalAmount = BigDecimal.ZERO;
        BigDecimal totalWeight = BigDecimal.ZERO;
        BigDecimal totalVolume = BigDecimal.ZERO;
        BigDecimal totalEquivalent = BigDecimal.ZERO;
        int totalBoxes = 0;

        for (CartItem cart : checked) {
            Product product = requireOnSaleProduct(cart);
            int quantity = cart.getQuantity() == null ? 0 : cart.getQuantity();
            validateQuantity(product, quantity);

            BigDecimal unitPrice = resolveUnitPrice(customerId, product);
            BigDecimal amount = unitPrice.multiply(BigDecimal.valueOf(quantity))
                    .setScale(2, RoundingMode.HALF_UP);
            BigDecimal factor = nvl(product.getEquivalentFactor(), BigDecimal.ONE);
            BigDecimal equivalent = factor.multiply(BigDecimal.valueOf(quantity))
                    .setScale(2, RoundingMode.HALF_UP);
            BigDecimal weight = nvl(product.getBoxWeightKg(), BigDecimal.ZERO)
                    .multiply(BigDecimal.valueOf(quantity));
            BigDecimal volume = nvl(product.getBoxVolumeM3(), BigDecimal.ZERO)
                    .multiply(BigDecimal.valueOf(quantity));

            OrderItem item = new OrderItem();
            item.setProductId(product.getId());
            item.setProductNameSnapshot(product.getName());
            item.setUnitPriceSnapshot(unitPrice);
            item.setSpecSnapshot(product.getSpec());
            item.setQuantity(quantity);
            item.setAmount(amount);
            item.setBoxWeightKg(nvl(product.getBoxWeightKg(), BigDecimal.ZERO));
            item.setBoxVolumeM3(nvl(product.getBoxVolumeM3(), BigDecimal.ZERO));
            item.setEquivalentFactor(factor);
            item.setEquivalentTotal(equivalent);
            items.add(item);

            totalAmount = totalAmount.add(amount);
            totalWeight = totalWeight.add(weight);
            totalVolume = totalVolume.add(volume);
            totalEquivalent = totalEquivalent.add(equivalent);
            totalBoxes += quantity;
        }

        order.setOrderNo(orderNoGenerator.next());
        order.setCustomerId(customerId);
        order.setAddressId(address.getId());
        order.setAddressSnapshot(address.getDetailAddress());
        order.setContactNameSnapshot(address.getContactName());
        order.setContactPhoneSnapshot(address.getPhone());
        order.setRegionId(address.getRegionId());
        order.setStatus(OrderStatus.PENDING_PAYMENT.name());
        order.setPayStatus(PayStatus.UNPAID.name());
        order.setDeliveryDate(start.toLocalDate());
        order.setAppointmentStart(start);
        order.setAppointmentEnd(end);
        order.setLongitude(address.getLongitude());
        order.setLatitude(address.getLatitude());
        order.setTotalAmount(totalAmount);
        order.setTotalBoxes(totalBoxes);
        order.setTotalWeightKg(totalWeight.setScale(2, RoundingMode.HALF_UP));
        order.setTotalVolumeM3(totalVolume.setScale(3, RoundingMode.HALF_UP));
        order.setEquivalentTotal(totalEquivalent);
        order.setPushed(false);
        order.setOrigin(OriginType.CUSTOMER.name());
        order.setRemark(request.remark());
        order.setVersion(0);
        orderMapper.insert(order);

        for (OrderItem item : items) {
            item.setOrderId(order.getId());
            orderItemMapper.insert(item);
        }
        writeStatusLog(order.getId(), customerId, "小程序下单");

        cartItemMapper.deleteBatchIds(checked.stream().map(CartItem::getId).toList());
        return MobileOrderDetailResponse.from(order, items);
    }

    /**
     * 小程序删除订单：按取消处理，不物理删除。
     *
     * <p>只允许待付款 / 待分配；已支付订单回补库存并改为已退款。</p>
     */
    @Transactional
    public void cancel(Long id, Long customerId, String reason) {
        Order order = orderMapper.selectById(id);
        if (order == null || !customerId.equals(order.getCustomerId())) {
            throw new BizException(HttpStatus.NOT_FOUND, "订单不存在");
        }
        if (order.getWaveId() != null) {
            throw new BizException(HttpStatus.CONFLICT, "订单已分车，无法删除");
        }

        OrderStatus from;
        try {
            from = OrderStatus.valueOf(order.getStatus());
        } catch (Exception e) {
            throw new BizException(HttpStatus.CONFLICT, "订单状态异常");
        }
        if (from != OrderStatus.PENDING_PAYMENT && from != OrderStatus.PENDING_ASSIGN) {
            throw new BizException(HttpStatus.CONFLICT, "当前状态不允许删除");
        }
        TaskStateMachine.assertTransition(from, OrderStatus.CANCELED);

        String cancelReason = trimToNull(reason);
        if (cancelReason == null) {
            cancelReason = "用户删除订单";
        }

        if (PayStatus.PAID.name().equals(order.getPayStatus())) {
            List<OrderItem> items = orderItemMapper.selectList(
                    new LambdaQueryWrapper<OrderItem>()
                            .eq(OrderItem::getOrderId, id));
            for (OrderItem item : items) {
                productMapper.updateStock(item.getProductId(), item.getQuantity());
            }
            order.setPayStatus(PayStatus.REFUNDED.name());
        }

        order.setStatus(OrderStatus.CANCELED.name());
        order.setCancelReason(cancelReason);
        orderMapper.updateById(order);

        OrderStatusLog log = new OrderStatusLog();
        log.setOrderId(id);
        log.setFromStatus(from.name());
        log.setToStatus(OrderStatus.CANCELED.name());
        log.setOperatorId(customerId);
        log.setRemark(cancelReason);
        log.setCreatedAt(LocalDateTime.now());
        orderStatusLogMapper.insert(log);

        // 订单已取消：删除订单详情缓存，避免读到旧状态
        cacheService.delete(CacheService.orderDetailKey(id));
    }

    /**
     * 小程序异常改派：ASSIGNED / DELIVERING / ABNORMAL → PENDING_ASSIGN。
     *
     * <p>清空 wave_id，写异常原因和状态日志。</p>
     */
    @Transactional
    public void reassign(String orderNo, Long customerId, String reason) {
        String reassignReason = trimToNull(reason);
        if (reassignReason == null) {
            throw new BizException(HttpStatus.BAD_REQUEST, "请填写改派原因");
        }

        Order order = orderMapper.selectOne(new LambdaQueryWrapper<Order>()
                .eq(Order::getOrderNo, orderNo));
        if (order == null || !customerId.equals(order.getCustomerId())) {
            throw new BizException(HttpStatus.NOT_FOUND, "订单不存在");
        }

        OrderStatus from;
        try {
            from = OrderStatus.valueOf(order.getStatus());
        } catch (Exception e) {
            throw new BizException(HttpStatus.CONFLICT, "订单状态异常");
        }
        if (from != OrderStatus.ASSIGNED
                && from != OrderStatus.DELIVERING
                && from != OrderStatus.ABNORMAL) {
            throw new BizException(HttpStatus.CONFLICT, "当前状态不允许改派");
        }

        // ASSIGNED / DELIVERING 先进入异常，再回到待分配
        if (from == OrderStatus.ASSIGNED || from == OrderStatus.DELIVERING) {
            TaskStateMachine.assertTransition(from, OrderStatus.ABNORMAL);
        }
        TaskStateMachine.assertTransition(OrderStatus.ABNORMAL, OrderStatus.PENDING_ASSIGN);

        order.setStatus(OrderStatus.PENDING_ASSIGN.name());
        order.setAbnormalReason(reassignReason);
        order.setPushed(false);
        orderMapper.updateById(order);

        // updateById 默认忽略 null，需要显式清空 wave_id
        orderMapper.update(null, new LambdaUpdateWrapper<Order>()
                .eq(Order::getId, order.getId())
                .set(Order::getWaveId, null));

        OrderStatusLog log = new OrderStatusLog();
        log.setOrderId(order.getId());
        log.setFromStatus(from.name());
        log.setToStatus(OrderStatus.PENDING_ASSIGN.name());
        log.setOperatorId(customerId);
        log.setRemark(reassignReason);
        log.setCreatedAt(LocalDateTime.now());
        orderStatusLogMapper.insert(log);

        // 订单改派后状态/波次已变化：删除订单详情缓存
        cacheService.delete(CacheService.orderDetailKey(order.getId()));
    }

    private CustomerAddress requireOwnAddress(Long addressId, Long customerId) {
        CustomerAddress address = addressMapper.selectById(addressId);
        if (address == null) {
            throw new BizException(HttpStatus.NOT_FOUND, "地址不存在");
        }
        if (!customerId.equals(address.getCustomerId())) {
            throw new BizException(HttpStatus.BAD_REQUEST, "地址不属于当前商户");
        }
        return address;
    }

    private Product requireOnSaleProduct(CartItem cart) {
        Product product = productMapper.selectById(cart.getProductId());
        if (product == null) {
            throw new BizException(HttpStatus.NOT_FOUND, "商品不存在");
        }
        if (!ProductStatus.ON_SALE.name().equals(product.getStatus())) {
            throw new BizException(HttpStatus.CONFLICT, "商品已下架");
        }
        return product;
    }

    private void validateQuantity(Product product, int quantity) {
        int minOrderQty = product.getMinOrderQty() == null ? 1 : product.getMinOrderQty();
        int stepQty = product.getStepQty() == null ? 1 : product.getStepQty();
        if (quantity < minOrderQty) {
            throw new BizException(HttpStatus.BAD_REQUEST, "数量不满足起订量");
        }
        if (stepQty > 0 && quantity % stepQty != 0) {
            throw new BizException(HttpStatus.BAD_REQUEST, "数量不满足步长");
        }
        if (product.getStock() == null || product.getStock() < quantity) {
            throw new BizException(HttpStatus.CONFLICT, "库存不足");
        }
    }

    private BigDecimal resolveUnitPrice(Long customerId, Product product) {
        CustomerPrice customerPrice = customerPriceMapper.selectOne(
                new LambdaQueryWrapper<CustomerPrice>()
                        .eq(CustomerPrice::getCustomerId, customerId)
                        .eq(CustomerPrice::getProductId, product.getId()));
        BigDecimal price = customerPrice == null ? product.getBasePrice() : customerPrice.getPrice();
        return nvl(price, BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
    }

    private void writeStatusLog(Long orderId, Long operatorId, String remark) {
        OrderStatusLog log = new OrderStatusLog();
        log.setOrderId(orderId);
        log.setFromStatus(null);
        log.setToStatus(OrderStatus.PENDING_PAYMENT.name());
        log.setOperatorId(operatorId);
        log.setRemark(remark);
        log.setCreatedAt(LocalDateTime.now());
        orderStatusLogMapper.insert(log);
    }

    private BigDecimal nvl(BigDecimal value, BigDecimal fallback) {
        return value == null ? fallback : value;
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
