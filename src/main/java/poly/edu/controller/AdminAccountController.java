package poly.edu.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import poly.edu.dto.AccountAdminForm;
import poly.edu.dto.CurrentAccount;
import poly.edu.entity.Enum.AccountRole;
import poly.edu.service.AccountAdminService;
import poly.edu.service.AccountAdminService.DeleteResult;
import poly.edu.service.AccountAdminService.SaveResult;
import poly.edu.service.AccountAdminService.ToggleResult;

@Controller
@RequestMapping("/admin/account")
@RequiredArgsConstructor
public class AdminAccountController {

    private static final String REDIRECT_INDEX = "redirect:/admin/account/index";
    private static final String FORM_VIEW = "admin/account/form";
    private static final int PASSWORD_MIN = 6;
    private static final int PASSWORD_MAX = 72;

    private final AccountAdminService accountService;

    @GetMapping("/index")
    public String index(@RequestParam(required = false) String keyword,
                        @RequestParam(required = false) AccountRole role,
                        @RequestParam(required = false) Boolean active,
                        Model model) {
        model.addAttribute("pageTitle", "admin.account.title");
        model.addAttribute("accounts", accountService.search(keyword, role, active));
        model.addAttribute("keyword", keyword == null ? "" : keyword.trim());
        model.addAttribute("selectedRole", role);
        model.addAttribute("selectedActive", active);
        model.addAttribute("roles", AccountRole.values());
        model.addAttribute("activeMenu", "adminAccount");
        return "admin/account/index";
    }

    @GetMapping("/create")
    public String createForm(Model model) {
        AccountAdminForm form = new AccountAdminForm();
        form.setRole(AccountRole.STUDENT);
        return form(model, form, false);
    }

    @PostMapping("/create")
    public String create(@Valid @ModelAttribute("accountAdminForm") AccountAdminForm form,
                         BindingResult bindingResult, Model model, RedirectAttributes redirectAttributes) {
        validatePassword(form, bindingResult, true);
        if (bindingResult.hasErrors()) {
            return form(model, form, false);
        }
        SaveResult result = accountService.create(form);
        if (result == SaveResult.DUPLICATE_USERNAME) {
            bindingResult.rejectValue("username", "account.validation.username.exists");
            return form(model, form, false);
        }
        if (result == SaveResult.PASSWORD_REQUIRED) {
            bindingResult.rejectValue("password", "account.validation.password.notBlank");
            return form(model, form, false);
        }
        redirectAttributes.addFlashAttribute("messageKey", "admin.account.create.success");
        return REDIRECT_INDEX;
    }

    @GetMapping("/edit/{username}")
    public String edit(@PathVariable String username, HttpSession session, Model model,
                       RedirectAttributes redirectAttributes) {
        return accountService.findForm(username)
                .map(form -> form(model, form, true, currentUsername(session)))
                .orElseGet(() -> notFound(redirectAttributes));
    }

    @PostMapping("/update")
    public String update(@Valid @ModelAttribute("accountAdminForm") AccountAdminForm form,
                         BindingResult bindingResult, HttpSession session, Model model,
                         RedirectAttributes redirectAttributes) {
        validatePassword(form, bindingResult, false);
        if (bindingResult.hasErrors()) {
            return form(model, form, true, currentUsername(session));
        }
        SaveResult result = accountService.update(form, currentUsername(session));
        if (result == SaveResult.NOT_FOUND) {
            return notFound(redirectAttributes);
        }
        if (result == SaveResult.SELF_PROTECTED) {
            bindingResult.reject("admin.account.self.protected");
            return form(model, form, true, currentUsername(session));
        }
        redirectAttributes.addFlashAttribute("messageKey", "admin.account.update.success");
        return REDIRECT_INDEX;
    }

    @PostMapping("/toggle/{username}")
    public String toggle(@PathVariable String username, HttpSession session, RedirectAttributes redirectAttributes) {
        ToggleResult result = accountService.toggleActive(username, currentUsername(session));
        switch (result) {
            case LOCKED -> redirectAttributes.addFlashAttribute("messageKey", "admin.account.locked");
            case UNLOCKED -> redirectAttributes.addFlashAttribute("messageKey", "admin.account.unlocked");
            case SELF_PROTECTED -> redirectAttributes.addFlashAttribute("errorKey", "admin.account.self.protected");
            case NOT_FOUND -> redirectAttributes.addFlashAttribute("errorKey", "admin.account.notFound");
        }
        return REDIRECT_INDEX;
    }

    @PostMapping("/delete/{username}")
    public String delete(@PathVariable String username, HttpSession session, RedirectAttributes redirectAttributes) {
        DeleteResult result = accountService.delete(username, currentUsername(session));
        switch (result) {
            case DELETED -> redirectAttributes.addFlashAttribute("messageKey", "admin.account.delete.success");
            case SELF_PROTECTED -> redirectAttributes.addFlashAttribute("errorKey", "admin.account.self.protected");
            case HAS_BOOKINGS -> redirectAttributes.addFlashAttribute("errorKey", "admin.account.delete.hasBookings");
            case NOT_FOUND -> redirectAttributes.addFlashAttribute("errorKey", "admin.account.notFound");
        }
        return REDIRECT_INDEX;
    }

    private void validatePassword(AccountAdminForm form, BindingResult bindingResult, boolean required) {
        String password = form.getPassword();
        boolean blank = password == null || password.isBlank();
        if (blank && required) {
            bindingResult.rejectValue("password", "account.validation.password.notBlank");
        } else if (!blank && (password.length() < PASSWORD_MIN || password.length() > PASSWORD_MAX)) {
            bindingResult.rejectValue("password", "account.validation.password.size");
        }
    }

    private String form(Model model, AccountAdminForm form, boolean editing) {
        return form(model, form, editing, null);
    }

    private String form(Model model, AccountAdminForm form, boolean editing, String currentUsername) {
        form.setPassword(null);
        model.addAttribute("accountAdminForm", form);
        model.addAttribute("editing", editing);
        model.addAttribute("editingSelf", editing && form.getUsername() != null
                && form.getUsername().equals(currentUsername));
        model.addAttribute("roles", AccountRole.values());
        model.addAttribute("pageTitle", editing ? "admin.account.title.edit" : "admin.account.title.create");
        model.addAttribute("activeMenu", "adminAccount");
        return FORM_VIEW;
    }

    private String notFound(RedirectAttributes redirectAttributes) {
        redirectAttributes.addFlashAttribute("errorKey", "admin.account.notFound");
        return REDIRECT_INDEX;
    }

    private String currentUsername(HttpSession session) {
        return session.getAttribute(CurrentAccount.SESSION_KEY) instanceof CurrentAccount account
                ? account.getUsername() : null;
    }
}
