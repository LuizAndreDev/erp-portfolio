package com.luizandre.erp.accounts;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.UUID;

import static org.springframework.http.HttpStatus.NOT_FOUND;

@Controller
@RequestMapping("/accounts")
public class AccountsWebController {

    private final AccountService service;

    public AccountsWebController(AccountService service) {
        this.service = service;
    }

    @GetMapping
    public String index(Model model) {
        model.addAttribute("accounts", service.list());
        return "accounts/index";
    }

    @PostMapping
    public String create(@RequestParam("name") String name, RedirectAttributes ra) {
        if (name == null || name.isBlank()) {
            ra.addFlashAttribute("flashError", "Nome da conta é obrigatório.");
            return "redirect:/accounts";
        }
        service.create(name.trim());
        return "redirect:/accounts";
    }

    @GetMapping("/{id}/edit")
    public String edit(@PathVariable UUID id, Model model) {
        var account = service.find(id).orElseThrow(() -> new ResponseStatusException(NOT_FOUND));
        model.addAttribute("account", account);
        return "accounts/edit";
    }

    @PostMapping("/{id}")
    public String update(@PathVariable UUID id, @RequestParam("name") String name, RedirectAttributes ra) {
        if (name == null || name.isBlank()) {
            ra.addFlashAttribute("flashError", "Nome da conta é obrigatório.");
            return "redirect:/accounts/" + id + "/edit";
        }
        service.update(id, name.trim());
        return "redirect:/accounts";
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable UUID id) {
        service.delete(id);
        return "redirect:/accounts";
    }
}