package com.nikhil.distributedsearch.interceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.ModelAndView;

@Component
public class RequestInterceptor implements HandlerInterceptor {
    @Override
    public boolean preHandle(HttpServletRequest request,
                             HttpServletResponse response, Object object) throws Exception {
        String tenantID = request.getHeader("TenantID");
        String path = request.getRequestURI();
        boolean isActuatorEndpoint = path.startsWith("/actuator");

        if (!isActuatorEndpoint && tenantID == null) {
            response.getWriter().write("TenantID not present in the Request Header");
            response.setStatus(400);
            return false;
        }
        if(!isActuatorEndpoint && !tenantID.equals("tenant1") && !tenantID.equals("tenant2")) {
            response.getWriter().write("Invalid TenantID present in the Request Header");
            response.setStatus(400);
            return false;
        }
        TenantContext.setCurrentTenant(tenantID);
        return true;
    }

    @Override
    public void postHandle(
            HttpServletRequest request, HttpServletResponse response, Object handler, ModelAndView modelAndView) {
        TenantContext.clear();
    }
}
