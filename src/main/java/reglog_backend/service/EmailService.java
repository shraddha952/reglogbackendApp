
package reglog_backend.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailService {

    @Autowired
    private JavaMailSender mailSender;

    public void sendOtpEmail(String toEmail, String otp) {

        SimpleMailMessage message = new SimpleMailMessage();

        message.setFrom("shraddhamadabhavi28@gmail.com");
        message.setTo(toEmail);
        message.setSubject("Little Wonders - Password Reset OTP");

        message.setText(
            "Hello,\n\n" +
            "Your OTP for resetting your Little Wonders password is: " + otp +
            "\n\nThis OTP is valid for 5 minutes." +
            "\n\nIf you did not request this, please ignore this email." +
            "\n\nThank you,\nLittle Wonders Team"
        );

        mailSender.send(message);
    }
}
