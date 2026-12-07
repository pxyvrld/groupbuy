package pl.groupbuy.auth.web;

import java.util.UUID;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import pl.groupbuy.auth.service.AuthService;

/** Data of the logged-in user. The principal set by {@link JwtAuthFilter} is the user id. */
@RestController
public class MeController {

    private final AuthService authService;

    public MeController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping("/api/me")
    public UserDto me(@AuthenticationPrincipal UUID userId) {
        return UserDto.from(authService.getUser(userId));
    }
}
