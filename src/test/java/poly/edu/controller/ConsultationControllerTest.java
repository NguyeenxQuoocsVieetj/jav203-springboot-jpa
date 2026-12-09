package poly.edu.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import poly.edu.entity.ConsultationPackage;
import poly.edu.repository.BookingDetailRepository;
import poly.edu.repository.BookingRepository;
import poly.edu.repository.ConsultantRepository;
import poly.edu.repository.ConsultationCategoryRepository;
import poly.edu.repository.ConsultationPackageRepository;
import poly.edu.service.ConsultationService;
import poly.edu.support.TestCatalog;

@WebMvcTest(ConsultationController.class)
@Import(ConsultationService.class)
class ConsultationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ConsultationCategoryRepository categoryRepository;

    @MockitoBean
    private ConsultationPackageRepository packageRepository;

    @MockitoBean
    private ConsultantRepository consultantRepository;

    @MockitoBean
    private BookingDetailRepository bookingDetailRepository;

    @MockitoBean
    private BookingRepository bookingRepository;

    @BeforeEach
    void setUp() {
        TestCatalog.stub(categoryRepository, packageRepository, consultantRepository, bookingDetailRepository);
    }

    @Test
    void listShowsOnlyActivePackages() throws Exception {
        mockMvc.perform(get("/consultation/list"))
                .andExpect(status().isOk())
                .andExpect(view().name("consultation/list"))
                .andExpect(content().string(containsString("Định hướng nghề IT")))
                .andExpect(content().string(not(containsString("Gói cũ đã ngừng"))));
    }

    @Test
    void detailShowsPackageAndRelatedPackages() throws Exception {
        mockMvc.perform(get("/consultation/detail/2"))
                .andExpect(status().isOk())
                .andExpect(view().name("consultation/detail"))
                .andExpect(content().string(containsString("Định hướng nghề IT")))
                .andExpect(content().string(containsString("Định hướng du học")));
    }

    @Test
    void detailReturnsNotFoundForUnknownPackage() throws Exception {
        mockMvc.perform(get("/consultation/detail/999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void detailReturnsNotFoundForInactivePackage() throws Exception {
        mockMvc.perform(get("/consultation/detail/7"))
                .andExpect(status().isNotFound());
    }

    @Test
    void searchFiltersByKeyword() throws Exception {
        mockMvc.perform(get("/consultation/search").param("keyword", "cv"))
                .andExpect(status().isOk())
                .andExpect(view().name("consultation/list"))
                .andExpect(content().string(containsString("Chuẩn bị CV và phỏng vấn")))
                .andExpect(content().string(not(containsString("Định hướng nghề IT"))));
    }

    @Test
    void categoryFiltersByCategoryId() throws Exception {
        mockMvc.perform(get("/consultation/category/SKILL"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Xây dựng thương hiệu cá nhân")))
                .andExpect(content().string(not(containsString("Định hướng nghề IT"))));
    }

    @Test
    void priceFilterUsesInclusiveRange() throws Exception {
        mockMvc.perform(get("/consultation/search-price").param("min", "300000").param("max", "400000"))
                .andExpect(status().isOk())
                .andExpect(view().name("consultation/list"))
                .andExpect(content().string(containsString("Tư vấn chọn ngành học")))
                .andExpect(content().string(containsString("Chuẩn bị CV và phỏng vấn")))
                .andExpect(content().string(not(containsString("Định hướng du học"))));
    }

    @Test
    void priceFilterAcceptsMissingBound() throws Exception {
        mockMvc.perform(get("/consultation/search-price").param("min", "700000"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Định hướng du học")))
                .andExpect(content().string(not(containsString("Tư vấn chọn ngành học"))));
    }

    @Test
    void emptyResultShowsMessage() throws Exception {
        mockMvc.perform(get("/consultation/search").param("keyword", "không-tồn-tại"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Không tìm thấy gói tư vấn phù hợp.")));
    }

    @Test
    void listShowsSixPerPageWithNavigationAndKeepsConditions() throws Exception {
        TestCatalog.stub(categoryRepository, packageRepository, consultantRepository, bookingDetailRepository,
                manyPackages(13));

        mockMvc.perform(get("/consultation/list")
                        .param("keyword", "goi")
                        .param("sort", "price-desc")
                        .param("page", "2"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Tổng 13 gói · Trang 2/3")))
                .andExpect(content().string(containsString("/consultation/list?keyword=goi&amp;sort=price-desc&amp;page=1")))
                .andExpect(content().string(containsString("/consultation/list?keyword=goi&amp;sort=price-desc&amp;page=3")))
                .andExpect(content().string(containsString("Goi so 07")))
                .andExpect(content().string(containsString("Goi so 02")))
                .andExpect(content().string(not(containsString("Goi so 13"))))
                .andExpect(content().string(not(containsString("Goi so 01"))));
    }

    @Test
    void pageBeyondLastIsClampedToLastPage() throws Exception {
        TestCatalog.stub(categoryRepository, packageRepository, consultantRepository, bookingDetailRepository,
                manyPackages(13));

        mockMvc.perform(get("/consultation/list").param("page", "99"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Trang 3/3")))
                .andExpect(content().string(containsString("Goi so 13")));
    }

    @Test
    void categoryLinksKeepKeywordAndSort() throws Exception {
        mockMvc.perform(get("/consultation/list").param("keyword", "định").param("sort", "name-asc"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("sort=name-asc&amp;categoryId=CAREER")));
    }

    @Test
    void sortByPriceDescendingPutsMostExpensiveFirst() throws Exception {
        String html = mockMvc.perform(get("/consultation/list").param("sort", "price-desc"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertTrue(
                html.indexOf("Định hướng du học") < html.indexOf("Tư vấn chọn ngành học"));
    }

    @Test
    void blankKeywordShowsAllActivePackages() throws Exception {
        mockMvc.perform(get("/consultation/search").param("keyword", "   "))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Tất cả gói tư vấn")))
                .andExpect(content().string(containsString("Tổng 6 gói · Trang 1/1")));
    }

    private static List<ConsultationPackage> manyPackages(int count) {
        List<ConsultationPackage> list = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            list.add(TestCatalog.pkg(i, String.format("Goi so %02d", i), "STUDY", 100000.0 * i, 60, 1, true));
        }
        return list;
    }
}
