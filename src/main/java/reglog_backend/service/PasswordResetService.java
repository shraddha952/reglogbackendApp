
package reglog_backend.service;

import java.security.SecureRandom;
import java.time.LocalDateTime;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import reglog_backend.entity.PasswordResetOtp;
import reglog_backend.repository.PasswordResetOtpRepository;

@Service
public class PasswordResetService {

    private final PasswordResetOtpRepository otpRepository;
    private final EmailService emailService;
    private final UserService userService;

    private final SecureRandom secureRandom = new SecureRandom();

    public PasswordResetService(
            PasswordResetOtpRepository otpRepository,
            EmailService emailService,
            UserService userService) {

        this.otpRepository = otpRepository;
        this.emailService = emailService;
        this.userService = userService;
    }

    // Generate and send OTP
    @Transactional
    public void generateAndSendOtp(String email) {

        if (email == null || email.trim().isEmpty()) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST, "Email is required"
            );
        }

        String otp = String.format(
            "%06d", secureRandom.nextInt(1000000)
        );

        otpRepository.deleteByEmail(email);

        PasswordResetOtp resetOtp = new PasswordResetOtp(
            email,
            otp,
            LocalDateTime.now().plusMinutes(5)
        );

        otpRepository.save(resetOtp);

        emailService.sendOtpEmail(email, otp);
    }

    // Verify OTP
    public boolean verifyOtp(String email, String otp) {

        if (email == null || otp == null) {
            return false;
        }

        return otpRepository.findByEmail(email)
            .filter(savedOtp ->
                savedOtp.getExpiryTime().isAfter(LocalDateTime.now()))
            .filter(savedOtp ->
                savedOtp.getOtp().equals(otp))
            .isPresent();
    }

    // Verify OTP and reset password together
    @Transactional
    public String resetPassword(
            String email,
            String otp,
            String newPassword) {

        if (!verifyOtp(email, otp)) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Invalid or expired OTP"
            );
        }

        String result = userService.resetPasswordAfterOtp(
            email, newPassword
        );

        otpRepository.deleteByEmail(email);

        return result;
    }
}
