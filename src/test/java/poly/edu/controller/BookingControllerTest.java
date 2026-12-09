package poly.edu.controller;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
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

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

import poly.edu.dto.BookingForm;
import poly.edu.dto.CurrentAccount;
import poly.edu.entity.Enum.AccountRole;
import poly.edu.repository.BookingDetailRepository;
import poly.edu.repository.BookingRepository;
import poly.edu.repository.ConsultantRepository;
import poly.edu.repository.ConsultationCategoryRepository;
import poly.edu.repository.ConsultationPackageRepository;
import poly.edu.service.BookingService;
import poly.edu.service.BookingService.CreateResult;
import poly.edu.service.CartService;
import poly.edu.service.ConsultationService;
import poly.edu.support.TestCatalog;
import poly.edu.service.FileStorageService;

@TestPropertySource(properties = "app.upload-dir=target/test-uploads")
@WebMvcTest(BookingController.class)
@Import({ConsultationService.class, FileStorageService.class})
class BookingControllerTest {

    @Autowired
    private WebApplicationContext context;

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
    private BookingService bookingService;

    @MockitoBean
    private CartService cartService;

    @MockitoBean
    private BookingRepository bookingRepository;

    @BeforeEach
    void setUp() {
        TestCatalog.stub(categoryRepository, packageRepository, consultantRepository, bookingDetailRepository);
        when(bookingService.create(any(), anyString(), any(), any())).thenReturn(CreateResult.CREATED);
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .defaultRequest(get("/").sessionAttr(CurrentAccount.SESSION_KEY,
                        new CurrentAccount("sv01", "Nguyễn Văn An", AccountRole.STUDENT)))
                .build();
    }

    private static String futureDate() {
        return LocalDate.now().plusDays(7).toString();
    }

    private static MockHttpServletRequestBuilder validBooking(MockHttpServletRequestBuilder request) {
        return request
                .param("fullName", "Nguyễn Văn A")
                .param("email", "a@example.com")
                .param("phone", "0912345678")
                .param("consultationPackageId", "2")
                .param("consultantId", "2")
                .param("preferredDate", futureDate())
                .param("preferredTime", "08:00 - 10:00");
    }

    private static MockMultipartHttpServletRequestBuilder validBooking(MockMultipartHttpServletRequestBuilder request) {
        return request
                .param("fullName", "Nguyễn Văn A")
                .param("email", "a@example.com")
                .param("phone", "0912345678")
                .param("consultationPackageId", "2")
                .param("consultantId", "2")
                .param("preferredDate", futureDate())
                .param("preferredTime", "08:00 - 10:00");
    }

    @Test
    void formPreselectsPackageFromQuery() throws Exception {
        mockMvc.perform(get("/booking/form").param("packageId", "2"))
                .andExpect(status().isOk())
                .andExpect(view().name("booking/form"))
                .andExpect(content().string(containsString("Đặt lịch tư vấn")));
    }

