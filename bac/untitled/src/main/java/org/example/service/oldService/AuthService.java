package org.example.service.oldService;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.example.entity.UserEntity;
import org.example.repository.oldRepository.UserRepository;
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
     * Проверка учётных данных и состояния аккаунта.
     * Состояние авторизации хранится в HTTP-сессии, а не в поле enabled.
     */
    @Transactional
    public UserEntity login(String userName, String password) {

        UserEntity user = userRepository.findByUserName(userName);

        if (user == null) {
            throw new IllegalArgumentException(
                    "Имя пользователя или пароль введен неверно"
            );
        }

        if (!hasher.matches(password, user.getPasswordHash()) || !user.isEnabled()) {
            throw new IllegalArgumentException(
                    "Имя пользователя или пароль введен неверно"
            );
        }

        return user;
    }

    /**
     * Регистрация пользователя
     */
    @Transactional
    public UserEntity register(String userName, String password) {
        if (userName == null || userName.isBlank()) {
            throw new IllegalArgumentException(
                    "Имя пользователя обязательно к заполнению"
            );
        }

        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException(
                    "Пароль обязателен к заполнению"
            );
        }

        userName = userName.trim();

        if (userName.length() < 3 || userName.length() > 32) {
            throw new IllegalArgumentException(
                    "Логин должен содержать от 3 до 32 символов"
            );
        }

        if (password.length() < 8 || password.length() > 128) {
            throw new IllegalArgumentException(
                    "Пароль должен содержать от 8 до 128 символов"
            );
        }

        if (userRepository.existsByUserName(userName)) {
            throw new IllegalArgumentException(
                    "Пользователь с таким именем уже существует"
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
