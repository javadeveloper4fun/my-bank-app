package ru.yandex.practicum.cash.controller;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import ru.yandex.practicum.cash.config.SecurityConfig;
import ru.yandex.practicum.cash.config.TestSecurityConfig;
import ru.yandex.practicum.cash.service.CashService;

/**
 * Тесты контроллера cash-service.
 */
@WebMvcTest(CashController.class)
@Import({SecurityConfig.class, TestSecurityConfig.class})
class CashControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CashService cashService;

    /**
     * Проверяет успешное пополнение.
     */
    @Test
    void depositReturnsOk() throws Exception {
        when(cashService.deposit("ivan", new BigDecimal("100"))).thenReturn(new BigDecimal("1100"));
        mockMvc.perform(post("/api/cash/deposit")
                        .with(jwt()
                                .authorities(
                                        new SimpleGrantedAuthority("ROLE_USER"),
                                        new SimpleGrantedAuthority("ROLE_CASH_WRITE"))
                                .jwt(j -> j.claim("preferred_username", "ivan")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":100}"))
                .andExpect(status().isOk());
    }

    /**
     * Проверяет ошибку при отрицательной сумме.
     */
    @Test
    void depositRejectsNegativeAmount() throws Exception {
        mockMvc.perform(post("/api/cash/deposit")
                        .with(jwt()
                                .authorities(
                                        new SimpleGrantedAuthority("ROLE_USER"),
                                        new SimpleGrantedAuthority("ROLE_CASH_WRITE"))
                                .jwt(j -> j.claim("preferred_username", "ivan")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":-1}"))
                .andExpect(status().isBadRequest());
    }

    /**
     * Проверяет совместимый endpoint UI.
     */
    @Test
    void cashActionEndpointWorks() throws Exception {
        when(cashService.withdraw("ivan", new BigDecimal("50"))).thenReturn(new BigDecimal("950"));
        mockMvc.perform(post("/api/cash")
                        .with(jwt()
                                .authorities(
                                        new SimpleGrantedAuthority("ROLE_USER"),
                                        new SimpleGrantedAuthority("ROLE_CASH_WRITE"))
                                .jwt(j -> j.claim("preferred_username", "ivan")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"GET\",\"amount\":50}"))
                .andExpect(status().isOk());
    }
}
