package poly.edu.interceptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import poly.edu.dto.CurrentAccount;
import poly.edu.entity.Enum.AccountRole;
import poly.edu.interceptor.AuthInterceptor.Decision;

class AuthInterceptorTest {

    private final AuthInterceptor interceptor = new AuthInterceptor();

    private static CurrentAccount account(String role) {
        return "GUEST".equals(role) ? null : new CurrentAccount("u", "User", AccountRole.valueOf(role));
    }

    @ParameterizedTest(name = "{0} as {1} -> {2}")
    @CsvSource({
            "/home/index, GUEST, ALLOW",
            "/home/index, STUDENT, ALLOW",
            "/home/index, CONSULTANT, ALLOW",
            "/home/index, ADMIN, ALLOW",
            "/, GUEST, ALLOW",
            "/consultation/list, GUEST, ALLOW",
            "/consultation/detail/2, STUDENT, ALLOW",
            "/consultation/list, CONSULTANT, ALLOW",
            "/consultation/list, ADMIN, ALLOW",
            "/cart/view, GUEST, ALLOW",
            "/cart/view, STUDENT, ALLOW",
            "/cart/view, CONSULTANT, ACCESS_DENIED",
            "/cart/view, ADMIN, ACCESS_DENIED",
            "/admin/report/revenue, GUEST, LOGIN_REQUIRED",
            "/admin/report/revenue, STUDENT, ACCESS_DENIED",
            "/admin/report/revenue, CONSULTANT, ACCESS_DENIED",
            "/admin/report/revenue, ADMIN, ALLOW",
            "/consultant/schedule/index, GUEST, LOGIN_REQUIRED",
            "/consultant/schedule/index, STUDENT, ACCESS_DENIED",
            "/consultant/schedule/index, CONSULTANT, ALLOW",
            "/consultant/schedule/index, ADMIN, ALLOW",
            "/booking/list, GUEST, LOGIN_REQUIRED",
            "/booking/form, STUDENT, ALLOW",
            "/booking/list, CONSULTANT, ALLOW",
            "/booking/list, ADMIN, ALLOW",
            "/booking/detail/1, STUDENT, ALLOW",
            "/booking/my-packages, STUDENT, ALLOW",
            "/booking/cancel/1, ADMIN, ALLOW",
            "/booking/checkout, GUEST, LOGIN_REQUIRED",
            "/booking/checkout, STUDENT, ALLOW",
            "/booking/checkout, CONSULTANT, ACCESS_DENIED",
            "/booking/checkout, ADMIN, ACCESS_DENIED",
            "/admin/category/index, GUEST, LOGIN_REQUIRED",
            "/admin/category/index, STUDENT, ACCESS_DENIED",
            "/admin/category/index, CONSULTANT, ACCESS_DENIED",
            "/admin/category/index, ADMIN, ALLOW",
            "/admin/package/edit/1, GUEST, LOGIN_REQUIRED",
            "/admin/package/edit/1, STUDENT, ACCESS_DENIED",
            "/admin/package/edit/1, CONSULTANT, ACCESS_DENIED",
            "/admin/package/edit/1, ADMIN, ALLOW",
            "/admin/consultant/index, GUEST, LOGIN_REQUIRED",
            "/admin/consultant/index, STUDENT, ACCESS_DENIED",
            "/admin/consultant/index, CONSULTANT, ACCESS_DENIED",
            "/admin/consultant/index, ADMIN, ALLOW",
            "/admin/booking/list, GUEST, LOGIN_REQUIRED",
            "/admin/booking/list, STUDENT, ACCESS_DENIED",
            "/admin/booking/list, CONSULTANT, ACCESS_DENIED",
            "/admin/booking/list, ADMIN, ALLOW",
            "/admin/anything/else, STUDENT, ACCESS_DENIED",
            "/admin/account/index, GUEST, LOGIN_REQUIRED",
            "/admin/account/index, STUDENT, ACCESS_DENIED",
            "/admin/account/index, CONSULTANT, ACCESS_DENIED",
            "/admin/account/index, ADMIN, ALLOW",
            "/auth/login, GUEST, ALLOW",
            "/auth/access-denied, CONSULTANT, ALLOW",
            "/system/status, GUEST, ALLOW",
            "/error, GUEST, ALLOW",
            "/account/sign-up, GUEST, ALLOW",
            "/account/forgot-password, GUEST, ALLOW",
            "/account/profile, GUEST, LOGIN_REQUIRED",
            "/account/profile, STUDENT, ALLOW",
            "/account/change-password, CONSULTANT, ALLOW",
            "/account/profile, ADMIN, ALLOW"
    })
    void matrix(String path, String role, Decision expected) {
        assertEquals(expected, AuthInterceptor.decide(path, account(role)));
    }

