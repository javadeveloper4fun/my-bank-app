package ru.yandex.practicum.accounts;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Главный класс микросервиса аккаунтов.
 */
@SpringBootApplication
@EnableDiscoveryClient
@EnableScheduling
public class AccountsApplication {

    /**
     * Точка входа в приложение.
     *
     * @param args аргументы командной строки
     */
    public static void main(String[] args) {
        SpringApplication.run(AccountsApplication.class, args);
    }
}
