package ru.yandex.practicum.mybankfront.controller;

import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import ru.yandex.practicum.mybankfront.controller.dto.CashAction;

/**
 * Контроллер главной страницы банка.
 */
@Controller
public class MainController {

    /**
     * Редирект с корня на страницу аккаунта.
     *
     * @return имя редиректа
     */
    @GetMapping
    public String index() {
        return "redirect:/account";
    }

    /**
     * Отображение главной страницы аккаунта.
     *
     * @param model модель представления
     * @return имя шаблона
     */
    @GetMapping("/account")
    public String getAccount(Model model) {
        fillStubModel(model, null, null);
        return "main";
    }

    /**
     * Обновление данных профиля (заглушка Среза 1).
     *
     * @param model     модель представления
     * @param name      имя пользователя
     * @param birthdate дата рождения
     * @return имя шаблона
     */
    @PostMapping("/account")
    public String editAccount(
            Model model,
            @RequestParam("name") String name,
            @RequestParam("birthdate") LocalDate birthdate) {
        fillStubModel(model, null, "Профиль обновлён (заглушка)");
        return "main";
    }

    /**
     * Операции с наличными (заглушка Среза 1).
     *
     * @param model  модель представления
     * @param value  сумма
     * @param action действие
     * @return имя шаблона
     */
    @PostMapping("/cash")
    public String editCash(
            Model model,
            @RequestParam("value") int value,
            @RequestParam("action") CashAction action) {
        fillStubModel(model, null, "Операция выполнена (заглушка)");
        return "main";
    }

    /**
     * Перевод средств (заглушка Среза 1).
     *
     * @param model модель представления
     * @param value сумма
     * @param login логин получателя
     * @return имя шаблона
     */
    @PostMapping("/transfer")
    public String transfer(
            Model model,
            @RequestParam("value") int value,
            @RequestParam("login") String login) {
        fillStubModel(model, null, "Перевод выполнен (заглушка)");
        return "main";
    }

    private void fillStubModel(Model model, List<String> errors, String info) {
        model.addAttribute("name", "Иванов Иван");
        model.addAttribute("birthdate", "2000-01-01");
        model.addAttribute("sum", 0);
        model.addAttribute("accounts", List.of());
        model.addAttribute("errors", errors);
        model.addAttribute("info", info);
    }
}
