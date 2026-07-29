package mdcpractice.demo.filter;

import jakarta.servlet.*;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.UUID;

//@Component
//@Order(Ordered.HIGHEST_PRECEDENCE)
//public class MdcFilter implements Filter {
//
//    @Override
//    public void doFilter(ServletRequest request, ServletResponse response, FilterChain filterChain)
//        throws IOException, ServletException {
//        try {
//            String requsetId = UUID.randomUUID().toString().substring(0, 8);
//            MDC.put("requestId", requsetId);
//            filterChain.doFilter(request, response);
//        } finally {
//            MDC.clear();
//        }
//    }
//}
