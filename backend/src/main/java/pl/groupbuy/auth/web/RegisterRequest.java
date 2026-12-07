package pl.groupbuy.auth.web;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import pl.groupbuy.common.web.MaxUtf8Bytes;

/**
 * Body of {@code POST /api/auth/register}. The password limit of 72 bytes comes from BCrypt.
 */
public record RegisterRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(max = 100) String displayName,
        @NotBlank @Size(min = 8, max = 72) @MaxUtf8Bytes(72) String password) {

    @Override
    public String toString() {
        return "RegisterRequest[email=" + email + ", displayName=" + displayName + "]";
    }
}
