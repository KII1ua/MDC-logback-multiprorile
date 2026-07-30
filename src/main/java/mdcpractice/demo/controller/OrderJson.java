package mdcpractice.demo.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mdcpractice.demo.dto.OrderRequest;
import mdcpractice.demo.service.OrderService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@Slf4j
public class OrderJson {
    private final OrderService orderService;

    @PostMapping("/orders/json")
    public String orderJson(@RequestBody OrderRequest req) {
        log.info("주문 요청 수신 item={} quantity={}", req.item(), req.quantity());
        return orderService.placeOrder(req.item());
    }
}
