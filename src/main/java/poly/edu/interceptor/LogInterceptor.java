package poly.edu.interceptor;

import java.time.LocalDateTime;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import poly.edu.dto.CurrentAccount;

public class LogInterceptor implements HandlerInterceptor {

    private static final Logger log = LoggerFactory.getLogger(LogInterceptor.class);
    private static final String START_ATTRIBUTE = LogInterceptor.class.getName() + ".START";

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        request.setAttribute(START_ATTRIBUTE, LocalDateTime.now());
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler,
                                Exception ex) {
        Object start = request.getAttribute(START_ATTRIBUTE);
        LocalDateTime time = start instanceof LocalDateTime value ? value : LocalDateTime.now();
        CurrentAccount account = AuthInterceptor.currentAccount(request);
        Object decision = request.getAttribute(AuthInterceptor.DECISION_ATTRIBUTE);
        String result = AuthInterceptor.BLOCKED.equals(decision) ? AuthInterceptor.BLOCKED : AuthInterceptor.ALLOWED;
        log.info("ACCESS time={} method={} url={} username={} role={} result={} status={}",
                time,
                request.getMethod(),
                request.getRequestURI(),
                account == null ? "-" : account.getUsername(),
                account == null ? "-" : account.getRole(),
                result,
                response.getStatus());
    }
}
