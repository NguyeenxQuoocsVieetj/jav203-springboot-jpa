package poly.edu.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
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

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import poly.edu.dto.CurrentAccount;
import poly.edu.entity.Enum.AccountRole;
import poly.edu.entity.Enum.BookingStatus;
import poly.edu.service.AdminBookingService;
import poly.edu.service.AdminBookingService.BookingRow;
import poly.edu.service.AdminBookingService.StatusResult;
import poly.edu.service.BookingService;
import poly.edu.service.BookingService.BookingItemView;
import poly.edu.service.BookingService.BookingLookup;
import poly.edu.service.BookingService.BookingView;
import poly.edu.service.BookingService.LookupOutcome;
import poly.edu.service.ConsultationService;

@WebMvcTest(AdminBookingController.class)
class AdminBookingControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AdminBookingService adminBookingService;

    @MockitoBean
    private BookingService bookingService;

    @MockitoBean
    private ConsultationService consultationService;

    private MockHttpSession admin;

    @BeforeEach
    void setUp() {
        admin = session(AccountRole.ADMIN);
        when(consultationService.findConsultantNames()).thenReturn(Map.of(3, "Lê Thu Hà"));
    }

    private static MockHttpSession session(AccountRole role) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(CurrentAccount.SESSION_KEY, new CurrentAccount("u", "Người dùng", role));
        return session;
    }

    private static BookingView bookingView(BookingStatus status) {
        BookingItemView item = new BookingItemView(2, "Định hướng nghề IT", 3, "Lê Thu Hà", 500000.0,
                LocalDate.of(2026, 12, 20), "08:00 - 10:00", false);
        return new BookingView(7L, "sv01", "Nguyễn Văn An", LocalDate.of(2026, 12, 1), status, null, 500000.0,
                List.of(item), false);
    }

    @Test
    void indexPassesEveryFilterAndKeepsThemInPagingLinks() throws Exception {
        when(adminBookingService.search(any(), any(), any(), any(), anyInt())).thenReturn(new PageImpl<>(List.of(
                new BookingRow(7L, "sv01", "Nguyễn Văn An", LocalDate.of(2026, 12, 1), BookingStatus.NEW, 500000.0,
                        "Định hướng nghề IT")), PageRequest.of(1, 10), 25));

        mockMvc.perform(get("/admin/booking/index").session(admin)
                        .param("status", "NEW").param("fromDate", "2026-12-01").param("toDate", "2026-12-31")
                        .param("consultantId", "3").param("page", "2"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/booking/index"))
                .andExpect(content().string(containsString("Nguyễn Văn An (sv01)")))
                .andExpect(content().string(containsString("/admin/booking/detail/7")))
                .andExpect(content().string(containsString("Tổng 25 lịch · Trang 2/3")))
                .andExpect(content().string(containsString("status=NEW")))
                .andExpect(content().string(containsString("consultantId=3")))
                .andExpect(content().string(containsString("fromDate=2026-12-01")));

        verify(adminBookingService).search(BookingStatus.NEW, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31),
                3, 2);
    }

    @Test
    void indexWithoutFiltersListsEverything() throws Exception {
        when(adminBookingService.search(any(), any(), any(), any(), anyInt()))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));

        mockMvc.perform(get("/admin/booking/list").session(admin))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Chưa có lịch đặt nào.")));

        verify(adminBookingService).search(null, null, null, null, 1);
    }

    @Test
    void nonAdminsAreBlocked() throws Exception {
        for (AccountRole role : new AccountRole[]{AccountRole.STUDENT, AccountRole.CONSULTANT}) {
            mockMvc.perform(get("/admin/booking/index").session(session(role)))
                    .andExpect(redirectedUrl("/auth/access-denied"));
            mockMvc.perform(post("/admin/booking/status/7").session(session(role)).param("status", "CONFIRMED"))
                    .andExpect(redirectedUrl("/auth/access-denied"));
        }
        mockMvc.perform(get("/admin/booking/detail/7")).andExpect(redirectedUrl("/auth/login"));

        verify(adminBookingService, never()).updateStatus(any(), any());
    }

    @Test
    void detailOffersOnlyAllowedNextStatuses() throws Exception {
        when(bookingService.findDetail(eq(7L), any(CurrentAccount.class)))
                .thenReturn(new BookingLookup(LookupOutcome.FOUND, bookingView(BookingStatus.NEW)));

        mockMvc.perform(get("/admin/booking/detail/7").session(admin))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/booking/detail"))
                .andExpect(content().string(containsString("Lê Thu Hà")))
                .andExpect(content().string(containsString("value=\"CONFIRMED\"")))
                .andExpect(content().string(containsString("value=\"CANCELLED\"")))
                .andExpect(content().string(not(containsString("value=\"DONE\""))))
                .andExpect(content().string(not(containsString("value=\"NEW\""))));
    }

    @Test
    void detailOfFinalBookingHasNoStatusButtons() throws Exception {
        when(bookingService.findDetail(eq(7L), any(CurrentAccount.class)))
                .thenReturn(new BookingLookup(LookupOutcome.FOUND, bookingView(BookingStatus.DONE)));

        mockMvc.perform(get("/admin/booking/detail/7").session(admin))
                .andExpect(content().string(containsString("Lịch đang ở trạng thái cuối nên không thể đổi.")))
                .andExpect(content().string(not(containsString("/admin/booking/status/7"))));
    }

    @Test
    void detailOfMissingBookingReturnsToIndex() throws Exception {
        when(bookingService.findDetail(eq(99L), any(CurrentAccount.class)))
                .thenReturn(new BookingLookup(LookupOutcome.NOT_FOUND, null));

        mockMvc.perform(get("/admin/booking/detail/99").session(admin))
                .andExpect(redirectedUrl("/admin/booking/index"))
                .andExpect(flash().attribute("errorKey", "booking.detail.notFound"));
    }

    @Test
    void statusUpdateReportsEachOutcome() throws Exception {
        when(adminBookingService.updateStatus(7L, BookingStatus.CONFIRMED)).thenReturn(StatusResult.UPDATED);
        when(adminBookingService.updateStatus(7L, BookingStatus.DONE)).thenReturn(StatusResult.INVALID_TRANSITION);
        when(adminBookingService.updateStatus(99L, BookingStatus.CONFIRMED)).thenReturn(StatusResult.NOT_FOUND);

        mockMvc.perform(post("/admin/booking/status/7").session(admin).param("status", "CONFIRMED"))
                .andExpect(redirectedUrl("/admin/booking/detail/7"))
                .andExpect(flash().attribute("messageKey", "admin.booking.status.success"));
        mockMvc.perform(post("/admin/booking/status/7").session(admin).param("status", "DONE"))
                .andExpect(redirectedUrl("/admin/booking/detail/7"))
                .andExpect(flash().attribute("errorKey", "admin.booking.status.invalid"));
        mockMvc.perform(post("/admin/booking/status/99").session(admin).param("status", "CONFIRMED"))
                .andExpect(redirectedUrl("/admin/booking/index"))
                .andExpect(flash().attribute("errorKey", "booking.detail.notFound"));
    }

    @Test
    void statusUpdateRejectsUnknownStatusValueAndGet() throws Exception {
        mockMvc.perform(post("/admin/booking/status/7").session(admin).param("status", "HACKED"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/admin/booking/status/7").session(admin)).andExpect(status().isMethodNotAllowed());

        verify(adminBookingService, never()).updateStatus(any(), any());
    }
}
