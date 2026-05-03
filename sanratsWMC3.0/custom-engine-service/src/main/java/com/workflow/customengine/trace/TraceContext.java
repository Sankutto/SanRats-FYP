package com.workflow.customengine.trace;

import org.slf4j.MDC;

import java.util.UUID;

public final class TraceContext {

    public static final String TRACE_ID_HEADER = "X-Trace-Id";
    public static final String TRACE_ID_KEY = "traceId";
    private static final ThreadLocal<String> CURRENT_TRACE = new ThreadLocal<>();

    private TraceContext() {
    }

    public static String currentTraceId() {
        return CURRENT_TRACE.get();
    }

    public static String ensureTraceId() {
        String current = CURRENT_TRACE.get();
        if (current == null || current.isBlank()) {
            current = UUID.randomUUID().toString();
            setTraceId(current);
        }
        return current;
    }

    public static void setTraceId(String traceId) {
        CURRENT_TRACE.set(traceId);
        MDC.put(TRACE_ID_KEY, traceId);
    }

    public static void clear() {
        CURRENT_TRACE.remove();
        MDC.remove(TRACE_ID_KEY);
    }
}
