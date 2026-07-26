package wsl.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import wsl.model.User;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUsername(String username);

    boolean existsByUsername(String username);

    boolean existsByOpenPowerliftingUsername(String openPowerliftingUsername);

    boolean existsByRole(wsl.model.Role role);
}
