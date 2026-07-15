package com.prepline.controller;

import com.prepline.dto.DashboardSummaryResponse;
import com.prepline.model.entity.AppUser;
import com.prepline.repository.AppUserRepository;
import com.prepline.service.DashboardService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardApiController {
    private final DashboardService dashboardService;
    private final AppUserRepository userRepository;

    public DashboardApiController(DashboardService dashboardService, AppUserRepository userRepository) {
        this.dashboardService = dashboardService;
        this.userRepository = userRepository;
    }

    @GetMapping("/summary")
    public DashboardSummaryResponse summary(@AuthenticationPrincipal UserDetails principal) {
        AppUser user = userRepository.findByEmail(principal.getUsername())
                .orElseThrow(() -> new java.util.NoSuchElementException("Account not found."));
        return dashboardService.summary(user);
    }
}
