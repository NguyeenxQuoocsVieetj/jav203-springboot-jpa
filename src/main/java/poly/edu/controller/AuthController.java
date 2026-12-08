package poly.edu.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import poly.edu.dto.CurrentAccount;
import poly.edu.dto.LoginForm;
import poly.edu.service.AccountService;
import poly.edu.service.AccountService.LoginResult;
import poly.edu.service.AccountService.LoginStatus;

@Controller
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AccountService accountService;

    @GetMapping("/login")
    public String loginForm(HttpSession session, Model model) {
        if (session.getAttribute(CurrentAccount.SESSION_KEY) != null) {
            return "redirect:/home/index";
        }
        model.addAttribute("loginForm", new LoginForm());
        return renderLogin(model);
    }

    @PostMapping("/login")
    public String login(@Valid @ModelAttribute("loginForm") LoginForm form, BindingResult bindingResult,
                        HttpServletRequest request, Model model) {
        if (bindingResult.hasErrors()) {
            form.setPassword(null);
            return renderLogin(model);
        }
        LoginResult result = accountService.login(form.getUsername(), form.getPassword());
        form.setPassword(null);
        if (result.status() == LoginStatus.INACTIVE) {
            model.addAttribute("errorKey", "auth.login.inactive");
            return renderLogin(model);
        }
        if (result.status() != LoginStatus.SUCCESS) {
            model.addAttribute("errorKey", "auth.login.invalid");
            return renderLogin(model);
        }
        HttpSession session = request.getSession(true);
        request.changeSessionId();
        session.setAttribute(CurrentAccount.SESSION_KEY, result.account());
        return "redirect:/home/index";
    }

    @RequestMapping("/logout")
    public String logout(HttpServletRequest request, RedirectAttributes redirectAttributes) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        redirectAttributes.addFlashAttribute("messageKey", "auth.logout.success");
        return "redirect:/auth/login";
    }

    @GetMapping("/access-denied")
    public String accessDenied(HttpServletResponse response, Model model) {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        model.addAttribute("activeMenu", "");
        return "auth/access-denied";
    }

    private String renderLogin(Model model) {
        model.addAttribute("activeMenu", "login");
        return "auth/login";
    }
}
