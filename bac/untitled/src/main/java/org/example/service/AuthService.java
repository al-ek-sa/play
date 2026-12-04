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
 * Сервис для регистрации пользователя и управления его авторизацией
 */
@ApplicationScoped
public class AuthService {

    @Inject
    private UserRepository userRepository;

    @Inject
    private PasswordHasher hasher;

    /**
     * Вход пользователя.
     * При успешном входе активность пользователя устанавливается в true
     */
    @Transactional
    public UserEntity login(String userName, String password) {

        UserEntity user = userRepository.findByUserName(userName);

        if (user == null) {
            throw new IllegalArgumentException(
                    "Invalid username or password"
            );
        }

        if (!hasher.matches(password, user.getPasswordHash())) {
            throw new IllegalArgumentException(
                    "Invalid username or password"
            );
        }

        if (user.isEnabled()) {
            throw new IllegalArgumentException(
                    "Пользователь уже вошел в аккаунт"
            );
        }

        entrance(user);

        return user;
    }

    /**
     * Регистрация пользователя
     */
    @Transactional
    public UserEntity register(String userName, String password) {
        if (userName == null || userName.isBlank()) {
            throw new IllegalArgumentException(
                    "Username is required"
            );
        }

        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException(
                    "Password is required"
            );
        }

        userName = userName.trim();

        if (userName.length() > 50) {
            throw new IllegalArgumentException(
                    "Username is too long"
            );
        }

        if (password.length() < 8) {
            throw new IllegalArgumentException(
                    "Password must contain at least 8 characters"
            );
        }

        if (userRepository.existsByUserName(userName)) {
            throw new IllegalArgumentException(
                    "Username already exists"
            );
        }

        UserEntity user = new UserEntity(
                userName,
                hasher.hash(password),
                UserStatus.USER
        );

        userRepository.save(user);

        return user;
    }

    /**
     * Удаление аккаунта пользователя
     */
    @Transactional
    public void delete(UUID userId) {

        UserEntity user = findUser(userId);

        userRepository.delete(user);
    }

    /**
     * Выход пользователя из аккаунта
     */
    @Transactional
    public void exit(UUID userId) {

        if (userId == null) {
            throw new IllegalArgumentException(
                    "User ID is required"
            );
        }

        UserEntity user = userRepository.findById(userId);

        if (user == null) {
            throw new IllegalStateException(
                    "Пользователь не найден"
            );
        }

        user.setEnabled(false);
    }

    /**
     * Устанавливает активность пользователя
     */
    private void entrance(UserEntity user) {
        user.setEnabled(true);
    }

    /**
     * Получает активного пользователя
     */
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
