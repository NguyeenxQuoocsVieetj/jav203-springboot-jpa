package poly.edu.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpSession;

import poly.edu.dto.CartUpdateForm;
import poly.edu.dto.CurrentAccount;
import poly.edu.entity.Account;
import poly.edu.entity.Booking;
import poly.edu.entity.ConsultationPackage;
import poly.edu.entity.Enum.AccountRole;
import poly.edu.entity.Enum.BookingStatus;
import poly.edu.repository.AccountRepository;
import poly.edu.repository.BookingRepository;
import poly.edu.repository.ConsultantRepository;
import poly.edu.repository.ConsultationPackageRepository;
import poly.edu.service.CartService.AddResult;
import poly.edu.service.CartService.CheckoutResult;
import poly.edu.support.TestCatalog;

@ExtendWith(MockitoExtension.class)
class CartServiceBookedPackageTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 9);
    private static final String USERNAME = "sv01";
    private static final String SLOT = "08:00 - 10:00";

    @Mock
    private ConsultationPackageRepository packageRepository;

    @Mock
    private ConsultationService consultationService;

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private ConsultantRepository consultantRepository;

    private CartService cartService;
    private MockHttpSession session;
    private final List<ConsultationPackage> packages = TestCatalog.packages();

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(TODAY.atStartOfDay(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault());
        cartService = new CartService(packageRepository, consultationService, clock, accountRepository,
                bookingRepository, consultantRepository);
        session = new MockHttpSession();
        lenient().when(packageRepository.findById(anyInt())).thenAnswer(inv -> packages.stream()
                .filter(p -> p.getId().equals(inv.getArgument(0))).findFirst());
        lenient().when(consultationService.isActiveConsultant(anyInt())).thenReturn(true);
        lenient().when(consultationService.findTimeSlots()).thenReturn(List.of(SLOT));
        lenient().when(consultantRepository.findById(anyInt())).thenAnswer(inv -> TestCatalog.consultants().stream()
                .filter(c -> c.getId().equals(inv.getArgument(0))).findFirst());
    }

    private void login() {
        session.setAttribute(CurrentAccount.SESSION_KEY, new CurrentAccount(USERNAME, "Sinh viên", AccountRole.STUDENT));
    }

    private void booked(Integer packageId, boolean value) {
        when(bookingRepository.existsByAccount_UsernameAndStatusNotAndDetails_ConsultationPackage_Id(
                USERNAME, BookingStatus.CANCELLED, packageId)).thenReturn(value);
    }

    @Test
    void loggedInStudentCannotAddPackageAlreadyBooked() {
        login();
        booked(2, true);

        assertEquals(AddResult.ALREADY_BOOKED, cartService.add(session, 2));
        assertEquals(0, cartService.count(session));
    }

    @Test
    void loggedInStudentCanAddPackageNotBookedYet() {
        login();
        booked(2, false);

        assertEquals(AddResult.ADDED, cartService.add(session, 2));
    }

    @Test
    void guestAddIsNotCheckedAgainstBookings() {
        assertEquals(AddResult.ADDED, cartService.add(session, 2));
        verify(bookingRepository, never())
                .existsByAccount_UsernameAndStatusNotAndDetails_ConsultationPackage_Id(any(), any(), any());
    }

    @Test
    void checkoutRejectsPackageAlreadyBookedAndKeepsCart() {
        cartService.add(session, 2);
        cartService.update(session, new CartUpdateForm(2, 2, TODAY.plusDays(1), SLOT));
        when(accountRepository.findById(USERNAME)).thenReturn(Optional.of(
                Account.builder().username(USERNAME).active(true).role(AccountRole.STUDENT).build()));
        booked(2, true);

        assertEquals(CheckoutResult.ALREADY_BOOKED, cartService.checkout(session, USERNAME));
        verify(bookingRepository, never()).save(any(Booking.class));
        assertEquals(1, cartService.count(session));
    }

    @Test
    void hasBookedIgnoresMissingUser() {
        assertFalse(cartService.hasBooked(null, 2));
        booked(2, true);
        assertTrue(cartService.hasBooked(USERNAME, 2));
    }
}
