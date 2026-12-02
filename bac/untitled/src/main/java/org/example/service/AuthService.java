package org.example.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.example.entity.UserEntity;
import org.example.repository.UserRepository;
import org.example.status.PasswordHasher;
import org.example.status.UserStatus;

import java.util.UUID;

/**
 * Сервис для регистрации пользователя и входа в систему.
 */
//todo удаление аккаунта
@ApplicationScoped
public class AuthService {

    @Inject
    private UserRepository userRepository;

    @Inject
    private PasswordHasher hasher;

    //todo сравнение по имени пользователя -
    public UserEntity login(String userName, String password){
        UserEntity user = userRepository.findByUserName(userName);

        if (user == null) {
            throw new IllegalArgumentException("Invalid username or password");
        }

        if (!user.isEnabled()) {
            throw new IllegalArgumentException("Account is disabled");
        }

        if (!hasher.matches(password, user.getPasswordHash())) {
            throw new IllegalArgumentException("Invalid username or password");
        }

        if (user.isEnabled()) {
            throw new IllegalArgumentException("пользователь уже вошел в аккаунт");
        }

        entrance(user);

        return user;
    }

    /**
     * !!!в конструкторе автоматически помечается что пользователь вошел в аккаунт
     * @param userName
     * @param password
     * @return
     */
    @Transactional
    public UserEntity register(String userName, String password) {
        if (userName == null || userName.isBlank()) {
            throw new IllegalArgumentException("Username is required");
        }

        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException("Password is required");
        }

        userName = userName.trim();

        if (userRepository.existsByUserName(userName)) {
            throw new IllegalArgumentException("Username already exists");
        }

        UserEntity user = new UserEntity(
                userName,
                hasher.hash(password),
                UserStatus.USER
        );

        userRepository.save(user);

        return user;
    }

    @Transactional
    public void delete(UUID userId) {
        UserEntity user = findUser(userId);

        userRepository.delete(user);
    }

    public void exit(UUID userId) {
        UserEntity user = userRepository.findById(userId);

        userRepository.exit(user);
    }

    private void entrance(UserEntity userEntity) {
        userRepository.entrance(userEntity);
    }

    private UserEntity findUser(UUID userId) {

        UserEntity user = userRepository.findById(userId);

        if (user == null || !user.isEnabled()) {
            throw new IllegalStateException(
                    "Пользователь не найден или отключён"
            );
        }

        return user;
    }
}