package poly.edu.controller;

import java.util.Optional;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import poly.edu.dto.ChangePasswordForm;
import poly.edu.dto.CurrentAccount;
import poly.edu.dto.ForgotPasswordForm;
import poly.edu.dto.ProfileForm;
import poly.edu.dto.SignUpForm;
import poly.edu.entity.Account;
import poly.edu.service.AccountService;

@Controller
@RequestMapping("/account")
@RequiredArgsConstructor
public class AccountController {

    private static final String LOGIN_REDIRECT = "redirect:/auth/login";

    private final AccountService accountService;

    @GetMapping("/sign-up")
    public String signUpForm(Model model) {
        model.addAttribute("signUpForm", new SignUpForm());
        return render(model, "account/sign-up");
    }

    @PostMapping("/sign-up")
    public String signUp(@Valid @ModelAttribute("signUpForm") SignUpForm form, BindingResult bindingResult,
                         Model model, RedirectAttributes redirectAttributes) {
        if (form.getPassword() != null && !form.getPassword().equals(form.getConfirmPassword())) {
            bindingResult.rejectValue("confirmPassword", "account.validation.confirmPassword.mismatch");
        }
        if (!bindingResult.hasFieldErrors("username") && accountService.usernameExists(form.getUsername())) {
            bindingResult.rejectValue("username", "account.validation.username.exists");
        }
        if (bindingResult.hasErrors()) {
            clearPasswords(form);
            return render(model, "account/sign-up");
        }
        accountService.register(form);
        redirectAttributes.addFlashAttribute("messageKey", "account.signUp.success");
        return LOGIN_REDIRECT;
    }

    @GetMapping("/profile")
    public String profile(HttpSession session, Model model) {
        CurrentAccount current = currentAccount(session);
        if (current == null) {
            return LOGIN_REDIRECT;
        }
        Optional<Account> account = accountService.findByUsername(current.getUsername());
        if (account.isEmpty()) {
            session.invalidate();
            return LOGIN_REDIRECT;
        }
        model.addAttribute("profileForm", new ProfileForm(account.get().getFullname(), account.get().getEmail()));
        return renderProfile(model, account.get());
    }

    @PostMapping("/profile")
    public String updateProfile(@Valid @ModelAttribute("profileForm") ProfileForm form, BindingResult bindingResult,
                                HttpSession session, Model model, RedirectAttributes redirectAttributes) {
        CurrentAccount current = currentAccount(session);
        if (current == null) {
            return LOGIN_REDIRECT;
        }
        if (bindingResult.hasErrors()) {
            Optional<Account> account = accountService.findByUsername(current.getUsername());
            if (account.isEmpty()) {
                session.invalidate();
                return LOGIN_REDIRECT;
            }
            return renderProfile(model, account.get());
        }
        CurrentAccount updated = accountService.updateProfile(current.getUsername(), form.getFullname(), form.getEmail());
        session.setAttribute(CurrentAccount.SESSION_KEY, updated);
        redirectAttributes.addFlashAttribute("messageKey", "account.profile.success");
        return "redirect:/account/profile";
    }

    @GetMapping("/change-password")
    public String changePasswordForm(HttpSession session, Model model) {
        if (currentAccount(session) == null) {
            return LOGIN_REDIRECT;
        }
        model.addAttribute("changePasswordForm", new ChangePasswordForm());
        return render(model, "account/change-password");
    }

    @PostMapping("/change-password")
    public String changePassword(@Valid @ModelAttribute("changePasswordForm") ChangePasswordForm form,
                                 BindingResult bindingResult, HttpSession session, Model model,
                                 RedirectAttributes redirectAttributes) {
        CurrentAccount current = currentAccount(session);
        if (current == null) {
            return LOGIN_REDIRECT;
        }
        if (form.getNewPassword() != null && !form.getNewPassword().equals(form.getConfirmPassword())) {
            bindingResult.rejectValue("confirmPassword", "account.validation.confirmPassword.mismatch");
        }
        if (!bindingResult.hasErrors()
                && !accountService.changePassword(current.getUsername(), form.getCurrentPassword(), form.getNewPassword())) {
            bindingResult.rejectValue("currentPassword", "account.validation.currentPassword.wrong");
        }
        if (bindingResult.hasErrors()) {
            form.setCurrentPassword(null);
            form.setNewPassword(null);
            form.setConfirmPassword(null);
            return render(model, "account/change-password");
        }
        redirectAttributes.addFlashAttribute("messageKey", "account.changePassword.success");
        return "redirect:/account/profile";
    }

    @GetMapping("/forgot-password")
    public String forgotPasswordForm(Model model) {
        model.addAttribute("forgotPasswordForm", new ForgotPasswordForm());
        return render(model, "account/forgot-password");
    }

    @PostMapping("/forgot-password")
    public String forgotPassword(@Valid @ModelAttribute("forgotPasswordForm") ForgotPasswordForm form,
                                 BindingResult bindingResult, Model model, HttpServletResponse response) {
        if (bindingResult.hasErrors()) {
            return render(model, "account/forgot-password");
        }
        Optional<String> temporaryPassword = accountService.resetPassword(form.getUsername(), form.getEmail());
        if (temporaryPassword.isEmpty()) {
            model.addAttribute("errorKey", "account.forgot.notMatched");
            return render(model, "account/forgot-password");
        }
        response.setHeader("Cache-Control", "no-store");
        model.addAttribute("temporaryPassword", temporaryPassword.get());
        return render(model, "account/forgot-password");
    }

    private CurrentAccount currentAccount(HttpSession session) {
        Object value = session.getAttribute(CurrentAccount.SESSION_KEY);
        return value instanceof CurrentAccount current ? current : null;
    }

    private String renderProfile(Model model, Account account) {
        model.addAttribute("username", account.getUsername());
        model.addAttribute("role", account.getRole());
        return render(model, "account/profile");
    }

    private String render(Model model, String view) {
        model.addAttribute("activeMenu", "account");
        return view;
    }

    private void clearPasswords(SignUpForm form) {
        form.setPassword(null);
        form.setConfirmPassword(null);
    }
}
