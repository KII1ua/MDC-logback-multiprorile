package mdcpractice.demo.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mdcpractice.demo.service.OrderService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Slf4j
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @PostMapping("/orders")
    public String order(@RequestParam String item) {
        log.info("주문 요청 수신 item={}", item);
        String orderId = orderService.placeOrder(item);
        log.info("주문 응답 반환 orderId={}", orderId);
        return orderId;
    }
}
