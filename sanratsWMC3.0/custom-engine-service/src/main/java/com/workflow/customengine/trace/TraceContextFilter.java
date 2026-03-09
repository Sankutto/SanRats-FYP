package com.workflow.customengine.trace;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

@Component
public class TraceContextFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        String incomingTrace = request.getHeader(TraceContext.TRACE_ID_HEADER);
        String traceId = (incomingTrace == null || incomingTrace.isBlank())
            ? UUID.randomUUID().toString()
            : incomingTrace;

        try {
            TraceContext.setTraceId(traceId);
            request.setAttribute(TraceContext.TRACE_ID_KEY, traceId);
            response.setHeader(TraceContext.TRACE_ID_HEADER, traceId);
            filterChain.doFilter(request, response);
        } finally {
            TraceContext.clear();
        }
    }
}
