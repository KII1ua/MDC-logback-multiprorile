package mdcpractice.demo.user.interfaces;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import mdcpractice.demo.common.AuthTokenStore;
import mdcpractice.demo.common.LoginCheckInterceptor;
import mdcpractice.demo.user.application.UserApplicationService;
import mdcpractice.demo.user.domain.User;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class UserController {
    private static final String LOGIN_USER = "LOGIN_USER";
    private final UserApplicationService service;
    private final AuthTokenStore authTokenStore;

    @PostMapping("/register")
    public UserResponse register(@RequestBody UserRegisterReq req) {
        return UserResponse.from(service.register(req.userId(), req.password(), req.phoneNumber(), req.name(), req.age()));
    }

    @PostMapping("/login")
    public UserResponse login(@RequestBody UserLoginReq req, HttpServletRequest request) {
        User user = service.login(req.userId(), req.password());

        String token = authTokenStore.create(user.getUserId());

        return UserResponse.from(user);
    }

    @GetMapping("/me")
    public UserResponse me(HttpServletRequest request) {
        String userId = (String) request.getAttribute(LoginCheckInterceptor.LOGIN_USER_ID);

        return UserResponse.from(service.findByUserId(userId));
    }
}