    @Test
    void saveStoresBookingAndRedirectsToList() throws Exception {
        mockMvc.perform(validBooking(post("/booking/save")).param("note", "Ghi chú"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/booking/list"))
                .andExpect(flash().attribute("messageKey", "booking.save.success"));

        ArgumentCaptor<BookingForm> form = ArgumentCaptor.forClass(BookingForm.class);
        verify(bookingService).create(form.capture(), eq("sv01"), isNull(), isNull());
        assertEquals("Ghi chú", form.getValue().getNote());
        assertEquals(2, form.getValue().getConsultationPackageId());
        assertEquals(2, form.getValue().getConsultantId());
    }

    @Test
    void saveRejectsPackageAlreadyBookedByAccount() throws Exception {
        when(cartService.hasBooked("sv01", 2)).thenReturn(true);

        mockMvc.perform(validBooking(post("/booking/save")))
                .andExpect(status().isOk())
                .andExpect(view().name("booking/form"))
                .andExpect(content().string(containsString("Bạn đã đăng ký gói tư vấn này")));

        verify(bookingService, never()).create(any(), anyString(), any(), any());
    }

    @Test
    void saveShowsErrorWhenServiceReportsAlreadyBooked() throws Exception {
        when(bookingService.create(any(), anyString(), any(), any())).thenReturn(CreateResult.ALREADY_BOOKED);

        mockMvc.perform(validBooking(post("/booking/save")))
                .andExpect(view().name("booking/form"))
                .andExpect(content().string(containsString("Bạn đã đăng ký gói tư vấn này")));
    }

    @Test
    void saveShowsErrorWhenServiceReportsUnavailableConsultant() throws Exception {
        when(bookingService.create(any(), anyString(), any(), any())).thenReturn(CreateResult.CONSULTANT_UNAVAILABLE);

        mockMvc.perform(validBooking(post("/booking/save")))
                .andExpect(view().name("booking/form"))
                .andExpect(content().string(containsString("Chuyên viên không khả dụng")));
    }

    @Test
    void invalidEmailBlocksSave() throws Exception {
        mockMvc.perform(validBooking(post("/booking/save")).param("email", "sai-email"))
                .andExpect(view().name("booking/form"))
                .andExpect(content().string(containsString("Email không đúng định dạng")));

        verify(bookingService, never()).create(any(), anyString(), any(), any());
    }

    @Test
    void saveStoresAttachmentWithGeneratedName() throws Exception {
        MockMultipartFile attachment = new MockMultipartFile(
                "attachment", "cv.pdf", "application/pdf", "noi-dung".getBytes());

        mockMvc.perform(validBooking(multipart("/booking/save").file(attachment)))
                .andExpect(redirectedUrl("/booking/list"));

        ArgumentCaptor<String> stored = ArgumentCaptor.forClass(String.class);
        verify(bookingService).create(any(), eq("sv01"), stored.capture(), eq("cv.pdf"));
        assertTrue(stored.getValue().endsWith(".pdf"));

        try (Stream<Path> files = Files.list(Path.of("target/test-uploads"))) {
            assertTrue(files.anyMatch(p -> p.getFileName().toString().endsWith(".pdf")));
        }
    }

    @Test
    void emptySubmitShowsFieldErrors() throws Exception {
        mockMvc.perform(post("/booking/save"))
                .andExpect(status().isOk())
                .andExpect(view().name("booking/form"))
                .andExpect(content().string(containsString("Họ tên không được để trống")))
                .andExpect(content().string(containsString("Email không được để trống")))
                .andExpect(content().string(containsString("Vui lòng kiểm tra lại thông tin bên dưới.")));
    }

    @Test
    void invalidInputKeepsEnteredValues() throws Exception {
        mockMvc.perform(post("/booking/save")
                        .param("fullName", "Nguyễn Văn C")
                        .param("email", "sai-email")
                        .param("phone", "123")
                        .param("consultationPackageId", "2")
                        .param("consultantId", "2")
                        .param("preferredDate", futureDate())
                        .param("preferredTime", "08:00 - 10:00"))
                .andExpect(status().isOk())
                .andExpect(view().name("booking/form"))
                .andExpect(content().string(containsString("Email không đúng định dạng")))
                .andExpect(content().string(containsString("Số điện thoại phải gồm 10-11 chữ số")))
                .andExpect(content().string(containsString("value=\"Nguyễn Văn C\"")));
    }

    @Test
    void pastDateIsRejected() throws Exception {
        mockMvc.perform(post("/booking/save")
                        .param("fullName", "Nguyễn Văn D")
                        .param("email", "d@example.com")
                        .param("phone", "0912345678")
                        .param("consultationPackageId", "2")
                        .param("consultantId", "2")
                        .param("preferredDate", LocalDate.now().minusDays(1).toString())
                        .param("preferredTime", "08:00 - 10:00"))
                .andExpect(view().name("booking/form"))
                .andExpect(content().string(containsString("Ngày mong muốn không được là ngày quá khứ")));
    }

    @Test
    void inactiveConsultantIsRejected() throws Exception {
        mockMvc.perform(post("/booking/save")
                        .param("fullName", "Nguyễn Văn E")
                        .param("email", "e@example.com")
                        .param("phone", "0912345678")
                        .param("consultationPackageId", "2")
                        .param("consultantId", "5")
                        .param("preferredDate", futureDate())
                        .param("preferredTime", "08:00 - 10:00"))
                .andExpect(view().name("booking/form"))
                .andExpect(content().string(containsString("Chuyên viên không khả dụng")));
    }

    @Test
    void noteOverLimitIsRejected() throws Exception {
        mockMvc.perform(validBooking(post("/booking/save")).param("note", "a".repeat(256)))
                .andExpect(view().name("booking/form"))
                .andExpect(content().string(containsString("Ghi chú tối đa 255 ký tự")));
    }

    @Test
    void unsupportedAttachmentIsRejected() throws Exception {
        MockMultipartFile attachment = new MockMultipartFile(
                "attachment", "malware.exe", "application/octet-stream", "noi-dung".getBytes());

        mockMvc.perform(validBooking(multipart("/booking/save").file(attachment)))
                .andExpect(view().name("booking/form"))
                .andExpect(content().string(containsString("Chỉ chấp nhận file pdf, jpg, jpeg, png, docx")));
    }
}
