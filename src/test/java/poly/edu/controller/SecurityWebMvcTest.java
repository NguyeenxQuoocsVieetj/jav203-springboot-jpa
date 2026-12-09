package poly.edu.controller;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import poly.edu.dto.CurrentAccount;
import poly.edu.entity.Enum.AccountRole;
import poly.edu.service.AccountService;
import poly.edu.service.ConsultationService;

@WebMvcTest({AuthController.class, HomeController.class})
class SecurityWebMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AccountService accountService;

    @MockitoBean
    private ConsultationService consultationService;

    private static MockHttpSession sessionOf(AccountRole role) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(CurrentAccount.SESSION_KEY, new CurrentAccount("u", "Người dùng", role));
        return session;
    }

    @Test
    void accessDeniedPageRenders() throws Exception {
        mockMvc.perform(get("/auth/access-denied").session(sessionOf(AccountRole.STUDENT)))
                .andExpect(status().isForbidden())
                .andExpect(view().name("auth/access-denied"))
                .andExpect(content().string(containsString("Không có quyền truy cập")));
    }

    @Test
    void guestOnAdminPageIsRedirectedToLogin() throws Exception {
        mockMvc.perform(get("/admin/category/index"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/auth/login"));
    }

    @Test
    void studentOnAdminPageIsRedirectedToAccessDenied() throws Exception {
        mockMvc.perform(get("/admin/category/index").session(sessionOf(AccountRole.STUDENT)))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/auth/access-denied"));
    }

    @Test
    void adminOnAdminPagePassesInterceptor() throws Exception {
        mockMvc.perform(get("/admin/category/index").session(sessionOf(AccountRole.ADMIN)))
                .andExpect(status().isNotFound());
    }

    @Test
    void consultantAndAdminOnConsultationPassInterceptor() throws Exception {
        mockMvc.perform(get("/consultation/list").session(sessionOf(AccountRole.CONSULTANT)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/consultation/list").session(sessionOf(AccountRole.ADMIN)))
                .andExpect(status().isNotFound());
    }

    @Test
    void consultantAndAdminOnCartAreDenied() throws Exception {
        mockMvc.perform(get("/cart/index").session(sessionOf(AccountRole.CONSULTANT)))
                .andExpect(redirectedUrl("/auth/access-denied"));
        mockMvc.perform(get("/cart/index").session(sessionOf(AccountRole.ADMIN)))
                .andExpect(redirectedUrl("/auth/access-denied"));
    }

    @Test
    void guestAndStudentOnCartPassInterceptor() throws Exception {
        mockMvc.perform(get("/cart/index")).andExpect(status().isNotFound());
        mockMvc.perform(get("/cart/index").session(sessionOf(AccountRole.STUDENT)))
                .andExpect(status().isNotFound());
    }

    @Test
    void reportIsAdminOnly() throws Exception {
        mockMvc.perform(get("/admin/report/revenue")).andExpect(redirectedUrl("/auth/login"));
        mockMvc.perform(get("/admin/report/revenue").session(sessionOf(AccountRole.CONSULTANT)))
                .andExpect(redirectedUrl("/auth/access-denied"));
        mockMvc.perform(get("/admin/report/revenue").session(sessionOf(AccountRole.ADMIN)))
                .andExpect(status().isNotFound());
    }

    @Test
    void consultantScheduleIsForConsultantAndAdmin() throws Exception {
        mockMvc.perform(get("/consultant/schedule/index")).andExpect(redirectedUrl("/auth/login"));
        mockMvc.perform(get("/consultant/schedule/index").session(sessionOf(AccountRole.STUDENT)))
                .andExpect(redirectedUrl("/auth/access-denied"));
        mockMvc.perform(get("/consultant/schedule/index").session(sessionOf(AccountRole.CONSULTANT)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/consultant/schedule/index").session(sessionOf(AccountRole.ADMIN)))
                .andExpect(status().isNotFound());
    }

    @Test
    void guestOnBookingIsRedirectedToLogin() throws Exception {
        mockMvc.perform(get("/booking/list"))
                .andExpect(redirectedUrl("/auth/login"));
    }

    @Test
    void guestCanOpenHomeAndLogin() throws Exception {
        mockMvc.perform(get("/home/index")).andExpect(status().isOk());
        mockMvc.perform(get("/")).andExpect(status().isOk());
        mockMvc.perform(get("/auth/login")).andExpect(status().isOk());
    }

    @Test
    void staticResourcesAreNotBlocked() throws Exception {
        mockMvc.perform(get("/css/style.css"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/images/default-package.svg"))
                .andExpect(status().isOk());
    }
}
