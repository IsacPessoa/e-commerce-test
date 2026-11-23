package br.com.ecommerce.backend.service;

import br.com.ecommerce.backend.dto.AdminOrderSummaryResponse;
import br.com.ecommerce.backend.dto.DashboardResponse;
import br.com.ecommerce.backend.dto.DashboardResponse.Day;
import br.com.ecommerce.backend.dto.DashboardResponse.LowStock;
import br.com.ecommerce.backend.dto.DashboardResponse.Pending;
import br.com.ecommerce.backend.dto.DashboardResponse.Sales;
import br.com.ecommerce.backend.dto.DashboardResponse.Today;
import br.com.ecommerce.backend.entity.OrderStatus;
import br.com.ecommerce.backend.entity.ProductVariation;
import br.com.ecommerce.backend.entity.Role;
import br.com.ecommerce.backend.exception.BadRequestException;
import br.com.ecommerce.backend.repository.OrderItemRepository;
import br.com.ecommerce.backend.repository.OrderRepository;
import br.com.ecommerce.backend.repository.OrderRepository.DailySales;
import br.com.ecommerce.backend.repository.OrderRepository.SalesTotals;
import br.com.ecommerce.backend.repository.ProductVariationRepository;
import br.com.ecommerce.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class DashboardService {

    static final int MAX_DAYS = 365;
    static final int TOP_PRODUCTS = 5;
    static final int LOW_STOCK_ROWS = 10;
    static final int RECENT_ORDERS = 6;
    /** A paid order that nobody started preparing (or an order being prepared) for this long needs attention. */
    static final int STALLED_AFTER_HOURS = 48;

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final ProductVariationRepository variationRepository;
    private final UserRepository userRepository;
    private final OrderService orderService;

    @Transactional(readOnly = true)
    public DashboardResponse build(int days, int lowStockThreshold) {
        if (days < 1 || days > MAX_DAYS) {
            throw new BadRequestException("days must be between 1 and " + MAX_DAYS);
        }
        if (lowStockThreshold < 0 || lowStockThreshold > 1000) {
            throw new BadRequestException("lowStock must be between 0 and 1000");
        }

        LocalDate today = LocalDate.now();
        LocalDateTime end = today.plusDays(1).atStartOfDay();        // exclusive: includes all of today
        LocalDateTime start = today.minusDays(days - 1L).atStartOfDay();
        LocalDateTime previousStart = start.minusDays(days);

        SalesTotals current = orderRepository.salesBetween(start, end);
        SalesTotals previous = orderRepository.salesBetween(previousStart, start);
        SalesTotals todayTotals = orderRepository.salesBetween(today.atStartOfDay(), end);

        BigDecimal revenue = current.getRevenue();
        long orders = current.getOrders();
        Sales sales = new Sales(
                revenue, orders,
                orders == 0 ? BigDecimal.ZERO : revenue.divide(BigDecimal.valueOf(orders), 2, RoundingMode.HALF_UP),
                previous.getRevenue(), previous.getOrders(),
                changePct(revenue, previous.getRevenue()),
                changePct(BigDecimal.valueOf(orders), BigDecimal.valueOf(previous.getOrders())));

        Map<OrderStatus, Long> byStatus = new HashMap<>();
        orderRepository.countByStatus().forEach(row -> byStatus.put(row.getStatus(), row.getTotal()));
        long stalled = orderRepository.countByStatusInAndCreatedAtBefore(
                Set.of(OrderStatus.PAID, OrderStatus.PROCESSING), LocalDateTime.now().minusHours(STALLED_AFTER_HOURS));
        Pending pending = new Pending(
                byStatus.getOrDefault(OrderStatus.PAID, 0L),
                byStatus.getOrDefault(OrderStatus.PROCESSING, 0L),
                byStatus.getOrDefault(OrderStatus.SHIPPED, 0L),
                stalled);

        List<LowStock.Item> lowStockItems = variationRepository
                .findLowStock(lowStockThreshold, PageRequest.of(0, LOW_STOCK_ROWS)).stream()
                .map(DashboardService::toLowStockItem)
                .toList();

        List<AdminOrderSummaryResponse> recent = orderService.listAll(null, 0, RECENT_ORDERS).getContent().stream()
                .map(AdminOrderSummaryResponse::from)
                .toList();

        return new DashboardResponse(
                days, start.toLocalDate(), today,
                sales,
                new Today(todayTotals.getRevenue(), todayTotals.getOrders()),
                pending,
                userRepository.countByRoleAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(Role.CUSTOMER, start, end),
                orderRepository.countByStatusAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
                        OrderStatus.CANCELED, start, end),
                dailySeries(start, end, today),
                orderItemRepository.topProducts(start, end, PageRequest.of(0, TOP_PRODUCTS)),
                new LowStock(lowStockThreshold, variationRepository.countLowStock(lowStockThreshold), lowStockItems),
                recent);
    }

    /** One entry per day of the period, zeros included, so the chart has no holes. */
    private List<Day> dailySeries(LocalDateTime start, LocalDateTime end, LocalDate today) {
        Map<LocalDate, DailySales> byDay = new HashMap<>();
        orderRepository.dailySalesBetween(start, end).forEach(row -> byDay.put(row.getDay(), row));

        List<Day> days = new ArrayList<>();
        for (LocalDate d = start.toLocalDate(); !d.isAfter(today); d = d.plusDays(1)) {
            DailySales row = byDay.get(d);
            days.add(row == null ? new Day(d, BigDecimal.ZERO, 0) : new Day(d, row.getRevenue(), row.getOrders()));
        }
        return days;
    }

    static BigDecimal changePct(BigDecimal current, BigDecimal previous) {
        if (previous.signum() == 0) {
            return null;
        }
        return current.subtract(previous).multiply(BigDecimal.valueOf(100))
                .divide(previous, 1, RoundingMode.HALF_UP);
    }

    private static LowStock.Item toLowStockItem(ProductVariation v) {
        return new LowStock.Item(v.getId(), v.getProduct().getId(), v.getProduct().getName(), v.getSku(),
                v.getSize(), v.getColor(), v.getStockQuantity());
    }
}
