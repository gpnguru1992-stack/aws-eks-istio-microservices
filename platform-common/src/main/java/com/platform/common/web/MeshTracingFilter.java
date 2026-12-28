package com.platform.common.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Propagates Istio/Envoy distributed tracing headers (x-request-id, traceparent, x-b3-*)
 * and X-Correlation-Id into SLF4J MDC (for Splunk JSON logs) and a ThreadLocal map
 * so outbound RestClient calls preserve mesh traces.
 */
@Component
public class MeshTracingFilter extends OncePerRequestFilter {

    public static final String CORRELATION_HEADER = "X-Correlation-Id";
    public static final String MDC_CORRELATION_ID = "correlationId";
    public static final String MDC_TRACE_ID = "traceId";
    public static final String MDC_SPAN_ID = "spanId";

    public static final List<String> ENVOY_PROPAGATION_HEADERS = List.of(
            CORRELATION_HEADER,
            "x-request-id",
            "traceparent",
            "tracestate",
            "x-b3-traceid",
            "x-b3-spanid",
            "x-b3-parentspanid",
            "x-b3-sampled",
            "x-b3-flags"
    );

    private static final ThreadLocal<Map<String, String>> PROPAGATED = new ThreadLocal<>();

    public static Map<String, String> currentPropagationHeaders() {
        Map<String, String> headers = PROPAGATED.get();
        return headers == null ? Map.of() : headers;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String correlationId = request.getHeader(CORRELATION_HEADER);
        if (correlationId == null || correlationId.isBlank()) {
            correlationId = request.getHeader("x-request-id");
        }
        if (correlationId == null || correlationId.isBlank()) {
            correlationId = UUID.randomUUID().toString();
        }

        Map<String, String> outbound = new LinkedHashMap<>();
        outbound.put(CORRELATION_HEADER, correlationId);
        for (String header : ENVOY_PROPAGATION_HEADERS) {
            if (CORRELATION_HEADER.equalsIgnoreCase(header)) {
                continue;
            }
            String value = request.getHeader(header);
            if (value != null && !value.isBlank()) {
                outbound.put(header, value);
            }
        }

        String traceId = request.getHeader("x-b3-traceid");
        if (traceId == null || traceId.isBlank()) {
            String traceparent = request.getHeader("traceparent");
            if (traceparent != null && traceparent.split("-").length >= 3) {
                traceId = traceparent.split("-")[1];
            }
        }
        String spanId = request.getHeader("x-b3-spanid");

        MDC.put(MDC_CORRELATION_ID, correlationId);
        if (traceId != null && !traceId.isBlank()) {
            MDC.put(MDC_TRACE_ID, traceId);
        }
        if (spanId != null && !spanId.isBlank()) {
            MDC.put(MDC_SPAN_ID, spanId);
        }
        PROPAGATED.set(Map.copyOf(outbound));
        response.setHeader(CORRELATION_HEADER, correlationId);

        try {
            filterChain.doFilter(request, response);
        } finally {
            PROPAGATED.remove();
            MDC.remove(MDC_CORRELATION_ID);
            MDC.remove(MDC_TRACE_ID);
            MDC.remove(MDC_SPAN_ID);
        }
    }
}
