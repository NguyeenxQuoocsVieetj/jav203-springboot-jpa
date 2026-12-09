package poly.edu.controller;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import poly.edu.dto.ConsultantForm;
import poly.edu.dto.CurrentAccount;
import poly.edu.entity.Consultant;
import poly.edu.entity.Enum.AccountRole;
import poly.edu.service.ConsultantAdminService;
import poly.edu.service.ConsultantAdminService.DeleteResult;
import poly.edu.service.ConsultantAdminService.SaveResult;
import poly.edu.service.ConsultantAdminService.ToggleResult;
import poly.edu.service.ConsultationService;

@WebMvcTest(AdminConsultantController.class)
class AdminConsultantControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ConsultantAdminService consultantService;

    @MockitoBean
    private ConsultationService consultationService;

    private MockHttpSession admin;

    @BeforeEach
    void setUp() {
        admin = session(AccountRole.ADMIN);
    }

    private static MockHttpSession session(AccountRole role) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(CurrentAccount.SESSION_KEY, new CurrentAccount("u", "Người dùng", role));
        return session;
    }

    @Test
    void indexListsConsultantsAndKeepsSpecialtyFilter() throws Exception {
        when(consultantService.search("lập trình")).thenReturn(List.of(
                Consultant.builder().id(2).fullName("Trần Quốc Huy").email("huy@example.com")
                        .specialty("Lập trình").active(false).build()));
        when(consultantService.specialties()).thenReturn(List.of("Lập trình", "Kỹ năng"));

        mockMvc.perform(get("/admin/consultant/index").session(admin).param("specialty", "lập trình"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/consultant/index"))
                .andExpect(content().string(containsString("Trần Quốc Huy")))
                .andExpect(content().string(containsString("huy@example.com")))
                .andExpect(content().string(containsString("/admin/consultant/toggle/2")))
                .andExpect(content().string(containsString("/admin/consultant/delete/2")))
                .andExpect(content().string(containsString("Mở khóa")));
    }

    @Test
    void nonAdminsAreBlocked() throws Exception {
        for (AccountRole role : new AccountRole[]{AccountRole.STUDENT, AccountRole.CONSULTANT}) {
            mockMvc.perform(get("/admin/consultant/index").session(session(role)))
                    .andExpect(redirectedUrl("/auth/access-denied"));
            mockMvc.perform(post("/admin/consultant/toggle/1").session(session(role)))
                    .andExpect(redirectedUrl("/auth/access-denied"));
        }
        mockMvc.perform(get("/admin/consultant/index")).andExpect(redirectedUrl("/auth/login"));

        verify(consultantService, never()).toggleActive(anyInt());
        verify(consultantService, never()).delete(anyInt());
    }

    @Test
    void createWithValidDataRedirects() throws Exception {
        when(consultantService.create(any(ConsultantForm.class))).thenReturn(SaveResult.SAVED);

        mockMvc.perform(post("/admin/consultant/create").session(admin)
                        .param("fullName", "Chuyên viên mới").param("email", "cv@example.com").param("active", "true"))
                .andExpect(redirectedUrl("/admin/consultant/index"))
                .andExpect(flash().attribute("messageKey", "admin.consultant.create.success"));
    }

    @Test
    void createValidatesNameAndEmailFormat() throws Exception {
        mockMvc.perform(post("/admin/consultant/create").session(admin).param("fullName", " ").param("email", "sai"))
                .andExpect(view().name("admin/consultant/form"))
                .andExpect(content().string(containsString("Họ tên chuyên viên không được để trống")))
                .andExpect(content().string(containsString("Email không đúng định dạng")));

        verify(consultantService, never()).create(any());
    }

    @Test
    void createWarnsAboutDuplicateEmail() throws Exception {
        when(consultantService.create(any(ConsultantForm.class))).thenReturn(SaveResult.DUPLICATE_EMAIL);

        mockMvc.perform(post("/admin/consultant/create").session(admin).param("fullName", "Trùng email")
                        .param("email", "cv@example.com"))
                .andExpect(view().name("admin/consultant/form"))
                .andExpect(content().string(containsString("Email này đã được dùng cho một chuyên viên khác")));
    }

    @Test
    void editFormShowsEmailLinkHint() throws Exception {
        ConsultantForm form = new ConsultantForm();
        form.setId(2);
        form.setFullName("Trần Quốc Huy");
        when(consultantService.findForm(2)).thenReturn(Optional.of(form));

        mockMvc.perform(get("/admin/consultant/edit/2").session(admin))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/admin/consultant/update")))
                .andExpect(content().string(containsString("liên kết với tài khoản Consultant")));
    }

    @Test
    void editAndUpdateOfMissingConsultantReturnToIndex() throws Exception {
        when(consultantService.findForm(99)).thenReturn(Optional.empty());
        when(consultantService.update(any(ConsultantForm.class))).thenReturn(SaveResult.NOT_FOUND);

        mockMvc.perform(get("/admin/consultant/edit/99").session(admin))
                .andExpect(redirectedUrl("/admin/consultant/index"))
                .andExpect(flash().attribute("errorKey", "admin.consultant.notFound"));
        mockMvc.perform(post("/admin/consultant/update").session(admin).param("id", "99").param("fullName", "x"))
                .andExpect(flash().attribute("errorKey", "admin.consultant.notFound"));
    }

    @Test
    void updateShowsDuplicateEmailError() throws Exception {
        when(consultantService.update(any(ConsultantForm.class))).thenReturn(SaveResult.DUPLICATE_EMAIL);

        mockMvc.perform(post("/admin/consultant/update").session(admin).param("id", "2").param("fullName", "Huy")
                        .param("email", "dup@example.com"))
                .andExpect(view().name("admin/consultant/form"))
                .andExpect(content().string(containsString("Email này đã được dùng cho một chuyên viên khác")));
    }

    @Test
    void toggleReportsLockedAndUnlocked() throws Exception {
        when(consultantService.toggleActive(1)).thenReturn(ToggleResult.LOCKED);
        when(consultantService.toggleActive(2)).thenReturn(ToggleResult.UNLOCKED);

        mockMvc.perform(post("/admin/consultant/toggle/1").session(admin))
                .andExpect(redirectedUrl("/admin/consultant/index"))
                .andExpect(flash().attribute("messageKey", "admin.consultant.locked"));
        mockMvc.perform(post("/admin/consultant/toggle/2").session(admin))
                .andExpect(flash().attribute("messageKey", "admin.consultant.unlocked"));
    }

    @Test
    void deleteReportsEachOutcome() throws Exception {
        when(consultantService.delete(1)).thenReturn(DeleteResult.DELETED);
        when(consultantService.delete(2)).thenReturn(DeleteResult.HAS_BOOKINGS);
        when(consultantService.delete(3)).thenReturn(DeleteResult.DEFAULT_OF_PACKAGES);
        when(consultantService.delete(4)).thenReturn(DeleteResult.NOT_FOUND);

        mockMvc.perform(post("/admin/consultant/delete/1").session(admin))
                .andExpect(flash().attribute("messageKey", "admin.consultant.delete.success"));
        mockMvc.perform(post("/admin/consultant/delete/2").session(admin))
                .andExpect(flash().attribute("errorKey", "admin.consultant.delete.hasBookings"));
        mockMvc.perform(post("/admin/consultant/delete/3").session(admin))
                .andExpect(flash().attribute("errorKey", "admin.consultant.delete.hasPackages"));
        mockMvc.perform(post("/admin/consultant/delete/4").session(admin))
                .andExpect(flash().attribute("errorKey", "admin.consultant.notFound"));
    }

    @Test
    void deleteAndToggleDoNotAcceptGet() throws Exception {
        mockMvc.perform(get("/admin/consultant/delete/1").session(admin)).andExpect(status().isMethodNotAllowed());
        mockMvc.perform(get("/admin/consultant/toggle/1").session(admin)).andExpect(status().isMethodNotAllowed());
    }
}