    @ParameterizedTest(name = "{0} as {1} -> {2}")
    @CsvSource({
            "//admin//category/index, STUDENT, ACCESS_DENIED",
            "/admin/category/, STUDENT, ACCESS_DENIED",
            "/admin/category;jsessionid=abc, GUEST, LOGIN_REQUIRED",
            "/consultation;x=1, CONSULTANT, ALLOW",
            "/cart;x=1, ADMIN, ACCESS_DENIED",
            "/consultant/schedulex, ADMIN, ALLOW",
            "/consultant/schedulex, GUEST, LOGIN_REQUIRED",
            "/homepage, GUEST, LOGIN_REQUIRED",
            "/admin/categoryX, ADMIN, ALLOW",
            "/admin/categoryX, STUDENT, ACCESS_DENIED",
            "/admin/categoryX, GUEST, LOGIN_REQUIRED",
            "/booking, GUEST, LOGIN_REQUIRED"
    })
    void pathMatchingUsesWholeSegments(String path, String role, Decision expected) {
        assertEquals(expected, AuthInterceptor.decide(path, account(role)));
    }

    @Test
    void moreSpecificRuleWins() {
        assertEquals("/account/sign-up", AuthInterceptor.findRule("/account/sign-up").prefix());
        assertEquals("/admin/category", AuthInterceptor.findRule("/admin/category/edit/1").prefix());
        assertEquals("/admin/report", AuthInterceptor.findRule("/admin/report/revenue").prefix());
        assertEquals("/consultant/schedule", AuthInterceptor.findRule("/consultant/schedule").prefix());
    }

    @Test
    void guestIsRedirectedToLogin() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/booking/list");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertFalse(interceptor.preHandle(request, response, new Object()));
        assertEquals("/auth/login", response.getRedirectedUrl());
        assertEquals(AuthInterceptor.BLOCKED, request.getAttribute(AuthInterceptor.DECISION_ATTRIBUTE));
        assertNull(request.getSession(false));
    }

    @Test
    void wrongRoleIsRedirectedToAccessDenied() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/admin/account/index");
        request.getSession().setAttribute(CurrentAccount.SESSION_KEY, account("STUDENT"));
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertFalse(interceptor.preHandle(request, response, new Object()));
        assertEquals("/auth/access-denied", response.getRedirectedUrl());
        assertEquals(AuthInterceptor.BLOCKED, request.getAttribute(AuthInterceptor.DECISION_ATTRIBUTE));
    }

    @Test
    void publicUrlPassesForGuest() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/consultation/list");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertTrue(interceptor.preHandle(request, response, new Object()));
        assertNull(response.getRedirectedUrl());
        assertEquals(AuthInterceptor.ALLOWED, request.getAttribute(AuthInterceptor.DECISION_ATTRIBUTE));
    }

    @Test
    void redirectKeepsContextPath() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/app/booking/list");
        request.setContextPath("/app");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertFalse(interceptor.preHandle(request, response, new Object()));
        assertEquals("/app/auth/login", response.getRedirectedUrl());
    }
}
