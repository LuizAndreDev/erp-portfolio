package com.luizandre.erp.tenant;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

@Component
public class DevTenantFilter extends OncePerRequestFilter {

    @Value("${appdev.user-id:}")
    private String devUserId;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        try {
            if (devUserId != null && !devUserId.isBlank()) {
                TenantContext.set(UUID.fromString(devUserId));
            }
            chain.doFilter(request, response);
        } finally {
            TenantContext.clear();
        }
    }
}