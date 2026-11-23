package br.com.ecommerce.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Numbers for the admin summary. "Sales" always means orders that were not canceled, at their full total
 * (products minus discount plus shipping). The period is the last {@code days} days including today, and is
 * compared with the {@code days} days right before it.
 */
public record DashboardResponse(
        int days,
        LocalDate from,
        LocalDate to,
        Sales sales,
        Today today,
        Pending pending,
        long newCustomers,
        long canceledOrders,
        List<Day> daily,
        List<TopProductResponse> topProducts,
        LowStock lowStock,
        List<AdminOrderSummaryResponse> recentOrders
) {

    public record Sales(
            BigDecimal revenue,
            long orders,
            BigDecimal averageTicket,
            BigDecimal previousRevenue,
            long previousOrders,
            /** Percent change against the previous period; null when the previous period had no sales. */
            BigDecimal revenueChangePct,
            BigDecimal ordersChangePct
    ) {
    }

    public record Today(BigDecimal revenue, long orders) {
    }

    /** What needs someone to act, regardless of the chosen period. */
    public record Pending(long toProcess, long toShip, long inTransit, long stalled) {
    }

    public record Day(LocalDate date, BigDecimal revenue, long orders) {
    }

    public record LowStock(int threshold, long total, List<Item> items) {
        public record Item(Long variationId, Long productId, String productName, String sku,
                           String size, String color, int stock) {
        }
    }
}
