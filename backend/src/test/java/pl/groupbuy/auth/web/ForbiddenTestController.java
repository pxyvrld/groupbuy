package pl.groupbuy.auth.web;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Test-only endpoint that denies access to an authenticated user, so the 403 response can be
 * checked before any real endpoint uses authorization rules. Found by component scanning in the
 * shared integration test context.
 */
@RestController
class ForbiddenTestController {

    static final String PATH = "/api/test/forbidden";

    @GetMapping(PATH)
    String forbidden() {
        throw new AccessDeniedException("Test endpoint denies everyone");
    }
}
