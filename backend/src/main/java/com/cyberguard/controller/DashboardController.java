package com.cyberguard.controller;

import com.cyberguard.security.CurrentUser;
import com.cyberguard.service.DashboardService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
public class DashboardController {
    private final CurrentUser current;
    private final DashboardService dashboard;

    public DashboardController(CurrentUser current, DashboardService dashboard) {
        this.current = current;
        this.dashboard = dashboard;
    }

    @GetMapping("/api/dashboard")
    public Map<String, Object> client() {
        return dashboard.client(current.get());
    }

    @GetMapping("/api/admin/dashboard")
    public Map<String, Object> admin() {
        return dashboard.admin();
    }
}
