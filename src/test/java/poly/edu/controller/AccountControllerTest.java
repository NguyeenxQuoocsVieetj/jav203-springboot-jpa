package poly.edu.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import poly.edu.dto.CurrentAccount;
import poly.edu.dto.SignUpForm;
import poly.edu.entity.Account;
import poly.edu.entity.Enum.AccountRole;
import poly.edu.service.AccountService;
import poly.edu.service.ConsultationService;

@WebMvcTest(AccountController.class)
class AccountControllerTest {

    private static final String SECRET = "MatKhauBiMat99";
    private static final String HASH = "$2a$10$V1IiFTAWOMt9ZddSGz0acOtyVyVbIU2lTMBNeYf061Y4C5ZjQNl0e";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AccountService accountService;

    @MockitoBean
    private ConsultationService consultationService;

    private MockHttpSession session;

    @BeforeEach
    void setUp() {
        session = new MockHttpSession();
        session.setAttribute(CurrentAccount.SESSION_KEY,
                new CurrentAccount("sv01", "Nguyễn Văn An", AccountRole.STUDENT));
        when(accountService.findByUsername("sv01")).thenReturn(Optional.of(Account.builder()
                .username("sv01").password(HASH).fullname("Nguyễn Văn An").email("sv01@example.com")
                .role(AccountRole.STUDENT).active(true).build()));
    }

    @Test
    void signUpShowsValidationErrors() throws Exception {
        mockMvc.perform(post("/account/sign-up")
                        .param("username", "a!")
                        .param("password", "123")
                        .param("confirmPassword", "456")
                        .param("fullname", "")
                        .param("email", "sai-email"))
                .andExpect(status().isOk())
                .andExpect(view().name("account/sign-up"))
                .andExpect(content().string(containsString("Tên đăng nhập phải từ 3 đến 50 ký tự")))
                .andExpect(content().string(containsString("Tên đăng nhập chỉ gồm chữ cái không dấu")))
                .andExpect(content().string(containsString("Mật khẩu phải từ 6 đến 72 ký tự")))
                .andExpect(content().string(containsString("Mật khẩu nhập lại không khớp")))
                .andExpect(content().string(containsString("Họ tên không được để trống")))
                .andExpect(content().string(containsString("Email không đúng định dạng")));
        verify(accountService, never()).register(any());
    }

