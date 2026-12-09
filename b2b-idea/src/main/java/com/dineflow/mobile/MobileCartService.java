package com.dineflow.mobile;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dineflow.common.BizException;
import com.dineflow.common.enums.ProductStatus;
import com.dineflow.customer.entity.CustomerPrice;
import com.dineflow.customer.mapper.CustomerPriceMapper;
import com.dineflow.mobile.dto.MobileCartAddRequest;
import com.dineflow.mobile.dto.MobileCartItemResponse;
import com.dineflow.mobile.dto.MobileCartUpdateRequest;
import com.dineflow.order.entity.CartItem;
import com.dineflow.order.mapper.CartItemMapper;
import com.dineflow.product.entity.Product;
import com.dineflow.product.mapper.ProductMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 小程序购物车：加购合并、数量/勾选修改、删除、清空，并标记失效商品。
 */
@Service
@RequiredArgsConstructor
public class MobileCartService {

    private final CartItemMapper cartItemMapper;
    private final ProductMapper productMapper;
    private final CustomerPriceMapper customerPriceMapper;

    @Transactional(readOnly = true)
    public List<MobileCartItemResponse> list(Long customerId) {
        List<CartItem> items = cartItemMapper.selectList(new LambdaQueryWrapper<CartItem>()
                .eq(CartItem::getCustomerId, customerId)
                .orderByDesc(CartItem::getCreatedAt)
                .orderByDesc(CartItem::getId));
        if (items.isEmpty()) {
            return List.of();
        }
        Map<Long, Product> products = loadProducts(items);
        Map<Long, BigDecimal> prices = loadPrices(customerId, items);
        return items.stream()
                .map(item -> toResponse(item, products.get(item.getProductId()),
                        prices.get(item.getProductId())))
                .toList();
    }

    @Transactional
    public MobileCartItemResponse add(Long customerId, MobileCartAddRequest request) {
        if (request == null || request.productId() == null) {
            throw new BizException(HttpStatus.BAD_REQUEST, "请选择商品");
        }
        int quantity = request.quantity() == null ? 0 : request.quantity();
        if (quantity < 1) {
            throw new BizException(HttpStatus.BAD_REQUEST, "数量必须大于 0");
        }

        Product product = productMapper.selectById(request.productId());
        if (product == null) {
            throw new BizException(HttpStatus.NOT_FOUND, "商品不存在");
        }
        if (!ProductStatus.ON_SALE.name().equals(product.getStatus())) {
            throw new BizException(HttpStatus.CONFLICT, "商品已下架");
        }

        CartItem existing = cartItemMapper.selectOne(new LambdaQueryWrapper<CartItem>()
                .eq(CartItem::getCustomerId, customerId)
                .eq(CartItem::getProductId, product.getId()));
        if (existing != null) {
            existing.setQuantity(existing.getQuantity() + quantity);
            cartItemMapper.updateById(existing);
            return toResponse(existing, product,
                    customerPrice(customerId, product.getId(), product.getBasePrice()));
        }

        CartItem item = new CartItem();
        item.setCustomerId(customerId);
        item.setProductId(product.getId());
        item.setQuantity(quantity);
        item.setChecked(true);
        item.setCreatedAt(LocalDateTime.now());
        cartItemMapper.insert(item);
        return toResponse(item, product,
                customerPrice(customerId, product.getId(), product.getBasePrice()));
    }

    @Transactional
    public MobileCartItemResponse update(Long customerId, Long itemId,
                                         MobileCartUpdateRequest request) {
        CartItem item = requireItem(customerId, itemId);
        if (request != null && request.quantity() != null) {
            if (request.quantity() < 1) {
                throw new BizException(HttpStatus.BAD_REQUEST, "数量必须大于 0");
            }
            item.setQuantity(request.quantity());
        }
        if (request != null && request.checked() != null) {
            item.setChecked(request.checked());
        }
        cartItemMapper.updateById(item);
        Product product = productMapper.selectById(item.getProductId());
        return toResponse(item, product, product == null ? null
                : customerPrice(customerId, product.getId(), product.getBasePrice()));
    }

    @Transactional
    public void delete(Long customerId, Long itemId) {
        CartItem item = requireItem(customerId, itemId);
        cartItemMapper.deleteById(item.getId());
    }

    @Transactional
    public void clear(Long customerId, boolean checkedOnly) {
        cartItemMapper.delete(new LambdaQueryWrapper<CartItem>()
                .eq(CartItem::getCustomerId, customerId)
                .eq(checkedOnly, CartItem::getChecked, true));
    }

    private CartItem requireItem(Long customerId, Long itemId) {
        CartItem item = cartItemMapper.selectById(itemId);
        if (item == null || !customerId.equals(item.getCustomerId())) {
            throw new BizException(HttpStatus.NOT_FOUND, "购物车项不存在");
        }
        return item;
    }

    private Map<Long, Product> loadProducts(List<CartItem> items) {
        List<Long> ids = items.stream().map(CartItem::getProductId).distinct().toList();
        return productMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity(), (a, b) -> a));
    }

    private Map<Long, BigDecimal> loadPrices(Long customerId, List<CartItem> items) {
        List<Long> ids = items.stream().map(CartItem::getProductId).distinct().toList();
        return customerPriceMapper.selectList(new LambdaQueryWrapper<CustomerPrice>()
                        .eq(CustomerPrice::getCustomerId, customerId)
                        .in(CustomerPrice::getProductId, ids))
                .stream()
                .collect(Collectors.toMap(CustomerPrice::getProductId, CustomerPrice::getPrice,
                        (a, b) -> a));
    }

    private BigDecimal customerPrice(Long customerId, Long productId, BigDecimal fallback) {
        CustomerPrice price = customerPriceMapper.selectOne(
                new LambdaQueryWrapper<CustomerPrice>()
                        .eq(CustomerPrice::getCustomerId, customerId)
                        .eq(CustomerPrice::getProductId, productId));
        BigDecimal value = price == null ? fallback : price.getPrice();
        return value == null ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : value.setScale(2, RoundingMode.HALF_UP);
    }

    private MobileCartItemResponse toResponse(CartItem item, Product product, BigDecimal price) {
        int quantity = item.getQuantity() == null ? 0 : item.getQuantity();
        BigDecimal unitPrice = price == null
                ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : price.setScale(2, RoundingMode.HALF_UP);
        BigDecimal amount = unitPrice.multiply(BigDecimal.valueOf(quantity))
                .setScale(2, RoundingMode.HALF_UP);

        String reason = null;
        if (product == null) {
            reason = "商品不存在";
        } else if (!ProductStatus.ON_SALE.name().equals(product.getStatus())) {
            reason = "商品已下架";
        } else if (product.getStock() == null || product.getStock() < quantity) {
            reason = "库存不足";
        } else if (product.getMinOrderQty() != null && quantity < product.getMinOrderQty()) {
            reason = "低于起订量";
        }

        return new MobileCartItemResponse(
                item.getId(),
                item.getProductId(),
                product == null ? null : product.getName(),
                product == null ? null : product.getImageUrl(),
                product == null ? null : product.getSpec(),
                unitPrice,
                quantity,
                item.getChecked(),
                product == null || product.getStock() == null ? 0 : product.getStock(),
                product == null ? null : product.getMinOrderQty(),
                product == null ? null : product.getStepQty(),
                amount,
                reason != null,
                reason);
    }
}
