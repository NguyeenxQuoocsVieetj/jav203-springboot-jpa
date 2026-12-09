package poly.edu.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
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

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import poly.edu.dto.AccountAdminForm;
import poly.edu.dto.CurrentAccount;
import poly.edu.entity.Account;
import poly.edu.entity.Enum.AccountRole;
import poly.edu.service.AccountAdminService;
import poly.edu.service.AccountAdminService.DeleteResult;
import poly.edu.service.AccountAdminService.SaveResult;
import poly.edu.service.AccountAdminService.ToggleResult;
import poly.edu.service.ConsultationService;

@WebMvcTest(AdminAccountController.class)
class AdminAccountControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AccountAdminService accountService;

    @MockitoBean
    private ConsultationService consultationService;

    private MockHttpSession admin;

    @BeforeEach
    void setUp() {
        admin = new MockHttpSession();
        admin.setAttribute(CurrentAccount.SESSION_KEY, new CurrentAccount("admin", "Quản trị", AccountRole.ADMIN));
    }

    private static MockHttpSession session(AccountRole role) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(CurrentAccount.SESSION_KEY, new CurrentAccount("u", "Người dùng", role));
        return session;
    }

    private static Account account(String username, AccountRole role, boolean active) {
        return Account.builder().username(username).password("$2a$10$secrethashvalue").fullname("Họ tên " + username)
                .email(username + "@example.com").role(role).active(active).build();
    }

    @Test
    void indexListsAccountsWithoutLeakingPasswordsAndHidesSelfActions() throws Exception {
        when(accountService.search(any(), any(), any())).thenReturn(List.of(
                account("admin", AccountRole.ADMIN, true), account("sv01", AccountRole.STUDENT, false)));

        mockMvc.perform(get("/admin/account/index").session(admin))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/account/index"))
                .andExpect(content().string(containsString("sv01@example.com")))
                .andExpect(content().string(containsString("/admin/account/toggle/sv01")))
                .andExpect(content().string(containsString("/admin/account/delete/sv01")))
                .andExpect(content().string(not(containsString("/admin/account/toggle/admin"))))
                .andExpect(content().string(not(containsString("/admin/account/delete/admin"))))
                .andExpect(content().string(not(containsString("$2a$"))))
                .andExpect(content().string(not(containsString("secrethashvalue"))));
    }

    @Test
    void indexPassesSearchCriteria() throws Exception {
        when(accountService.search(any(), any(), any())).thenReturn(List.of());

        mockMvc.perform(get("/admin/account/index").session(admin)
                        .param("keyword", "an").param("role", "CONSULTANT").param("active", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Không có tài khoản nào.")));

        verify(accountService).search("an", AccountRole.CONSULTANT, true);
    }

    @Test
    void nonAdminsAreBlocked() throws Exception {
        for (AccountRole role : new AccountRole[]{AccountRole.STUDENT, AccountRole.CONSULTANT}) {
            mockMvc.perform(get("/admin/account/index").session(session(role)))
                    .andExpect(redirectedUrl("/auth/access-denied"));
            mockMvc.perform(post("/admin/account/delete/sv01").session(session(role)))
                    .andExpect(redirectedUrl("/auth/access-denied"));
        }
        mockMvc.perform(post("/admin/account/create")).andExpect(redirectedUrl("/auth/login"));

        verify(accountService, never()).create(any());
        verify(accountService, never()).delete(anyString(), any());
    }

    @Test
    void createFormOffersEveryRoleAndUsesPasswordInput() throws Exception {
        mockMvc.perform(get("/admin/account/create").session(admin))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Quản trị viên")))
                .andExpect(content().string(containsString("Chuyên viên tư vấn")))
                .andExpect(content().string(containsString("Sinh viên")))
                .andExpect(content().string(containsString("type=\"password\"")));
    }

    @Test
    void createWithValidDataRedirects() throws Exception {
        when(accountService.create(any(AccountAdminForm.class))).thenReturn(SaveResult.SAVED);

        mockMvc.perform(post("/admin/account/create").session(admin)
                        .param("username", "newuser").param("password", "matkhau123").param("fullname", "Người mới")
                        .param("email", "new@example.com").param("role", "CONSULTANT").param("active", "true"))
                .andExpect(redirectedUrl("/admin/account/index"))
                .andExpect(flash().attribute("messageKey", "admin.account.create.success"));

        ArgumentCaptor<AccountAdminForm> form = ArgumentCaptor.forClass(AccountAdminForm.class);
        verify(accountService).create(form.capture());
        assertEquals(AccountRole.CONSULTANT, form.getValue().getRole());
    }

    @Test
    void createRequiresPasswordAndValidatesEveryField() throws Exception {
        mockMvc.perform(post("/admin/account/create").session(admin)
                        .param("username", "a b").param("fullname", " ").param("email", "sai"))
                .andExpect(view().name("admin/account/form"))
                .andExpect(content().string(containsString("Mật khẩu không được để trống")))
                .andExpect(content().string(containsString("Tên đăng nhập chỉ gồm")))
                .andExpect(content().string(containsString("Họ tên không được để trống")))
                .andExpect(content().string(containsString("Email không đúng định dạng")))
                .andExpect(content().string(containsString("Vui lòng chọn vai trò")));

        verify(accountService, never()).create(any());
    }

    @Test
    void createRejectsShortPasswordAndDoesNotEchoItBack() throws Exception {
        mockMvc.perform(post("/admin/account/create").session(admin)
                        .param("username", "newuser").param("password", "abc").param("fullname", "Người mới")
                        .param("email", "new@example.com").param("role", "STUDENT"))
                .andExpect(view().name("admin/account/form"))
                .andExpect(content().string(containsString("Mật khẩu phải từ 6 đến 72 ký tự")))
                .andExpect(content().string(not(containsString("value=\"abc\""))));

        verify(accountService, never()).create(any());
    }

    @Test
    void createShowsDuplicateUsername() throws Exception {
        when(accountService.create(any(AccountAdminForm.class))).thenReturn(SaveResult.DUPLICATE_USERNAME);

        mockMvc.perform(post("/admin/account/create").session(admin)
                        .param("username", "sv01").param("password", "matkhau123").param("fullname", "Trùng")
                        .param("email", "t@example.com").param("role", "STUDENT"))
                .andExpect(view().name("admin/account/form"))
                .andExpect(content().string(containsString("Tên đăng nhập đã tồn tại")));
    }

    @Test
    void editFormOfOtherAccountNeverShowsPassword() throws Exception {
        AccountAdminForm form = new AccountAdminForm();
        form.setUsername("sv01");
        form.setFullname("Sinh viên một");
        form.setEmail("sv01@example.com");
        form.setRole(AccountRole.STUDENT);
        form.setPassword("khong-duoc-hien");
        when(accountService.findForm("sv01")).thenReturn(Optional.of(form));

        mockMvc.perform(get("/admin/account/edit/sv01").session(admin))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Để trống để giữ mật khẩu hiện tại.")))
                .andExpect(content().string(not(containsString("khong-duoc-hien"))))
                .andExpect(content().string(containsString("/admin/account/update")));
        assertNull(form.getPassword());
    }

    @Test
    void editFormOfSelfLocksRoleAndActiveControls() throws Exception {
        AccountAdminForm form = new AccountAdminForm();
        form.setUsername("admin");
        form.setFullname("Quản trị");
        form.setEmail("admin@example.com");
        form.setRole(AccountRole.ADMIN);
        form.setActive(true);
        when(accountService.findForm("admin")).thenReturn(Optional.of(form));

        mockMvc.perform(get("/admin/account/edit/admin").session(admin))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("disabled")))
                .andExpect(content().string(containsString("Bạn không thể tự khóa")));
    }

    @Test
    void editOfMissingAccountReturnsToIndex() throws Exception {
        when(accountService.findForm("none")).thenReturn(Optional.empty());

        mockMvc.perform(get("/admin/account/edit/none").session(admin))
                .andExpect(redirectedUrl("/admin/account/index"))
                .andExpect(flash().attribute("errorKey", "admin.account.notFound"));
    }

    @Test
    void updateAllowsBlankPasswordAndPassesCurrentUsername() throws Exception {
        when(accountService.update(any(AccountAdminForm.class), anyString())).thenReturn(SaveResult.SAVED);

        mockMvc.perform(post("/admin/account/update").session(admin)
                        .param("username", "sv01").param("password", "").param("fullname", "Tên mới")
                        .param("email", "sv01@example.com").param("role", "STUDENT").param("active", "true"))
                .andExpect(redirectedUrl("/admin/account/index"))
                .andExpect(flash().attribute("messageKey", "admin.account.update.success"));

        verify(accountService).update(any(AccountAdminForm.class), eq("admin"));
    }

    @Test
    void updateRejectsTooShortNewPassword() throws Exception {
        mockMvc.perform(post("/admin/account/update").session(admin)
                        .param("username", "sv01").param("password", "123").param("fullname", "Tên")
                        .param("email", "sv01@example.com").param("role", "STUDENT"))
                .andExpect(view().name("admin/account/form"))
                .andExpect(content().string(containsString("Mật khẩu phải từ 6 đến 72 ký tự")));

        verify(accountService, never()).update(any(), any());
    }

    @Test
    void updateOfSelfWithDemotionShowsProtectionMessage() throws Exception {
        when(accountService.update(any(AccountAdminForm.class), eq("admin"))).thenReturn(SaveResult.SELF_PROTECTED);

        mockMvc.perform(post("/admin/account/update").session(admin)
                        .param("username", "admin").param("fullname", "Quản trị").param("email", "a@example.com")
                        .param("role", "STUDENT").param("active", "true"))
                .andExpect(view().name("admin/account/form"))
                .andExpect(content().string(containsString("Bạn không thể tự khóa, tự xóa hoặc tự đổi vai trò")));
    }

    @Test
    void toggleReportsEveryOutcome() throws Exception {
        when(accountService.toggleActive("sv01", "admin")).thenReturn(ToggleResult.LOCKED);
        when(accountService.toggleActive("sv02", "admin")).thenReturn(ToggleResult.UNLOCKED);
        when(accountService.toggleActive("admin", "admin")).thenReturn(ToggleResult.SELF_PROTECTED);
        when(accountService.toggleActive("none", "admin")).thenReturn(ToggleResult.NOT_FOUND);

        mockMvc.perform(post("/admin/account/toggle/sv01").session(admin))
                .andExpect(flash().attribute("messageKey", "admin.account.locked"));
        mockMvc.perform(post("/admin/account/toggle/sv02").session(admin))
                .andExpect(flash().attribute("messageKey", "admin.account.unlocked"));
        mockMvc.perform(post("/admin/account/toggle/admin").session(admin))
                .andExpect(flash().attribute("errorKey", "admin.account.self.protected"));
        mockMvc.perform(post("/admin/account/toggle/none").session(admin))
                .andExpect(flash().attribute("errorKey", "admin.account.notFound"));
    }

    @Test
    void deleteReportsEveryOutcome() throws Exception {
        when(accountService.delete("sv02", "admin")).thenReturn(DeleteResult.DELETED);
        when(accountService.delete("admin", "admin")).thenReturn(DeleteResult.SELF_PROTECTED);
        when(accountService.delete("sv01", "admin")).thenReturn(DeleteResult.HAS_BOOKINGS);
        when(accountService.delete("none", "admin")).thenReturn(DeleteResult.NOT_FOUND);

        mockMvc.perform(post("/admin/account/delete/sv02").session(admin))
                .andExpect(redirectedUrl("/admin/account/index"))
                .andExpect(flash().attribute("messageKey", "admin.account.delete.success"));
        mockMvc.perform(post("/admin/account/delete/admin").session(admin))
                .andExpect(flash().attribute("errorKey", "admin.account.self.protected"));
        mockMvc.perform(post("/admin/account/delete/sv01").session(admin))
                .andExpect(flash().attribute("errorKey", "admin.account.delete.hasBookings"));
        mockMvc.perform(post("/admin/account/delete/none").session(admin))
                .andExpect(flash().attribute("errorKey", "admin.account.notFound"));
    }

    @Test
    void deleteAndToggleDoNotAcceptGet() throws Exception {
        mockMvc.perform(get("/admin/account/delete/sv01").session(admin)).andExpect(status().isMethodNotAllowed());
        mockMvc.perform(get("/admin/account/toggle/sv01").session(admin)).andExpect(status().isMethodNotAllowed());
    }
}
