package mdcpractice.demo.filter;

import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.util.ContentCachingRequestWrapper;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Enumeration;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
@Slf4j
@Order(Ordered.HIGHEST_PRECEDENCE)
public class MdcFilter implements Filter {

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain filterChain)
        throws IOException, ServletException {

        HttpServletRequest httpRequest = (HttpServletRequest)  request;
        HttpServletResponse httpResponse = (HttpServletResponse)  response;

        ContentCachingRequestWrapper wrappedRequest = new ContentCachingRequestWrapper(httpRequest, 1024 * 10);
        ContentCachingResponseWrapper wrappedResponse = new ContentCachingResponseWrapper(httpResponse);

        try {
            String requestId = UUID.randomUUID().toString().substring(0, 8);

            log.info("REQUEST: {} {}", httpRequest.getMethod(), httpRequest.getRequestURI());
            log.info("Headers: {}", collectHeaders(httpRequest));

            MDC.put("requestId", requestId);

            filterChain.doFilter(wrappedRequest, wrappedResponse);

            String reqBody = new String(wrappedRequest.getContentAsByteArray(),
                    StandardCharsets.UTF_8);

            String resBody = new String(wrappedResponse.getContentAsByteArray(),
                    StandardCharsets.UTF_8);

            log.info("Request Body: {}", reqBody);
            log.info("Response Body: {} (status={})", resBody, wrappedResponse.getStatus());
        } finally {
            wrappedResponse.copyBodyToResponse();
            MDC.clear();
        }
    }

    private String collectHeaders(HttpServletRequest req) {
        StringBuilder sb = new StringBuilder();
        Enumeration<String> names = req.getHeaderNames();

        while(names.hasMoreElements()) {
            String name = names.nextElement();
            sb.append(name).append("=").append(req.getHeader(name)).append(", ");
        }
        return sb.toString();
    }
}
