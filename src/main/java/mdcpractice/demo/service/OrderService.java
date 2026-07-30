package mdcpractice.demo.service;

import lombok.extern.slf4j.Slf4j;
import mdcpractice.demo.dto.OrderRequest;
import org.springframework.stereotype.Service;

import java.util.concurrent.ThreadLocalRandom;

@Service
@Slf4j
public class OrderService {

    public String placeOrder(String item) {
        log.info("주문 처리 시작 item={}", item);

        sleepRandom();

        log.info("재고 확인 완료 item={}", item);

        sleepRandom();
        log.info("결제 승인 완료 item={}", item);

        String orderId = "ORD-" + System.nanoTime() % 10000;
        log.info("주문 처리 종료 orderId={}", orderId);
        return orderId;
    }


    private void sleepRandom() {
        try {
            Thread.sleep(ThreadLocalRandom.current().nextLong(50, 300));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
