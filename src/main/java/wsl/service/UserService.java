package wsl.service;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import wsl.model.Role;
import wsl.model.User;
import wsl.repository.UserRepository;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class UserService implements UserDetailsService {

    private static final Pattern OPENPOWERLIFTING_USERNAME_PATTERN = Pattern.compile("[A-Za-z0-9]{1,50}");
    private static final Pattern INSTAGRAM_HANDLE_PATTERN = Pattern.compile("[A-Za-z0-9._]{1,30}");
    public static final String DEFAULT_RESET_PASSWORD = "password";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final SubmissionService submissionService;

    @Value("${wsl.admin.username:}")
    private String adminUsername;

    @Value("${wsl.admin.password:}")
    private String adminPassword;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                        SubmissionService submissionService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.submissionService = submissionService;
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

        Optional<User> existing = userRepository.findByUsername(normalizedUsername);
        if (existing.isPresent()) {
            User user = existing.get();
            if (user.isClaimed()) {
                throw new IllegalArgumentException("Username is already taken.");
            }
            // An admin created this account for a lift entry but no one has
            // registered into it yet — this registration claims it, taking
            // over its existing lift history rather than erroring out.
            user.setPasswordHash(passwordEncoder.encode(rawPassword));
            user.setClaimed(true);
            return userRepository.save(user);
        }

        User user = new User(normalizedUsername, passwordEncoder.encode(rawPassword), Role.USER);
        return userRepository.save(user);
    }

    /**
     * Resolves the lifter an admin is adding a lift for: reuses an existing
     * account (claimed or still-unclaimed) if the name matches, otherwise
     * creates a new unclaimed placeholder with an unusable random password.
     */
    public User findOrCreateLifter(String name) {
        String normalized = name == null ? "" : name.trim();
        if (normalized.length() < 3) {
            throw new IllegalArgumentException("Lifter name must be at least 3 characters.");
        }
        return userRepository.findByUsername(normalized).orElseGet(() -> {
            User placeholder = new User(normalized, passwordEncoder.encode(UUID.randomUUID().toString()), Role.USER);
            placeholder.setClaimed(false);
            return userRepository.save(placeholder);
        });
    }

    /**
     * Resets a lifter's password back to the shared default so they can log
     * back in and set a real password themselves.
     */
    public User resetPasswordToDefault(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("No account found for " + username));
        user.setPasswordHash(passwordEncoder.encode(DEFAULT_RESET_PASSWORD));
        return userRepository.save(user);
    }

    /**
     * Clears an athlete entirely: their submissions (and proof media) and the
     * account itself. Admin accounts are exempt so this can't be used to lock
     * out the only admin.
     */
    @Transactional
    public void deleteAthlete(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("No account found for " + username));
        if (user.getRole() == Role.ADMIN) {
            throw new IllegalArgumentException("Can't clear an admin account.");
        }
        submissionService.deleteAllSubmissionsFor(user);
        userRepository.delete(user);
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
                .disabled(!user.isClaimed())
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name())))
                .build();
    }
}
