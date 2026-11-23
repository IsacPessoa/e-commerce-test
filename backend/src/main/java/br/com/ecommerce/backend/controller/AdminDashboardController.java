package br.com.ecommerce.backend.controller;

import br.com.ecommerce.backend.dto.DashboardResponse;
import br.com.ecommerce.backend.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/dashboard")
@RequiredArgsConstructor
public class AdminDashboardController {

    private final DashboardService dashboardService;

    @GetMapping
    public DashboardResponse get(@RequestParam(defaultValue = "30") int days,
                                 @RequestParam(defaultValue = "5") int lowStock) {
        return dashboardService.build(days, lowStock);
    }
}
