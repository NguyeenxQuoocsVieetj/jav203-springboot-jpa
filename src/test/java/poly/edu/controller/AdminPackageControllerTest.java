package poly.edu.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

import poly.edu.dto.CurrentAccount;
import poly.edu.dto.PackageForm;
import poly.edu.entity.Consultant;
import poly.edu.entity.ConsultationCategory;
import poly.edu.entity.ConsultationPackage;
import poly.edu.entity.Enum.AccountRole;
import poly.edu.service.ConsultationService;
import poly.edu.service.ImageStorageService;
import poly.edu.service.PackageAdminService;
import poly.edu.service.PackageAdminService.DeleteResult;
import poly.edu.service.PackageAdminService.SaveResult;

@WebMvcTest(AdminPackageController.class)
@TestPropertySource(properties = "app.image-dir=target/test-media-images")
class AdminPackageControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PackageAdminService packageService;

    @MockitoBean
    private ImageStorageService imageStorageService;

    @MockitoBean
    private ConsultationService consultationService;

    private MockHttpSession admin;

    @BeforeAll
    static void createMediaFile() throws IOException {
        Path dir = Path.of("target/test-media-images");
        Files.createDirectories(dir);
        Files.writeString(dir.resolve("demo.png"), "png-bytes");
    }

    @BeforeEach
    void setUp() {
        admin = session(AccountRole.ADMIN);
        when(packageService.normalizeSort(any())).thenReturn("id-asc");
        when(packageService.categories()).thenReturn(List.of(new ConsultationCategory("STUDY", "Tư vấn học tập")));
        when(packageService.categoryNames()).thenReturn(Map.of("STUDY", "Tư vấn học tập"));
        when(packageService.consultants()).thenReturn(List.of(
                Consultant.builder().id(2).fullName("Trần Quốc Huy").active(true).build()));
    }

    private static MockHttpSession session(AccountRole role) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(CurrentAccount.SESSION_KEY, new CurrentAccount("u", "Người dùng", role));
        return session;
    }

    private static ConsultationPackage pkg(int id) {
        return ConsultationPackage.builder().id(id).name("Định hướng nghề IT").categoryId("STUDY").price(500000.0)
                .duration(90).active(true).build();
    }

    private static MockMultipartHttpServletRequestBuilder validForm(String url, String... overrides) {
        Map<String, String> values = new java.util.LinkedHashMap<>();
        values.put("name", "Gói mới");
        values.put("categoryId", "STUDY");
        values.put("price", "450000");
        values.put("duration", "60");
        values.put("description", "Mô tả");
        values.put("active", "true");
        for (int i = 0; i < overrides.length; i += 2) {
            values.put(overrides[i], overrides[i + 1]);
        }
        MockMultipartHttpServletRequestBuilder request = multipart(url);
        values.forEach(request::param);
        return request;
    }

    @Test
    void indexAndPageShareTheSameListing() throws Exception {
        when(packageService.search(any(), any(), any(), anyInt()))
                .thenReturn(new PageImpl<>(List.of(pkg(1), pkg(2)), PageRequest.of(1, 6), 14));

        for (String url : new String[]{"/admin/package/index", "/admin/package/page"}) {
            mockMvc.perform(get(url).session(admin).param("page", "2").param("keyword", "it")
                            .param("categoryId", "STUDY").param("sort", "price-asc"))
                    .andExpect(status().isOk())
                    .andExpect(view().name("admin/package/index"))
                    .andExpect(content().string(containsString("Định hướng nghề IT")))
                    .andExpect(content().string(containsString("Tư vấn học tập")))
                    .andExpect(content().string(containsString("/admin/package/edit/1")))
                    .andExpect(content().string(containsString("/admin/package/delete/2")))
                    .andExpect(content().string(containsString("Tổng 14 gói · Trang 2/3")))
                    .andExpect(content().string(containsString("keyword=it")));
        }
        verify(packageService, org.mockito.Mockito.times(2)).search("it", "STUDY", "price-asc", 2);
    }

    @Test
    void emptyListingShowsMessage() throws Exception {
        when(packageService.search(any(), any(), any(), anyInt()))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 6), 0));

        mockMvc.perform(get("/admin/package/index").session(admin))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Không tìm thấy gói tư vấn phù hợp.")));
    }

    @Test
    void nonAdminsAreBlocked() throws Exception {
        for (AccountRole role : new AccountRole[]{AccountRole.STUDENT, AccountRole.CONSULTANT}) {
            mockMvc.perform(get("/admin/package/index").session(session(role)))
                    .andExpect(redirectedUrl("/auth/access-denied"));
            mockMvc.perform(post("/admin/package/delete/1").session(session(role)))
                    .andExpect(redirectedUrl("/auth/access-denied"));
        }
        mockMvc.perform(get("/admin/package/page")).andExpect(redirectedUrl("/auth/login"));

        verify(packageService, never()).search(any(), any(), any(), anyInt());
        verify(packageService, never()).delete(any());
    }

    @Test
    void createFormListsCategoriesFromDatabase() throws Exception {
        mockMvc.perform(get("/admin/package/create").session(admin))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/package/form"))
                .andExpect(content().string(containsString("Tư vấn học tập")))
                .andExpect(content().string(containsString("Trần Quốc Huy")))
                .andExpect(content().string(containsString("/admin/package/create")));
    }

    @Test
    void createWithValidDataSavesAndRedirects() throws Exception {
        when(packageService.create(any(PackageForm.class))).thenReturn(SaveResult.SAVED);

        mockMvc.perform(validForm("/admin/package/create").session(admin))
                .andExpect(redirectedUrl("/admin/package/index"))
                .andExpect(flash().attribute("messageKey", "admin.package.create.success"));

        ArgumentCaptor<PackageForm> form = ArgumentCaptor.forClass(PackageForm.class);
        verify(packageService).create(form.capture());
        assertEquals("STUDY", form.getValue().getCategoryId());
        assertEquals(450000.0, form.getValue().getPrice());
        assertEquals(60, form.getValue().getDuration());
    }

    @Test
    void createWithEmptyFormShowsEveryValidationError() throws Exception {
        mockMvc.perform(multipart("/admin/package/create").session(admin))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/package/form"))
                .andExpect(content().string(containsString("Tên gói không được để trống")))
                .andExpect(content().string(containsString("Vui lòng chọn loại tư vấn")))
                .andExpect(content().string(containsString("Giá không được để trống")))
                .andExpect(content().string(containsString("Thời lượng không được để trống")));

        verify(packageService, never()).create(any());
    }

    @Test
    void createRejectsNegativePriceZeroDurationAndLongText() throws Exception {
        mockMvc.perform(validForm("/admin/package/create", "price", "-5", "duration", "0",
                        "description", "a".repeat(501)).session(admin))
                .andExpect(view().name("admin/package/form"))
                .andExpect(content().string(containsString("Giá phải lớn hơn 0")))
                .andExpect(content().string(containsString("Thời lượng phải từ 1 phút trở lên")))
                .andExpect(content().string(containsString("Mô tả tối đa 500 ký tự")));

        verify(packageService, never()).create(any());
    }

    @Test
    void createRejectsNonNumericPrice() throws Exception {
        mockMvc.perform(validForm("/admin/package/create", "price", "abc").session(admin))
                .andExpect(view().name("admin/package/form"))
                .andExpect(content().string(containsString("Vui lòng nhập một số hợp lệ")));
    }

    @Test
    void createRejectsDisallowedImageBeforeSaving() throws Exception {
        MockMultipartFile image = new MockMultipartFile("image", "virus.exe", "application/octet-stream",
                "x".getBytes());
        when(imageStorageService.isAllowed(image)).thenReturn(false);

        mockMvc.perform(validForm("/admin/package/create").file(image).session(admin))
                .andExpect(view().name("admin/package/form"))
                .andExpect(content().string(containsString("Chỉ chấp nhận ảnh jpg, jpeg, png, gif, webp")));

        verify(packageService, never()).create(any());
    }

    @Test
    void createPassesUploadedImageToService() throws Exception {
        MockMultipartFile image = new MockMultipartFile("image", "a.png", "image/png", "x".getBytes());
        when(imageStorageService.isAllowed(any())).thenReturn(true);
        when(packageService.create(any(PackageForm.class))).thenReturn(SaveResult.SAVED);

        mockMvc.perform(validForm("/admin/package/create").file(image).session(admin))
                .andExpect(redirectedUrl("/admin/package/index"));

        ArgumentCaptor<PackageForm> form = ArgumentCaptor.forClass(PackageForm.class);
        verify(packageService).create(form.capture());
        assertEquals("a.png", form.getValue().getImage().getOriginalFilename());
    }

    @Test
    void createShowsFieldErrorWhenCategoryDisappeared() throws Exception {
        when(packageService.create(any(PackageForm.class))).thenReturn(SaveResult.CATEGORY_NOT_FOUND);

        mockMvc.perform(validForm("/admin/package/create").session(admin))
                .andExpect(view().name("admin/package/form"))
                .andExpect(content().string(containsString("Loại tư vấn không tồn tại")));
    }

    @Test
    void editFormShowsCurrentValuesAndImage() throws Exception {
        PackageForm form = new PackageForm();
        form.setId(5);
        form.setName("Định hướng mới");
        form.setCategoryId("STUDY");
        form.setPrice(300000.0);
        form.setDuration(60);
        form.setCurrentImage("/media/images/old.png");
        when(packageService.findForm(5)).thenReturn(Optional.of(form));

        mockMvc.perform(get("/admin/package/edit/5").session(admin))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"Định hướng mới\"")))
                .andExpect(content().string(containsString("/media/images/old.png")))
                .andExpect(content().string(containsString("/admin/package/update")));
    }

    @Test
    void editOfMissingPackageReturnsToIndex() throws Exception {
        when(packageService.findForm(99)).thenReturn(Optional.empty());

        mockMvc.perform(get("/admin/package/edit/99").session(admin))
                .andExpect(redirectedUrl("/admin/package/index"))
                .andExpect(flash().attribute("errorKey", "admin.package.notFound"));
    }

    @Test
    void updateHandlesSuccessAndMissingPackage() throws Exception {
        when(packageService.update(any(PackageForm.class))).thenReturn(SaveResult.SAVED);

        mockMvc.perform(validForm("/admin/package/update", "id", "5").session(admin))
                .andExpect(redirectedUrl("/admin/package/index"))
                .andExpect(flash().attribute("messageKey", "admin.package.update.success"));

        when(packageService.update(any(PackageForm.class))).thenReturn(SaveResult.NOT_FOUND);

        mockMvc.perform(validForm("/admin/package/update", "id", "99").session(admin))
                .andExpect(flash().attribute("errorKey", "admin.package.notFound"));
    }

    @Test
    void updateWithInvalidDataKeepsCurrentImageFromDatabase() throws Exception {
        when(packageService.findCurrentImage(5)).thenReturn(Optional.of("/media/images/old.png"));

        mockMvc.perform(validForm("/admin/package/update", "id", "5", "price", "0").session(admin))
                .andExpect(view().name("admin/package/form"))
                .andExpect(content().string(containsString("Giá phải lớn hơn 0")))
                .andExpect(content().string(containsString("/media/images/old.png")));

        verify(packageService, never()).update(any());
    }

    @Test
    void deleteReportsEachOutcome() throws Exception {
        when(packageService.delete(1)).thenReturn(DeleteResult.DELETED);
        when(packageService.delete(2)).thenReturn(DeleteResult.HAS_BOOKINGS);
        when(packageService.delete(3)).thenReturn(DeleteResult.NOT_FOUND);

        mockMvc.perform(post("/admin/package/delete/1").session(admin))
                .andExpect(redirectedUrl("/admin/package/index"))
                .andExpect(flash().attribute("messageKey", "admin.package.delete.success"));
        mockMvc.perform(post("/admin/package/delete/2").session(admin))
                .andExpect(flash().attribute("errorKey", "admin.package.delete.hasBookings"));
        mockMvc.perform(post("/admin/package/delete/3").session(admin))
                .andExpect(flash().attribute("errorKey", "admin.package.notFound"));
    }

    @Test
    void deleteDoesNotAcceptGet() throws Exception {
        mockMvc.perform(get("/admin/package/delete/1").session(admin)).andExpect(status().isMethodNotAllowed());

        verify(packageService, never()).delete(anyInt());
    }

    @Test
    void uploadedImagesAreServedToGuestsWithoutLogin() throws Exception {
        mockMvc.perform(get("/media/images/demo.png"))
                .andExpect(status().isOk())
                .andExpect(content().string("png-bytes"));
        mockMvc.perform(get("/media/images/missing.png")).andExpect(status().isNotFound());
    }

    @Test
    void listingDoesNotExposeUnknownSortValuesToTheService() throws Exception {
        when(packageService.search(any(), any(), anyString(), anyInt()))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 6), 0));
        when(packageService.search(any(), isNull(), isNull(), anyInt()))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 6), 0));

        mockMvc.perform(get("/admin/package/index").session(admin).param("sort", "x; DROP"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("DROP"))));
    }
}
