package ru.yandex.practicum.mybankfront;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
/**
 * Главный класс клиентского веб-приложения Front UI.
 */
@SpringBootApplication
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
