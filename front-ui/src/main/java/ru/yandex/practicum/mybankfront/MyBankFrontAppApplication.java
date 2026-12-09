package ru.yandex.practicum.mybankfront;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * Главный класс клиентского веб-приложения Front UI.
 */
@SpringBootApplication
@EnableDiscoveryClient
public class MyBankFrontAppApplication {

    /**
     * Точка входа в приложение.
     *
     * @param args аргументы командной строки
     */
    public static void main(String[] args) {
        SpringApplication.run(MyBankFrontAppApplication.class, args);
    }
}
