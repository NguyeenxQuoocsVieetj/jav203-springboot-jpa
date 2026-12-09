package poly.edu.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import poly.edu.repository.BookingDetailRepository;
import poly.edu.repository.BookingRepository;
import poly.edu.repository.ConsultantRepository;
import poly.edu.repository.ConsultationCategoryRepository;
import poly.edu.repository.ConsultationPackageRepository;
import poly.edu.service.ConsultationService;
import poly.edu.support.TestCatalog;

@WebMvcTest(SystemController.class)
@Import(ConsultationService.class)
class SystemControllerTest {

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
        when(bookingRepository.count()).thenReturn(17L);
    }

    @Test
    void statusReturnsJsonWithCounts() throws Exception {
        mockMvc.perform(get("/system/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.totalPackages").value(6))
                .andExpect(jsonPath("$.totalBookings").value(17));
    }
}
