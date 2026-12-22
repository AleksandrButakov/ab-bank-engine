package ru.anbn.credit.users.domain.service;

import java.math.BigDecimal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.anbn.credit.users.domain.model.User;
import ru.anbn.credit.users.infrastructure.persistence.entity.UserEntity;
import ru.anbn.credit.users.infrastructure.persistence.mapper.UserPersistenceMapper;
import ru.anbn.credit.users.infrastructure.persistence.repository.UserRepository;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final UserPersistenceMapper persistenceMapper;

    @Transactional
    public User createUser(User user) {
        log.info("Создание нового клиента с паспортом: {}", user.getPassport());
        if (userRepository.existsByPassport(user.getPassport())) {
            throw new IllegalArgumentException("Клиент с таким паспортом уже зарегистрирован");
        }
        UserEntity entity = persistenceMapper.toEntity(user);
        UserEntity savedEntity = userRepository.save(entity);
        log.info("Клиент успешно создан, присвоен id={}", savedEntity.getId());
        return persistenceMapper.toDomain(savedEntity);
    }

    @Transactional(readOnly = true)
    public User getUserById(Long id) {
        return userRepository
                .findById(id)
                .map(persistenceMapper::toDomain)
                .orElseThrow(() -> new IllegalArgumentException("Клиент не найден с id: " + id));
    }

    @Transactional
    public void depositToAccount(Long userId, BigDecimal amount) {
        log.info("Пополнение счета клиента id={} на сумму {}", userId, amount);
        UserEntity entity = userRepository
                .findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Клиент не найден с id: " + userId));
        entity.setAccountBalance(entity.getAccountBalance().add(amount));
        userRepository.save(entity);
    }
}
