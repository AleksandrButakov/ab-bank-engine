package ru.anbn.credit.users;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import ru.anbn.credit.users.api.dto.CreateUserRequest;
import ru.anbn.credit.users.api.listener.LoanEventListener;
import ru.anbn.credit.users.domain.event.LoanActivatedEvent;
import ru.anbn.credit.users.domain.model.User;
import ru.anbn.credit.users.domain.service.UserService;
import ru.anbn.credit.users.infrastructure.persistence.repository.UserRepository;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class UserIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserService userService;

    @Autowired
    private LoanEventListener loanEventListener;

    @Test
    void shouldCreateAndRetrieveUserInRealDatabase() throws Exception {
        var request = new CreateUserRequest("Алексей",
                "Смирнов",
                "4510 555777",
                new BigDecimal("180000.00"));

        mockMvc.perform(post("/api/v1/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.firstName").value("Алексей"))
                .andExpect(jsonPath("$.accountBalance").value(0));

        assertThat(userRepository.existsByPassport("4510 555777")).isTrue();

        mockMvc.perform(get("/api/v1/users/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.passport").value("4510 555777"));
    }

    @Test
    void shouldDepositFundsWhenLoanActivatedEventReceived() {
        User created = userService.createUser(User.builder()
                .firstName("Елена")
                .lastName("Соколова")
                .passport("4510 888999")
                .monthlyIncome(new BigDecimal("120000.00"))
                .build());

        // Имитируем приход события активации кредита из Kafka
        var event = new LoanActivatedEvent(50L, created.getId(), new BigDecimal("250000.00"));
        loanEventListener.handleLoanActivated(event);

        User updated = userService.getUserById(created.getId());
        assertThat(updated.getAccountBalance()).isEqualByComparingTo(new BigDecimal("250000.00"));
    }

    @Test
    void shouldPreventRaceConditionWithOptimisticLocking() throws InterruptedException {
        User created = userService.createUser(User.builder()
                .firstName("Дмитрий")
                .lastName("Волков")
                .passport("4510 111222")
                .monthlyIncome(new BigDecimal("200000.00"))
                .build());

        int threads = 2;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threads);
        List<Throwable> exceptions = Collections.synchronizedList(new ArrayList<>());

        // Два потока одновременно читают одну версию сущности и пытаются зачислить деньги
        for (int i = 0; i < threads; i++) {
            executor.submit(() -> {
                try {
                    startLatch.await(); // Ждем одновременного старта для создания гонки
                    userService.depositToAccount(created.getId(), new BigDecimal("10000.00"));
                } catch (Throwable t) {
                    exceptions.add(t);
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown(); // Даем залп обоим потокам одновременно!
        doneLatch.await();
        executor.shutdown();

        // Один поток должен успешно зачислить 10 000, а второй — упасть с OptimisticLockingFailureException
        User finalUser = userService.getUserById(created.getId());
        assertThat(finalUser.getAccountBalance()).isEqualByComparingTo(new BigDecimal("10000.00"));
        assertThat(exceptions).hasSize(1).first().isInstanceOf(ObjectOptimisticLockingFailureException.class);
    }
}
