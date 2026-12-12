
package reglog_backend.controller;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import reglog_backend.dto.ChangePasswordRequest;
import reglog_backend.dto.LoginRequest;
import reglog_backend.dto.RegisterRequest;
import reglog_backend.dto.ResetPasswordRequest;
import reglog_backend.dto.SendOtpRequest;
import reglog_backend.service.PasswordResetService;
import reglog_backend.service.UserService;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserService userService;
    private final PasswordResetService passwordResetService;

    public AuthController(
            UserService userService,
            PasswordResetService passwordResetService) {

        this.userService = userService;
        this.passwordResetService = passwordResetService;
    }

    // Customer Registration
    @PostMapping("/register")
    public String register(@RequestBody RegisterRequest request) {
        return userService.registerUser(request);
    }

    // Customer Login
    @PostMapping("/login")
    public String login(@RequestBody LoginRequest request) {
        return userService.loginUser(
            request.getEmail(),
            request.getPassword()
        );
    }

    // Admin Login
    @PostMapping("/admin-login")
    public String adminLogin(@RequestBody LoginRequest request) {
        return userService.loginAdmin(
            request.getEmail(),
            request.getPassword()
        );
    }

    // Change Password
    @PostMapping("/change-password")
    public String changePassword(
            @RequestBody ChangePasswordRequest request) {
        return userService.changePassword(request);
    }

    // Forgot Password - Send OTP
    @PostMapping("/forgot-password")
    public String forgotPassword(
            @RequestBody SendOtpRequest request) {

        passwordResetService.generateAndSendOtp(
            request.getEmail()
        );

        return "OTP sent successfully. Please check your email.";
    }

    // Reset Password after OTP verification
    @PostMapping("/reset-password")
    public String resetPassword(
            @RequestBody ResetPasswordRequest request) {

        return passwordResetService.resetPassword(
            request.getEmail(),
            request.getOtp(),
            request.getNewPassword()
        );
    }
}
