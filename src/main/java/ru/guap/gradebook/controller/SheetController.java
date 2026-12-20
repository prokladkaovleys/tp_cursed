package ru.guap.gradebook.controller;

import java.security.Principal;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import ru.guap.gradebook.model.Account;
import ru.guap.gradebook.model.Sheet;
import ru.guap.gradebook.service.AccountService;
import ru.guap.gradebook.service.SheetService;

@Controller
public class SheetController {
    private final AccountService accounts;
    private final SheetService sheets;

    public SheetController(AccountService accounts, SheetService sheets) {
        this.accounts = accounts;
        this.sheets = sheets;
    }

    @ModelAttribute(value = "actor", binding = false)
    public Account actor(Principal principal) {
        return accounts.find(principal.getName());
    }

    private <T> void paginate(Model model, List<T> items, int requested) {
        int size = SheetService.PAGE_SIZE;
        int pages = Math.max(1, Math.ceilDiv(items.size(), size));
        int page = Math.clamp(requested, 1, pages);
        int start = (page - 1) * size;
        model.addAttribute("page", page);
        model.addAttribute("pages", pages);
        model.addAttribute("start", start);
        model.addAttribute("items", items.subList(start, Math.min(start + size, items.size())));
    }

    @GetMapping("/")
    public String list(@ModelAttribute(value = "actor", binding = false) Account actor,
                       @RequestParam(defaultValue = "1") int page, Model model) {
        paginate(model, sheets.list(actor), page);
        return "list";
    }

    @GetMapping("/sheet/{id}")
    public String view(@PathVariable String id, @ModelAttribute(value = "actor", binding = false) Account actor,
                       @RequestParam(required = false) Integer page, Model model) {
        Sheet sheet = sheets.open(actor, id);
        model.addAttribute("sheet", sheet);
        int initial = 1;
        if (actor.isTeacher()) {
            model.addAttribute("students", accounts.students().stream()
                    .filter(a -> !sheet.includes(a.login())).toList());
        } else {
            for (int i = 0; i < sheet.rows.size(); i++) {
                if (sheet.rows.get(i).login.equals(actor.login())) {
                    initial = i / SheetService.PAGE_SIZE + 1;
                }
            }
        }
        paginate(model, sheet.rows, page == null ? initial : page);
        return "sheet";
    }

    private String form(Model model, Sheet sheet, Account actor) {
        if (sheet.owner != null && !actor.login().equals(sheet.owner)) {
            throw new org.springframework.security.access.AccessDeniedException("Только для владельца");
        }
        model.addAttribute("sheet", sheet);
        model.addAttribute("teachers", accounts.teachers().stream()
                .filter(a -> !a.login().equals(actor.login())).toList());
        return "form";
    }

    @GetMapping("/teacher/new")
    public String createForm(Model model, @ModelAttribute(value = "actor", binding = false) Account actor) {
        return form(model, new Sheet(), actor);
    }

    @GetMapping("/teacher/{id}/edit")
    public String editForm(@PathVariable String id, @ModelAttribute(value = "actor", binding = false) Account actor, Model model) {
        return form(model, sheets.open(actor, id), actor);
    }

    @PostMapping("/teacher/new")
    public String create(@ModelAttribute(value = "actor", binding = false) Account actor,
                         @RequestParam String subject, @RequestParam String group,
                         @RequestParam(defaultValue = "") List<String> editors) {
        return "redirect:/sheet/" + sheets.create(actor, subject, group, editors);
    }

    @PostMapping("/teacher/{id}")
    public String update(@ModelAttribute(value = "actor", binding = false) Account actor, @PathVariable String id,
                         @RequestParam long version, @RequestParam(defaultValue = "1") int page,
                         @RequestParam(defaultValue = "") List<String> editors,
                         @RequestParam Map<String, String> fields, RedirectAttributes flash) {
        if ("edit".equals(fields.get("action"))) {
            sheets.edit(actor, id, version, fields.get("subject"), fields.get("group"), editors);
        } else {
            sheets.update(actor, id, version, page, fields);
        }
        flash.addFlashAttribute("notice", "Изменения сохранены");
        String action = fields.get("action");
        if ("delete".equals(action) || "edit".equals(action)) {
            return "redirect:/";
        }
        if ("row".equals(action)) {
            page = Math.ceilDiv(sheets.open(actor, id).rows.size(), SheetService.PAGE_SIZE);
        }
        return "redirect:/sheet/" + id + "?page=" + page;
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public String invalid(IllegalArgumentException ex, Model model) {
        model.addAttribute("message", ex.getMessage());
        return "error";
    }
}
