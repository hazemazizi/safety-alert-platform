package com.safetyalert.users.auth;

import com.safetyalert.users.account.UserResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
class AuthController {

    record RegisterRequest(
            @NotBlank @Email @Size(max = 254) String email,
            // BCrypt accepts at most 72 bytes, so the password is limited to 72 ASCII characters.
            @NotNull @Pattern(regexp = "[\\x20-\\x7E]{8,72}",
                    message = "must be 8 to 72 characters: letters, digits, spaces and common symbols")
            String password,
            @NotBlank @Size(max = 100) String fullName,
            @Pattern(regexp = "\\+?[0-9 ]{6,19}", message = "must be a valid phone number") String phone) {
    }

    record LoginRequest(@NotBlank String email, @NotBlank String password) {
    }

    private final AuthService auth;

    AuthController(AuthService auth) {
        this.auth = auth;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    UserResponse register(@Valid @RequestBody RegisterRequest request) {
        return UserResponse.from(
                auth.register(request.email(), request.password(), request.fullName(), request.phone()));
    }

    @PostMapping("/login")
    TokenService.AccessToken login(@Valid @RequestBody LoginRequest request) {
        return auth.login(request.email(), request.password());
    }
}
