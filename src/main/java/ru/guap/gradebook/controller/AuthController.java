package ru.guap.gradebook.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import ru.guap.gradebook.service.AccountService;
import ru.guap.gradebook.model.Account;

@Controller
public class AuthController {
    private final AccountService accounts;

    public AuthController(AccountService accounts) {
        this.accounts = accounts;
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @GetMapping("/register")
    public String registration() {
        return "register";
    }

    @PostMapping("/register")
    public String register(@RequestParam String login, @RequestParam String name,
                           @RequestParam String password, @RequestParam String repeat,
                           @RequestParam Account.Role role, Model model) {
        try {
            if (!password.equals(repeat)) {
                throw new IllegalArgumentException("Пароли не совпадают.");
            }
            accounts.register(login.strip(), name, password, role);
            return "redirect:/login?registered";
        } catch (IllegalArgumentException ex) {
            model.addAttribute("message", ex.getMessage());
            return "register";
        }
    }
}
