package poly.edu.interceptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import poly.edu.dto.CurrentAccount;
import poly.edu.entity.Enum.AccountRole;

class LogInterceptorTest {

    private final LogInterceptor logInterceptor = new LogInterceptor();
    private final AuthInterceptor authInterceptor = new AuthInterceptor();
    private final ListAppender<ILoggingEvent> appender = new ListAppender<>();
    private final Logger logger = (Logger) LoggerFactory.getLogger(LogInterceptor.class);

    @BeforeEach
    void attach() {
        appender.start();
        logger.addAppender(appender);
    }

    @AfterEach
    void detach() {
        logger.detachAppender(appender);
    }

    private String run(MockHttpServletRequest request) throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        Object handler = new Object();
        logInterceptor.preHandle(request, response, handler);
        authInterceptor.preHandle(request, response, handler);
        logInterceptor.afterCompletion(request, response, handler, null);
        assertEquals(1, appender.list.size());
        return appender.list.get(0).getFormattedMessage();
    }

    @Test
    void logsAllowedRequestWithUserAndRole() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/booking/save");
        request.getSession().setAttribute(CurrentAccount.SESSION_KEY,
                new CurrentAccount("sv01", "Nguyễn Văn An", AccountRole.STUDENT));

        String line = run(request);

        assertTrue(line.startsWith("ACCESS time="));
        assertTrue(line.contains("method=POST"));
        assertTrue(line.contains("url=/booking/save"));
        assertTrue(line.contains("username=sv01"));
        assertTrue(line.contains("role=STUDENT"));
        assertTrue(line.contains("result=allowed"));
    }

    @Test
    void logsBlockedRequestForGuest() throws Exception {
        String line = run(new MockHttpServletRequest("GET", "/admin/category/index"));

        assertTrue(line.contains("method=GET"));
        assertTrue(line.contains("url=/admin/category/index"));
        assertTrue(line.contains("username=-"));
        assertTrue(line.contains("role=-"));
        assertTrue(line.contains("result=blocked"));
        assertTrue(line.contains("status=302"));
    }

    @Test
    void neverLogsPasswordsOrFormData() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/auth/login");
        request.setQueryString("lang=vi");
        request.addParameter("username", "sv01");
        request.addParameter("password", "MatKhauBiMat99");

        String line = run(request);

        assertTrue(line.contains("result=allowed"));
        assertFalse(line.contains("MatKhauBiMat99"));
        assertFalse(line.contains("password"));
        assertFalse(line.contains("lang=vi"));
    }
}
