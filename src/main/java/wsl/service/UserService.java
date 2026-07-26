package wsl.service;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import wsl.model.Role;
import wsl.model.User;
import wsl.repository.UserRepository;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

@Service
public class UserService implements UserDetailsService {

    private static final Pattern OPENPOWERLIFTING_USERNAME_PATTERN = Pattern.compile("[A-Za-z0-9]{1,50}");
    private static final Pattern INSTAGRAM_HANDLE_PATTERN = Pattern.compile("[A-Za-z0-9._]{1,30}");

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${wsl.admin.username:}")
    private String adminUsername;

    @Value("${wsl.admin.password:}")
    private String adminPassword;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @PostConstruct
    public void seedAdminAccount() {
        if (adminUsername.isBlank() || adminPassword.isBlank()) {
            return;
        }
        if (userRepository.existsByRole(Role.ADMIN)) {
            return;
        }
        User admin = new User(adminUsername, passwordEncoder.encode(adminPassword), Role.ADMIN);
        userRepository.save(admin);
    }

    public User register(String username, String rawPassword) {
        String normalizedUsername = username == null ? "" : username.trim();

        if (normalizedUsername.length() < 3) {
            throw new IllegalArgumentException("Username must be at least 3 characters.");
        }
        if (rawPassword == null || rawPassword.length() < 8) {
            throw new IllegalArgumentException("Password must be at least 8 characters.");
        }
        if (userRepository.existsByUsername(normalizedUsername)) {
            throw new IllegalArgumentException("Username is already taken.");
        }
        User user = new User(normalizedUsername, passwordEncoder.encode(rawPassword), Role.USER);
        return userRepository.save(user);
    }

    public User updateOpenPowerliftingUsername(User user, String openPowerliftingUsername) {
        String normalized = normalize(openPowerliftingUsername);
        if (normalized != null && !OPENPOWERLIFTING_USERNAME_PATTERN.matcher(normalized).matches()) {
            throw new IllegalArgumentException("That doesn't look like a valid OpenPowerlifting username.");
        }
        user.setOpenPowerliftingUsername(normalized == null ? null : normalized.toLowerCase(Locale.ROOT));
        return userRepository.save(user);
    }

    public User updateInstagramHandle(User user, String instagramHandle) {
        String normalized = normalize(instagramHandle);
        if (normalized != null && normalized.startsWith("@")) {
            normalized = normalized.substring(1);
        }
        if (normalized != null && !INSTAGRAM_HANDLE_PATTERN.matcher(normalized).matches()) {
            throw new IllegalArgumentException("That doesn't look like a valid Instagram handle.");
        }
        user.setInstagramHandle(normalized);
        return userRepository.save(user);
    }

    private String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("No account found for " + username));

        return org.springframework.security.core.userdetails.User
                .withUsername(user.getUsername())
                .password(user.getPasswordHash())
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name())))
                .build();
    }
}
