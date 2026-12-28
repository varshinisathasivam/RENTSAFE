package com.rentsafe.tenant.controller;

import com.rentsafe.auth.security.AuthenticatedUser;
import com.rentsafe.common.api.ApiResponse;
import com.rentsafe.common.api.PagedResponse;
import com.rentsafe.tenant.dto.TenantSummaryDto;
import com.rentsafe.tenant.service.TenantDirectoryService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/tenants")
public class TenantDirectoryController {

    private final TenantDirectoryService tenantDirectoryService;

    public TenantDirectoryController(TenantDirectoryService tenantDirectoryService) {
        this.tenantDirectoryService = tenantDirectoryService;
    }

    @GetMapping
    public ApiResponse<PagedResponse<TenantSummaryDto>> list(
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ApiResponse.ok(tenantDirectoryService.list(search, page, size, actor));
    }

    @GetMapping("/{id}")
    public ApiResponse<TenantSummaryDto> getById(
            @PathVariable String id,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ApiResponse.ok(tenantDirectoryService.getById(id, actor));
    }
}
