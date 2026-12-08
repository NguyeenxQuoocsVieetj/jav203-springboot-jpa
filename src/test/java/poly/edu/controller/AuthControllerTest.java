package poly.edu.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import poly.edu.dto.CurrentAccount;
import poly.edu.entity.Enum.AccountRole;
import poly.edu.service.AccountService;
import poly.edu.service.ConsultationService;
import poly.edu.service.AccountService.LoginResult;
import poly.edu.service.AccountService.LoginStatus;

@WebMvcTest(AuthController.class)
class AuthControllerTest {

    private static final String SECRET = "MatKhauBiMat99";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AccountService accountService;

    @MockitoBean
    private ConsultationService consultationService;

    @Test
    void loginPageRenders() throws Exception {
        mockMvc.perform(get("/auth/login"))
                .andExpect(status().isOk())
                .andExpect(view().name("auth/login"))
                .andExpect(content().string(containsString("Quên mật khẩu?")));
    }

    @Test
    void blankLoginShowsValidationErrors() throws Exception {
        mockMvc.perform(post("/auth/login"))
                .andExpect(status().isOk())
                .andExpect(view().name("auth/login"))
                .andExpect(content().string(containsString("Tên đăng nhập không được để trống")))
                .andExpect(content().string(containsString("Mật khẩu không được để trống")));
        verify(accountService, never()).login(any(), any());
    }

    @Test
    void wrongCredentialsShowGenericMessageAndDoNotEchoPassword() throws Exception {
        when(accountService.login("sv01", SECRET))
                .thenReturn(new LoginResult(LoginStatus.INVALID_CREDENTIALS, null));

        mockMvc.perform(post("/auth/login").param("username", "sv01").param("password", SECRET))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Tên đăng nhập hoặc mật khẩu không đúng.")))
                .andExpect(content().string(containsString("value=\"sv01\"")))
                .andExpect(content().string(not(containsString(SECRET))));
    }

    @Test
    void inactiveAccountShowsLockedMessage() throws Exception {
        when(accountService.login("sv02", SECRET)).thenReturn(new LoginResult(LoginStatus.INACTIVE, null));

        MvcResult result = mockMvc.perform(post("/auth/login").param("username", "sv02").param("password", SECRET))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Tài khoản của bạn đã bị khóa")))
                .andReturn();
        assertNull(result.getRequest().getSession().getAttribute(CurrentAccount.SESSION_KEY));
    }

    @Test
    void successfulLoginStoresMinimalAccountInSessionAndRedirects() throws Exception {
        CurrentAccount current = new CurrentAccount("sv01", "Nguyễn Văn An", AccountRole.STUDENT);
        when(accountService.login("sv01", SECRET)).thenReturn(new LoginResult(LoginStatus.SUCCESS, current));

        MvcResult result = mockMvc.perform(post("/auth/login").param("username", "sv01").param("password", SECRET))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/home/index"))
                .andReturn();

        MockHttpSession session = (MockHttpSession) result.getRequest().getSession();
        assertEquals(current, session.getAttribute(CurrentAccount.SESSION_KEY));
        var names = java.util.Collections.list(session.getAttributeNames());
        assertTrue(names.stream().noneMatch(n -> String.valueOf(session.getAttribute(n)).contains(SECRET)));
    }

    @Test
    void loggedInUserVisitingLoginIsRedirected() throws Exception {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(CurrentAccount.SESSION_KEY, new CurrentAccount("sv01", "An", AccountRole.STUDENT));

        mockMvc.perform(get("/auth/login").session(session))
                .andExpect(redirectedUrl("/home/index"));
    }

    @Test
    void logoutInvalidatesSession() throws Exception {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(CurrentAccount.SESSION_KEY, new CurrentAccount("sv01", "An", AccountRole.STUDENT));

        mockMvc.perform(get("/auth/logout").session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/auth/login"))
                .andExpect(flash().attribute("messageKey", "auth.logout.success"));

        assertTrue(session.isInvalid());
    }
}
