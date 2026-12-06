package ru.yandex.practicum.accounts.contract;

import io.restassured.module.mockmvc.RestAssuredMockMvc;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import ru.yandex.practicum.accounts.domain.Account;
import ru.yandex.practicum.accounts.repository.AccountRepository;
import ru.yandex.practicum.accounts.repository.OutboxRepository;

/**
 * Базовый класс для producer contract-тестов accounts-service.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class BaseAccountsContractTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private OutboxRepository outboxRepository;

    /**
     * Готовит тестовые данные и MockMvc для RestAssured.
     */
    @BeforeEach
    void setUp() {
        RestAssuredMockMvc.mockMvc(mockMvc);
        RestAssuredMockMvc.authentication(jwt().authorities(
                new SimpleGrantedAuthority("ROLE_SERVICE"),
                new SimpleGrantedAuthority("ROLE_ACCOUNTS_WRITE")));
        outboxRepository.deleteAll();
        accountRepository.deleteAll();

        Account ivan = new Account();
        ivan.setLogin("ivan");
        ivan.setName("Ivan");
        ivan.setBirthDate(LocalDate.of(2000, 1, 1));
        ivan.setBalance(BigDecimal.valueOf(1000));
        accountRepository.save(ivan);

        Account petr = new Account();
        petr.setLogin("petr");
        petr.setName("Petr");
        petr.setBirthDate(LocalDate.of(1995, 5, 5));
        petr.setBalance(BigDecimal.valueOf(500));
        accountRepository.save(petr);
    }
}
