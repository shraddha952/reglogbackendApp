
package reglog_backend;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import reglog_backend.entity.User;
import reglog_backend.repository.UserRepository;

@Configuration
public class AdminPasswordReset {

    @Bean
    public CommandLineRunner resetAdminPassword(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder) {

        return args -> {

            User admin = userRepository.findByEmail(
                "shraddhamadabhavi28@gmail.com"
            );

            if (admin == null) {
                System.out.println("Admin account not found!");
                return;
            }

            admin.setPassword(
                passwordEncoder.encode("LittleWonders@123")
            );

            admin.setRole("ADMIN");

            userRepository.save(admin);

            System.out.println("Admin password reset successfully!");
        };
    }
}

