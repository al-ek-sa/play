package org.example.service.oldService;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.example.entity.UserEntity;
import org.example.repository.oldRepository.UserRepository;
import org.example.status.PasswordHasher;
import org.example.status.UserStatus;

import java.util.logging.Logger;

@ApplicationScoped
public class AdminBootstrapService {

    private static final Logger LOGGER = Logger.getLogger(AdminBootstrapService.class.getName());

    @Inject
    private UserRepository userRepository;

    @Inject
    private PasswordHasher passwordHasher;

    @Transactional
    public void createInitialAdmin() {
        String username = System.getenv("ADMIN_USERNAME");
        String password = System.getenv("ADMIN_PASSWORD");

        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            LOGGER.info("ADMIN_USERNAME/ADMIN_PASSWORD are not configured; admin bootstrap skipped");
            return;
        }

        username = username.trim();
        if (username.length() < 3 || username.length() > 32 || password.length() < 8 || password.length() > 128) {
            throw new IllegalStateException("Initial administrator credentials do not satisfy the configured length limits");
        }

        if (userRepository.existsByUserName(username)) {
            LOGGER.info("Administrator bootstrap skipped: configured username already exists");
            return;
        }

        userRepository.save(new UserEntity(
                username,
                passwordHasher.hash(password),
                UserStatus.ADMIN
        ));
        LOGGER.info("Initial administrator account created");
    }
}
