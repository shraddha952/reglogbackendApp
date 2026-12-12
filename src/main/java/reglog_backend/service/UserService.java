
package reglog_backend.service;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import reglog_backend.dto.ChangePasswordRequest;
import reglog_backend.dto.RegisterRequest;
import reglog_backend.entity.User;
import reglog_backend.repository.UserRepository;
import reglog_backend.security.JwtUtil;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    public UserService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtUtil jwtUtil) {

        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
    }

    // Customer Registration
    public String registerUser(RegisterRequest request) {

        if (userRepository.existsByEmail(request.getEmail())) {
            return "Email already exists";
        }

        if (userRepository.existsByUsername(request.getUsername())) {
            return "Username already exists";
        }

        User user = new User();

        user.setFullName(request.getFullName());
        user.setEmail(request.getEmail());
        user.setUsername(request.getUsername());
        user.setPassword(
            passwordEncoder.encode(request.getPassword())
        );
        user.setRole("CUSTOMER");

        userRepository.save(user);

        return "User registered successfully";
    }

    // Customer Login
    public String loginUser(String email, String password) {

        User user = userRepository.findByEmail(email);

        if (user == null) {
            throw new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "User not found"
            );
        }

        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Invalid password"
            );
        }

        return jwtUtil.generateToken(user.getEmail());
    }

    // Admin Login
    public String loginAdmin(String email, String password) {

        User user = userRepository.findByEmail(email);

        if (user == null) {
            throw new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Admin not found"
            );
        }

        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Invalid password"
            );
        }

        if (!"ADMIN".equals(user.getRole())) {
            throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Access denied. Admin only."
            );
        }

        return jwtUtil.generateToken(
            user.getEmail(),
            user.getRole()
        );
    }

    // Change Password
    public String changePassword(ChangePasswordRequest request) {

        User user = userRepository.findByUsername(
            request.getUsername()
        );

        if (user == null) {
            return "User not found";
        }

        if (!passwordEncoder.matches(
                request.getOldPassword(),
                user.getPassword())) {

            return "Incorrect old password";
        }

        user.setPassword(
            passwordEncoder.encode(request.getNewPassword())
        );

        userRepository.save(user);

        return "Password changed successfully";
    }

    // Forgot Password - Reset Password After OTP Verification
    public String resetPasswordAfterOtp(
            String email,
            String newPassword) {

        User user = userRepository.findByEmail(email);

        if (user == null) {
            throw new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Account not found"
            );
        }

        if (newPassword == null || newPassword.length() < 8) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Password must contain at least 8 characters"
            );
        }

        user.setPassword(
            passwordEncoder.encode(newPassword)
        );

        userRepository.save(user);

        return "Password reset successfully";
    }
}
