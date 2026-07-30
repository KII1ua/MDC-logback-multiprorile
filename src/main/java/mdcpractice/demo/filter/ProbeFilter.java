package mdcpractice.demo.filter;

import jakarta.servlet.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.io.IOException;

//@Component
//@Slf4j
//@Order(Ordered.HIGHEST_PRECEDENCE + 10)
//public class ProbeFilter implements Filter {
//
//    @Override
//    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
//            throws IOException, ServletException {
//        log.info("필터 구간 진입");
//        chain.doFilter(request, response);
//        log.info("필터 구간 복귀");
//    }
//}
