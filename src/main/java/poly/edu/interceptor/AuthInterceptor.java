package poly.edu.interceptor;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.util.UrlPathHelper;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import poly.edu.dto.CurrentAccount;
import poly.edu.entity.Enum.AccountRole;

public class AuthInterceptor implements HandlerInterceptor {

    public static final String DECISION_ATTRIBUTE = AuthInterceptor.class.getName() + ".DECISION";
    public static final String ALLOWED = "allowed";
    public static final String BLOCKED = "blocked";
    public static final String LOGIN_URL = "/auth/login";
    public static final String ACCESS_DENIED_URL = "/auth/access-denied";

    public record Rule(String prefix, boolean guestAllowed, Set<AccountRole> roles) {

        boolean matches(String path) {
            return "/".equals(prefix) ? "/".equals(path) : path.equals(prefix) || path.startsWith(prefix + "/");
        }
    }

    public enum Decision {
        ALLOW, LOGIN_REQUIRED, ACCESS_DENIED
    }

    private static final Set<AccountRole> ALL_ROLES = EnumSet.allOf(AccountRole.class);
    private static final Set<AccountRole> ADMIN_ONLY = EnumSet.of(AccountRole.ADMIN);

    public static final List<Rule> RULES = List.of(
            new Rule("/", true, ALL_ROLES),
            new Rule("/home", true, ALL_ROLES),
            new Rule("/consultation", true, ALL_ROLES),
            new Rule("/cart", true, EnumSet.of(AccountRole.STUDENT)),
            new Rule("/booking", false, ALL_ROLES),
            new Rule("/booking/checkout", false, EnumSet.of(AccountRole.STUDENT)),
            new Rule("/admin", false, ADMIN_ONLY),
            new Rule("/admin/category", false, ADMIN_ONLY),
            new Rule("/admin/package", false, ADMIN_ONLY),
            new Rule("/admin/account", false, ADMIN_ONLY),
            new Rule("/admin/report", false, ADMIN_ONLY),
            new Rule("/consultant/schedule", false, EnumSet.of(AccountRole.CONSULTANT, AccountRole.ADMIN)),
            new Rule("/auth", true, ALL_ROLES),
            new Rule("/system/status", true, ALL_ROLES),
            new Rule("/error", true, ALL_ROLES),
            new Rule("/account/sign-up", true, ALL_ROLES),
            new Rule("/account/forgot-password", true, ALL_ROLES))
            .stream()
            .sorted(Comparator.comparingInt((Rule r) -> r.prefix().length()).reversed())
            .toList();

    public static final Rule DEFAULT_RULE = new Rule("", false, ALL_ROLES);

    private final UrlPathHelper urlPathHelper = new UrlPathHelper();

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        String path = urlPathHelper.getPathWithinApplication(request);
        Decision decision = decide(path, currentAccount(request));
        if (decision == Decision.ALLOW) {
            request.setAttribute(DECISION_ATTRIBUTE, ALLOWED);
            return true;
        }
        request.setAttribute(DECISION_ATTRIBUTE, BLOCKED);
        String target = decision == Decision.LOGIN_REQUIRED ? LOGIN_URL : ACCESS_DENIED_URL;
        response.sendRedirect(request.getContextPath() + target);
        return false;
    }

    public static Decision decide(String rawPath, CurrentAccount account) {
        Rule rule = findRule(normalize(rawPath));
        if (account == null) {
            return rule.guestAllowed() ? Decision.ALLOW : Decision.LOGIN_REQUIRED;
        }
        return rule.roles().contains(account.getRole()) ? Decision.ALLOW : Decision.ACCESS_DENIED;
    }

    public static Rule findRule(String path) {
        return RULES.stream().filter(r -> r.matches(path)).findFirst().orElse(DEFAULT_RULE);
    }

    static String normalize(String path) {
        if (path == null || path.isEmpty()) {
            return "/";
        }
        String normalized = path.replaceAll("/{2,}", "/");
        int semicolon = normalized.indexOf(';');
        if (semicolon >= 0) {
            normalized = normalized.substring(0, semicolon);
        }
        if (normalized.length() > 1 && normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        return normalized.isEmpty() ? "/" : normalized;
    }

    static CurrentAccount currentAccount(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return null;
        }
        return session.getAttribute(CurrentAccount.SESSION_KEY) instanceof CurrentAccount current ? current : null;
    }
}
