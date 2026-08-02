package mdcpractice.demo.user.interfaces;

import lombok.RequiredArgsConstructor;
import mdcpractice.demo.user.application.UserApplicationService;
import mdcpractice.demo.user.domain.User;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class UserController {
    private final UserApplicationService service;

    @PostMapping("/register")
    public User register(@RequestBody UserRegisterReq req) {
        return service.register(req.userId(), req.password(), req.phoneNumber(), req.name(), req.age());
    }
}
