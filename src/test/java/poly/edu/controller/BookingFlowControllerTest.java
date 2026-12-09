package poly.edu.controller;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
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

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import poly.edu.dto.CurrentAccount;
import poly.edu.entity.Enum.AccountRole;
import poly.edu.entity.Enum.BookingStatus;
import poly.edu.service.BookingService;
import poly.edu.service.BookingService.BookingItemView;
import poly.edu.service.BookingService.BookingList;
import poly.edu.service.BookingService.BookingLookup;
import poly.edu.service.BookingService.BookingView;
import poly.edu.service.BookingService.CancelResult;
import poly.edu.service.BookingService.LookupOutcome;
import poly.edu.service.BookingService.PackageHistoryView;
import poly.edu.service.CartService;
import poly.edu.service.CartService.CheckoutResult;
import poly.edu.service.ConsultationService;
import poly.edu.service.FileStorageService;

@WebMvcTest(BookingController.class)
class BookingFlowControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BookingService bookingService;

    @MockitoBean
    private CartService cartService;

    @MockitoBean
    private ConsultationService consultationService;

    @MockitoBean
    private FileStorageService fileStorageService;

    private MockHttpSession studentSession;

    private final CurrentAccount student = new CurrentAccount("sv01", "Nguyễn Văn An", AccountRole.STUDENT);
    private final CurrentAccount admin = new CurrentAccount("admin", "Quản trị", AccountRole.ADMIN);

    @BeforeEach
    void setUp() {
        studentSession = session(student);
    }

    private static MockHttpSession session(CurrentAccount account) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(CurrentAccount.SESSION_KEY, account);
        return session;
    }

    private static BookingView sampleView(Long id, BookingStatus status, boolean canCancel) {
        BookingItemView item = new BookingItemView(2, "Định hướng nghề IT", 3, "Chuyên viên A", 500000.0,
                LocalDate.of(2026, 12, 20), "08:00 - 10:00", false);
        return new BookingView(id, "sv01", "Nguyễn Văn An", LocalDate.of(2026, 12, 1), status, "Ghi chú đặt lịch",
                500000.0, List.of(item), canCancel);
    }

    @Test
    void checkoutSuccessClearsCartAndRedirectsToList() throws Exception {
        when(cartService.checkout(any(), eq("sv01"))).thenReturn(CheckoutResult.COMPLETED);

        mockMvc.perform(post("/booking/checkout").session(studentSession))
                .andExpect(redirectedUrl("/booking/list"))
                .andExpect(flash().attribute("messageKey", "booking.save.success"));

        verify(cartService).clear(any());
    }

    @Test
    void checkoutFailureKeepsCartAndReturnsToCart() throws Exception {
        when(cartService.checkout(any(), anyString())).thenReturn(CheckoutResult.ALREADY_BOOKED);

        mockMvc.perform(post("/booking/checkout").session(studentSession))
                .andExpect(redirectedUrl("/cart/index"))
                .andExpect(flash().attribute("errorKey", "cart.checkout.alreadyBooked"));

        verify(cartService, never()).clear(any());
    }

    @Test
    void checkoutWithEmptyCartIsRejected() throws Exception {
        when(cartService.checkout(any(), anyString())).thenReturn(CheckoutResult.EMPTY_CART);

        mockMvc.perform(post("/booking/checkout").session(studentSession))
                .andExpect(redirectedUrl("/cart/index"))
                .andExpect(flash().attribute("errorKey", "cart.checkout.empty"));
    }

    @Test
    void guestCheckoutIsRedirectedToLogin() throws Exception {
        mockMvc.perform(post("/booking/checkout")).andExpect(redirectedUrl("/auth/login"));

        verify(cartService, never()).checkout(any(), anyString());
    }

    @Test
    void adminAndConsultantCannotCheckout() throws Exception {
        mockMvc.perform(post("/booking/checkout").session(session(admin)))
                .andExpect(redirectedUrl("/auth/access-denied"));
        mockMvc.perform(post("/booking/checkout")
                        .session(session(new CurrentAccount("tv01", "Tư vấn", AccountRole.CONSULTANT))))
                .andExpect(redirectedUrl("/auth/access-denied"));

        verify(cartService, never()).checkout(any(), anyString());
    }

    @Test
    void cartCheckoutUrlNoLongerExists() throws Exception {
        mockMvc.perform(post("/cart/checkout").session(studentSession)).andExpect(status().isNotFound());
    }

    @Test
    void listShowsBookingsOfCurrentAccount() throws Exception {
        when(bookingService.findVisibleBookings(any(CurrentAccount.class)))
                .thenReturn(new BookingList(List.of(sampleView(7L, BookingStatus.NEW, true)), false));

        mockMvc.perform(get("/booking/list").session(studentSession))
                .andExpect(status().isOk())
                .andExpect(view().name("booking/list"))
                .andExpect(content().string(containsString("Định hướng nghề IT")))
                .andExpect(content().string(containsString("/booking/detail/7")))
                .andExpect(content().string(containsString("/booking/cancel/7")));
    }

    @Test
    void listHidesCancelButtonWhenNotAllowed() throws Exception {
        when(bookingService.findVisibleBookings(any(CurrentAccount.class)))
                .thenReturn(new BookingList(List.of(sampleView(8L, BookingStatus.DONE, false)), false));

        mockMvc.perform(get("/booking/list").session(studentSession))
                .andExpect(content().string(containsString("/booking/detail/8")))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("/booking/cancel/8"))));
    }

    @Test
    void unlinkedConsultantSeesEmptyListWithNotice() throws Exception {
        when(bookingService.findVisibleBookings(any(CurrentAccount.class)))
                .thenReturn(new BookingList(List.of(), true));

        mockMvc.perform(get("/booking/list")
                        .session(session(new CurrentAccount("tv01", "Tư vấn", AccountRole.CONSULTANT))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("chưa liên kết với chuyên viên nào")));
    }

    @Test
    void guestListIsRedirectedToLogin() throws Exception {
        mockMvc.perform(get("/booking/list")).andExpect(redirectedUrl("/auth/login"));
    }

    @Test
    void detailShowsItemsForVisibleBooking() throws Exception {
        when(bookingService.findDetail(eq(7L), any(CurrentAccount.class)))
                .thenReturn(new BookingLookup(LookupOutcome.FOUND, sampleView(7L, BookingStatus.NEW, true)));

        mockMvc.perform(get("/booking/detail/7").session(studentSession))
                .andExpect(status().isOk())
                .andExpect(view().name("booking/detail"))
                .andExpect(content().string(containsString("Chuyên viên A")))
                .andExpect(content().string(containsString("Ghi chú đặt lịch")));
    }

    @Test
    void detailOfSomeoneElsesBookingGoesToAccessDenied() throws Exception {
        when(bookingService.findDetail(eq(9L), any(CurrentAccount.class)))
                .thenReturn(new BookingLookup(LookupOutcome.FORBIDDEN, null));

        mockMvc.perform(get("/booking/detail/9").session(studentSession))
                .andExpect(redirectedUrl("/auth/access-denied"));
    }

    @Test
    void detailOfMissingBookingReturnsToList() throws Exception {
        when(bookingService.findDetail(eq(99L), any(CurrentAccount.class)))
                .thenReturn(new BookingLookup(LookupOutcome.NOT_FOUND, null));

        mockMvc.perform(get("/booking/detail/99").session(studentSession))
                .andExpect(redirectedUrl("/booking/list"))
                .andExpect(flash().attribute("errorKey", "booking.detail.notFound"));
    }

    @Test
    void cancelSucceedsForOwner() throws Exception {
        when(bookingService.cancel(eq(7L), any(CurrentAccount.class))).thenReturn(CancelResult.CANCELLED);

        mockMvc.perform(post("/booking/cancel/7").session(studentSession))
                .andExpect(redirectedUrl("/booking/list"))
                .andExpect(flash().attribute("messageKey", "booking.cancel.success"));
    }

    @Test
    void cancelOfDoneBookingShowsError() throws Exception {
        when(bookingService.cancel(eq(7L), any(CurrentAccount.class))).thenReturn(CancelResult.ALREADY_DONE);

        mockMvc.perform(post("/booking/cancel/7").session(studentSession))
                .andExpect(redirectedUrl("/booking/list"))
                .andExpect(flash().attribute("errorKey", "booking.cancel.done"));
    }

    @Test
    void cancelOfSomeoneElsesBookingGoesToAccessDenied() throws Exception {
        when(bookingService.cancel(eq(9L), any(CurrentAccount.class))).thenReturn(CancelResult.FORBIDDEN);

        mockMvc.perform(post("/booking/cancel/9").session(studentSession))
                .andExpect(redirectedUrl("/auth/access-denied"));
    }

    @Test
    void cancelUsesPostOnly() throws Exception {
        mockMvc.perform(get("/booking/cancel/7").session(studentSession)).andExpect(status().isMethodNotAllowed());

        verify(bookingService, never()).cancel(anyLong(), any());
    }

    @Test
    void myPackagesListsHistoryOfCurrentUser() throws Exception {
        when(bookingService.findBookedPackages("sv01")).thenReturn(List.of(
                new PackageHistoryView(7L, 2, "Định hướng nghề IT", "Chuyên viên A", 500000.0,
                        LocalDate.of(2026, 12, 20), "08:00 - 10:00", BookingStatus.CANCELLED)));

        mockMvc.perform(get("/booking/my-packages").session(studentSession))
                .andExpect(status().isOk())
                .andExpect(view().name("booking/my-packages"))
                .andExpect(content().string(containsString("Định hướng nghề IT")))
                .andExpect(content().string(containsString("Đã hủy")));
    }

    @Test
    void myPackagesIsEmptyForNewUser() throws Exception {
        when(bookingService.findBookedPackages("sv01")).thenReturn(List.of());

        mockMvc.perform(get("/booking/my-packages").session(studentSession))
                .andExpect(content().string(containsString("Bạn chưa đặt gói tư vấn nào.")));
    }
}
