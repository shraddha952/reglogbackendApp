
package reglog_backend.controller;

import java.security.Principal;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import reglog_backend.entity.User;
import reglog_backend.repository.UserRepository;

@RestController
@RequestMapping("/api/user")
public class ProtectedController {

    private final UserRepository userRepository;

    public ProtectedController(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    // FETCH PROFILE
    @GetMapping("/profile")
    public Map<String, Object> getProfile(Principal principal) {

        User user = userRepository.findByEmail(principal.getName());

        if (user == null) {
            throw new ResponseStatusException(
                HttpStatus.NOT_FOUND, "User not found"
            );
        }

        return createProfileResponse(user);
    }

    // UPDATE PROFILE
    @PutMapping("/profile")
    public Map<String, Object> updateProfile(
            @RequestBody ProfileUpdateRequest request,
            Principal principal) {

        User user = userRepository.findByEmail(principal.getName());

        if (user == null) {
            throw new ResponseStatusException(
                HttpStatus.NOT_FOUND, "User not found"
            );
        }

        if (request.getFullName() == null ||
            request.getFullName().trim().isEmpty()) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST, "Full name is required"
            );
        }

        if (request.getUsername() == null ||
            request.getUsername().trim().isEmpty()) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST, "Username is required"
            );
        }

        String newUsername = request.getUsername().trim();

        if (!newUsername.equals(user.getUsername()) &&
            userRepository.existsByUsername(newUsername)) {

            throw new ResponseStatusException(
                HttpStatus.CONFLICT, "Username already exists"
            );
        }

        String phone = request.getPhoneNumber();

        if (phone != null && !phone.trim().isEmpty()
                && !phone.trim().matches("[0-9]{10}")) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Phone number must contain exactly 10 digits"
            );
        }

        user.setFullName(request.getFullName().trim());
        user.setUsername(newUsername);
        user.setPhoneNumber(
            phone == null || phone.trim().isEmpty()
                ? null
                : phone.trim()
        );

        userRepository.save(user);

        return createProfileResponse(user);
    }

    // SAFE PROFILE RESPONSE
    private Map<String, Object> createProfileResponse(User user) {

        Map<String, Object> profile = new LinkedHashMap<>();

        profile.put("id", user.getId());
        profile.put("fullName", user.getFullName());
        profile.put("email", user.getEmail());
        profile.put("username", user.getUsername());
        profile.put("phoneNumber", user.getPhoneNumber());

        return profile;
    }

    // PROFILE UPDATE REQUEST
    public static class ProfileUpdateRequest {

        private String fullName;
        private String username;
        private String phoneNumber;

        public String getFullName() {
            return fullName;
        }

        public void setFullName(String fullName) {
            this.fullName = fullName;
        }

        public String getUsername() {
            return username;
        }

        public void setUsername(String username) {
            this.username = username;
        }

        public String getPhoneNumber() {
            return phoneNumber;
        }

        public void setPhoneNumber(String phoneNumber) {
            this.phoneNumber = phoneNumber;
        }
    }
}
