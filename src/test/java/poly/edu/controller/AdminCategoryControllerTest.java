package poly.edu.controller;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import poly.edu.dto.CategoryForm;
import poly.edu.dto.CurrentAccount;
import poly.edu.entity.Enum.AccountRole;
import poly.edu.service.CategoryAdminService;
import poly.edu.service.CategoryAdminService.CategoryRow;
import poly.edu.service.CategoryAdminService.DeleteResult;
import poly.edu.service.CategoryAdminService.SaveResult;
import poly.edu.service.ConsultationService;

@WebMvcTest(AdminCategoryController.class)
class AdminCategoryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CategoryAdminService categoryService;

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
    void indexListsCategoriesWithPackageCounts() throws Exception {
        when(categoryService.findRows()).thenReturn(List.of(new CategoryRow("STUDY", "Tư vấn học tập", 3)));

        mockMvc.perform(get("/admin/category/index").session(admin))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/category/index"))
                .andExpect(content().string(containsString("Tư vấn học tập")))
                .andExpect(content().string(containsString("/admin/category/edit/STUDY")))
                .andExpect(content().string(containsString("/admin/category/delete/STUDY")));
    }

    @Test
    void nonAdminsAreBlockedFromEveryUrl() throws Exception {
        for (AccountRole role : new AccountRole[]{AccountRole.STUDENT, AccountRole.CONSULTANT}) {
            mockMvc.perform(get("/admin/category/index").session(session(role)))
                    .andExpect(redirectedUrl("/auth/access-denied"));
            mockMvc.perform(post("/admin/category/delete/STUDY").session(session(role)))
                    .andExpect(redirectedUrl("/auth/access-denied"));
        }
        mockMvc.perform(post("/admin/category/create")).andExpect(redirectedUrl("/auth/login"));

        verify(categoryService, never()).create(any());
        verify(categoryService, never()).delete(any());
    }

    @Test
    void createFormRenders() throws Exception {
        mockMvc.perform(get("/admin/category/create").session(admin))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/category/form"))
                .andExpect(content().string(containsString("/admin/category/create")));
    }

    @Test
    void createWithValidDataRedirectsToIndex() throws Exception {
        when(categoryService.create(any(CategoryForm.class))).thenReturn(SaveResult.SAVED);

        mockMvc.perform(post("/admin/category/create").session(admin).param("id", "NEW").param("name", "Loại mới"))
                .andExpect(redirectedUrl("/admin/category/index"))
                .andExpect(flash().attribute("messageKey", "admin.category.create.success"));
    }

    @Test
    void createWithInvalidDataShowsErrorsAndSavesNothing() throws Exception {
        mockMvc.perform(post("/admin/category/create").session(admin).param("id", "sai id!").param("name", " "))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/category/form"))
                .andExpect(content().string(containsString("Mã loại gồm 1-20 ký tự")))
                .andExpect(content().string(containsString("Tên loại không được để trống")));

        verify(categoryService, never()).create(any());
    }

    @Test
    void createWithDuplicateIdShowsFieldError() throws Exception {
        when(categoryService.create(any(CategoryForm.class))).thenReturn(SaveResult.DUPLICATE_ID);

        mockMvc.perform(post("/admin/category/create").session(admin).param("id", "STUDY").param("name", "Trùng"))
                .andExpect(view().name("admin/category/form"))
                .andExpect(content().string(containsString("Mã loại đã tồn tại")));
    }

    @Test
    void editFormIsFilledAndIdIsReadonly() throws Exception {
        when(categoryService.findForm("STUDY")).thenReturn(Optional.of(new CategoryForm("STUDY", "Tư vấn học tập")));

        mockMvc.perform(get("/admin/category/edit/STUDY").session(admin))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"Tư vấn học tập\"")))
                .andExpect(content().string(containsString("readonly")))
                .andExpect(content().string(containsString("/admin/category/update")));
    }

    @Test
    void editOfMissingCategoryReturnsToIndex() throws Exception {
        when(categoryService.findForm("NONE")).thenReturn(Optional.empty());

        mockMvc.perform(get("/admin/category/edit/NONE").session(admin))
                .andExpect(redirectedUrl("/admin/category/index"))
                .andExpect(flash().attribute("errorKey", "admin.category.notFound"));
    }

    @Test
    void updateRedirectsOnSuccessAndReportsMissing() throws Exception {
        when(categoryService.update(any(CategoryForm.class))).thenReturn(SaveResult.SAVED);

        mockMvc.perform(post("/admin/category/update").session(admin).param("id", "STUDY").param("name", "Mới"))
                .andExpect(redirectedUrl("/admin/category/index"))
                .andExpect(flash().attribute("messageKey", "admin.category.update.success"));

        when(categoryService.update(any(CategoryForm.class))).thenReturn(SaveResult.NOT_FOUND);

        mockMvc.perform(post("/admin/category/update").session(admin).param("id", "NONE").param("name", "Mới"))
                .andExpect(flash().attribute("errorKey", "admin.category.notFound"));
    }

    @Test
    void deleteReportsEachOutcome() throws Exception {
        when(categoryService.delete("OK")).thenReturn(DeleteResult.DELETED);
        when(categoryService.delete("BUSY")).thenReturn(DeleteResult.HAS_PACKAGES);
        when(categoryService.delete("NONE")).thenReturn(DeleteResult.NOT_FOUND);

        mockMvc.perform(post("/admin/category/delete/OK").session(admin))
                .andExpect(redirectedUrl("/admin/category/index"))
                .andExpect(flash().attribute("messageKey", "admin.category.delete.success"));
        mockMvc.perform(post("/admin/category/delete/BUSY").session(admin))
                .andExpect(flash().attribute("errorKey", "admin.category.delete.hasPackages"));
        mockMvc.perform(post("/admin/category/delete/NONE").session(admin))
                .andExpect(flash().attribute("errorKey", "admin.category.notFound"));
    }

    @Test
    void deleteDoesNotAcceptGet() throws Exception {
        mockMvc.perform(get("/admin/category/delete/OK").session(admin)).andExpect(status().isMethodNotAllowed());

        verify(categoryService, never()).delete(eq("OK"));
    }
}