    @Test
    void signUpRejectsExistingUsernameAndDoesNotEchoPassword() throws Exception {
        when(accountService.usernameExists("sv01")).thenReturn(true);

        mockMvc.perform(post("/account/sign-up")
                        .param("username", "sv01")
                        .param("password", SECRET)
                        .param("confirmPassword", SECRET)
                        .param("fullname", "Nguyễn Văn An")
                        .param("email", "sv01@example.com"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Tên đăng nhập đã tồn tại")))
                .andExpect(content().string(containsString("value=\"Nguyễn Văn An\"")))
                .andExpect(content().string(not(containsString(SECRET))));
        verify(accountService, never()).register(any());
    }

    @Test
    void signUpSuccessRedirectsToLogin() throws Exception {
        mockMvc.perform(post("/account/sign-up")
                        .param("username", "sv09")
                        .param("password", SECRET)
                        .param("confirmPassword", SECRET)
                        .param("fullname", "Lê Văn C")
                        .param("email", "sv09@example.com"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/auth/login"))
                .andExpect(flash().attribute("messageKey", "account.signUp.success"));
        verify(accountService).register(any(SignUpForm.class));
    }

    @Test
    void profileRequiresLogin() throws Exception {
        mockMvc.perform(get("/account/profile")).andExpect(redirectedUrl("/auth/login"));
        mockMvc.perform(get("/account/change-password")).andExpect(redirectedUrl("/auth/login"));
        mockMvc.perform(post("/account/profile")).andExpect(redirectedUrl("/auth/login"));
        mockMvc.perform(post("/account/change-password")).andExpect(redirectedUrl("/auth/login"));
    }

    @Test
    void profileShowsDataAndMenuButNeverPassword() throws Exception {
        mockMvc.perform(get("/account/profile").session(session))
                .andExpect(status().isOk())
                .andExpect(view().name("account/profile"))
                .andExpect(content().string(containsString("sv01@example.com")))
                .andExpect(content().string(containsString("Sinh viên")))
                .andExpect(content().string(containsString("Đăng xuất")))
                .andExpect(content().string(not(containsString(HASH))))
                .andExpect(content().string(not(containsString("$2a$"))));
    }

    @Test
    void profileUpdateRedirectsAndRefreshesSession() throws Exception {
        when(accountService.updateProfile("sv01", "Tên Mới", "moi@example.com"))
                .thenReturn(new CurrentAccount("sv01", "Tên Mới", AccountRole.STUDENT));

        mockMvc.perform(post("/account/profile").session(session)
                        .param("fullname", "Tên Mới")
                        .param("email", "moi@example.com"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/account/profile"))
                .andExpect(flash().attribute("messageKey", "account.profile.success"));

        assertEquals("Tên Mới", ((CurrentAccount) session.getAttribute(CurrentAccount.SESSION_KEY)).getFullname());
    }

    @Test
    void profileUpdateShowsValidationErrors() throws Exception {
        mockMvc.perform(post("/account/profile").session(session)
                        .param("fullname", "")
                        .param("email", "sai"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Họ tên không được để trống")))
                .andExpect(content().string(containsString("Email không đúng định dạng")));
        verify(accountService, never()).updateProfile(any(), any(), any());
    }

    @Test
    void changePasswordWithWrongCurrentShowsError() throws Exception {
        when(accountService.changePassword("sv01", SECRET, "moi123456")).thenReturn(false);

        mockMvc.perform(post("/account/change-password").session(session)
                        .param("currentPassword", SECRET)
                        .param("newPassword", "moi123456")
                        .param("confirmPassword", "moi123456"))
                .andExpect(status().isOk())
                .andExpect(view().name("account/change-password"))
                .andExpect(content().string(containsString("Mật khẩu hiện tại không đúng")))
                .andExpect(content().string(not(containsString(SECRET))))
                .andExpect(content().string(not(containsString("moi123456"))));
    }

    @Test
    void changePasswordMismatchDoesNotCallService() throws Exception {
        mockMvc.perform(post("/account/change-password").session(session)
                        .param("currentPassword", SECRET)
                        .param("newPassword", "moi123456")
                        .param("confirmPassword", "khac12345"))
                .andExpect(content().string(containsString("Mật khẩu nhập lại không khớp")));
        verify(accountService, never()).changePassword(any(), any(), any());
    }

    @Test
    void changePasswordSuccessRedirects() throws Exception {
        when(accountService.changePassword("sv01", SECRET, "moi123456")).thenReturn(true);

        mockMvc.perform(post("/account/change-password").session(session)
                        .param("currentPassword", SECRET)
                        .param("newPassword", "moi123456")
                        .param("confirmPassword", "moi123456"))
                .andExpect(redirectedUrl("/account/profile"))
                .andExpect(flash().attribute("messageKey", "account.changePassword.success"));
    }

    @Test
    void forgotPasswordWithUnknownAccountShowsGenericMessage() throws Exception {
        when(accountService.resetPassword("khongco", "a@example.com")).thenReturn(Optional.empty());

        mockMvc.perform(post("/account/forgot-password")
                        .param("username", "khongco")
                        .param("email", "a@example.com"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Thông tin không khớp với tài khoản nào đang hoạt động.")));
    }

    @Test
    void forgotPasswordShowsTemporaryPasswordOnceWithoutCaching() throws Exception {
        when(accountService.resetPassword("sv01", "sv01@example.com")).thenReturn(Optional.of("TmpPass2345"));

        mockMvc.perform(post("/account/forgot-password")
                        .param("username", "sv01")
                        .param("email", "sv01@example.com"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(content().string(containsString("TmpPass2345")));
    }

    @Test
    void forgotPasswordValidatesInput() throws Exception {
        mockMvc.perform(post("/account/forgot-password").param("username", "").param("email", "sai"))
                .andExpect(content().string(containsString("Tên đăng nhập không được để trống")))
                .andExpect(content().string(containsString("Email không đúng định dạng")));
        verify(accountService, never()).resetPassword(any(), any());
    }
}
