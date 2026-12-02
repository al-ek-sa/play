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
 * При входе И регистрации статус активности меняется на true. Аккаунт можно удалить и выйти из акккаунта
 * (активность меняется на false)
 */
//todo удаление аккаунта
@ApplicationScoped
public class AuthService {

    @Inject
    private UserRepository userRepository;

    @Inject
    private PasswordHasher hasher;

    /**
     * Вход пользователя (активность помечается флагом true)
     * @param userName
     * @param password
     * @return
     */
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

    /**
     * Удаление аккаунта пользователя без возможности восстановления
     *
     * В бд написан триггер, который будет очищать все зависимости, в бэке кода нет.
     * @param userId
     */
    @Transactional
    public void delete(UUID userId) {
        UserEntity user = findUser(userId);

        userRepository.delete(user);
    }

    /**
     * при выходе из аккаунта меняет статус активности пользователя на false
     * @param userId id пользователя
     */
    public void exit(UUID userId) {
        UserEntity user = userRepository.findById(userId);

        userRepository.exit(user);
    }

    /**
     * меняет статус активности пользователя на true в базе данных
     * @param userEntity объект пользователя
     */
    private void entrance(UserEntity userEntity) {
        userRepository.entrance(userEntity);
    }

    /**
     * Приватный метод для получения в базе данных
     * пользователя, если пользователя в базе данных нет, метод падает с исключением
     * @param userId id пользователя
     * @return возвращается объект пользователя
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