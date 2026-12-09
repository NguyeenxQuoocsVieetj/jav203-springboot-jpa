package poly.edu.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;

import poly.edu.dto.BookingForm;
import poly.edu.dto.CurrentAccount;
import poly.edu.entity.Account;
import poly.edu.entity.Booking;
import poly.edu.entity.BookingDetail;
import poly.edu.entity.Consultant;
import poly.edu.entity.ConsultationPackage;
import poly.edu.entity.Enum.AccountRole;
import poly.edu.entity.Enum.BookingStatus;
import poly.edu.repository.AccountRepository;
import poly.edu.repository.BookingDetailRepository;
import poly.edu.repository.BookingRepository;
import poly.edu.repository.ConsultantRepository;
import poly.edu.repository.ConsultationPackageRepository;
import poly.edu.service.BookingService.BookingList;
import poly.edu.service.BookingService.BookingLookup;
import poly.edu.service.BookingService.BookingView;
import poly.edu.service.BookingService.CancelResult;
import poly.edu.service.BookingService.CreateResult;
import poly.edu.service.BookingService.LookupOutcome;
import poly.edu.service.BookingService.PackageHistoryView;
import poly.edu.service.BookingService.Schedule;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private BookingDetailRepository bookingDetailRepository;

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private ConsultantRepository consultantRepository;

    @Mock
    private ConsultationPackageRepository packageRepository;

    @Mock
    private CartService cartService;

    @InjectMocks
    private BookingService bookingService;

    private final CurrentAccount student = new CurrentAccount("sv01", "Sinh viên 1", AccountRole.STUDENT);
    private final CurrentAccount otherStudent = new CurrentAccount("sv02", "Sinh viên 2", AccountRole.STUDENT);
    private final CurrentAccount admin = new CurrentAccount("admin", "Quản trị", AccountRole.ADMIN);

    private Booking own;
    private Booking other;

    @BeforeEach
    void setUp() {
        own = booking(1L, "sv01", BookingStatus.NEW);
        other = booking(2L, "sv02", BookingStatus.NEW);
    }

    private static Booking booking(Long id, String username, BookingStatus status) {
        Account account = Account.builder().username(username).fullname("Tên " + username).build();
        Booking booking = Booking.builder().id(id).account(account).bookingDate(LocalDate.of(2026, 12, 1))
                .status(status).build();
        ConsultationPackage pkg = ConsultationPackage.builder().id(2).name("Định hướng nghề IT").build();
        Consultant consultant = Consultant.builder().id(3).fullName("Chuyên viên A").build();
        booking.getDetails().add(BookingDetail.builder().booking(booking).consultationPackage(pkg)
                .consultant(consultant).price(500000.0).preferredDate(LocalDate.of(2026, 12, 20))
                .preferredTime("08:00 - 10:00").paid(false).build());
        return booking;
    }

    @Test
    void studentListsOnlyOwnBookings() {
        when(bookingRepository.findByAccount_Username(eq("sv01"), any(Sort.class))).thenReturn(List.of(own));

        List<BookingView> views = bookingService.findVisibleBookings(student).bookings();

        assertEquals(1, views.size());
        assertEquals("sv01", views.get(0).username());
        verify(bookingRepository, never()).findAll(any(Sort.class));
    }

    @Test
    void adminListsEveryBooking() {
        when(bookingRepository.findAll(any(Sort.class))).thenReturn(List.of(other, own));

        List<BookingView> views = bookingService.findVisibleBookings(admin).bookings();

        assertEquals(2, views.size());
        assertEquals(500000.0, views.get(0).total());
        assertEquals("Định hướng nghề IT", views.get(0).packageNames());
    }

    @Test
    void studentCannotSeeSomeoneElsesDetail() {
        when(bookingRepository.findById(2L)).thenReturn(Optional.of(other));

        BookingLookup lookup = bookingService.findDetail(2L, student);

        assertEquals(LookupOutcome.FORBIDDEN, lookup.outcome());
        assertNull(lookup.booking());
    }

    @Test
    void ownerAndAdminCanSeeDetail() {
        when(bookingRepository.findById(1L)).thenReturn(Optional.of(own));

        assertEquals(LookupOutcome.FOUND, bookingService.findDetail(1L, student).outcome());
        assertEquals(LookupOutcome.FOUND, bookingService.findDetail(1L, admin).outcome());
    }

    @Test
    void missingBookingIsNotFound() {
        when(bookingRepository.findById(99L)).thenReturn(Optional.empty());

        assertEquals(LookupOutcome.NOT_FOUND, bookingService.findDetail(99L, student).outcome());
        assertEquals(LookupOutcome.NOT_FOUND, bookingService.findDetail(null, student).outcome());
    }

    @Test
    void ownerCancelsNewBooking() {
        when(bookingRepository.findById(1L)).thenReturn(Optional.of(own));

        assertEquals(CancelResult.CANCELLED, bookingService.cancel(1L, student));
        assertEquals(BookingStatus.CANCELLED, own.getStatus());
        verify(bookingRepository).save(own);
    }

    @Test
    void adminCancelsAnyBooking() {
        other.setStatus(BookingStatus.CONFIRMED);
        when(bookingRepository.findById(2L)).thenReturn(Optional.of(other));

        assertEquals(CancelResult.CANCELLED, bookingService.cancel(2L, admin));
        assertEquals(BookingStatus.CANCELLED, other.getStatus());
    }

    @Test
    void nonOwnerCannotCancel() {
        when(bookingRepository.findById(2L)).thenReturn(Optional.of(other));

        assertEquals(CancelResult.FORBIDDEN, bookingService.cancel(2L, student));
        assertEquals(BookingStatus.NEW, other.getStatus());
        verify(bookingRepository, never()).save(any());
    }

    @Test
    void doneBookingCannotBeCancelled() {
        own.setStatus(BookingStatus.DONE);
        when(bookingRepository.findById(1L)).thenReturn(Optional.of(own));

        assertEquals(CancelResult.ALREADY_DONE, bookingService.cancel(1L, student));
        assertEquals(CancelResult.ALREADY_DONE, bookingService.cancel(1L, admin));
        assertEquals(BookingStatus.DONE, own.getStatus());
        verify(bookingRepository, never()).save(any());
    }

    @Test
    void cancelledBookingCannotBeCancelledAgain() {
        own.setStatus(BookingStatus.CANCELLED);
        when(bookingRepository.findById(1L)).thenReturn(Optional.of(own));

        assertEquals(CancelResult.ALREADY_CANCELLED, bookingService.cancel(1L, student));
    }

    @Test
    void cancelMissingBooking() {
        when(bookingRepository.findById(99L)).thenReturn(Optional.empty());

        assertEquals(CancelResult.NOT_FOUND, bookingService.cancel(99L, student));
    }

    @Test
    void canCancelFlagFollowsStatusAndOwnership() {
        own.setStatus(BookingStatus.DONE);
        when(bookingRepository.findAll(any(Sort.class))).thenReturn(List.of(own, other));

        List<BookingView> views = bookingService.findVisibleBookings(admin).bookings();

        assertFalse(views.get(0).canCancel());
        assertTrue(views.get(1).canCancel());
    }

    @Test
    void myPackagesReadsOnlyTheGivenUsername() {
        Booking cancelled = booking(3L, "sv01", BookingStatus.CANCELLED);
        when(bookingDetailRepository.findByBooking_Account_Username(eq("sv01"), any(Sort.class)))
                .thenReturn(List.of(own.getDetails().get(0), cancelled.getDetails().get(0)));

        List<PackageHistoryView> history = bookingService.findBookedPackages("sv01");

        assertEquals(2, history.size());
        assertEquals("Định hướng nghề IT", history.get(0).packageName());
        assertEquals(BookingStatus.CANCELLED, history.get(1).status());
        verify(bookingDetailRepository, never()).findAll();
    }

    private final CurrentAccount consultantAccount = new CurrentAccount("tv01", "Tư vấn 1", AccountRole.CONSULTANT);

    private void linkConsultant(String email, Integer consultantId) {
        when(accountRepository.findById("tv01")).thenReturn(Optional.of(
                Account.builder().username("tv01").email(email).build()));
        when(consultantRepository.findByEmailIgnoreCase(email)).thenReturn(consultantId == null
                ? Optional.empty() : Optional.of(Consultant.builder().id(consultantId).build()));
    }

    @Test
    void consultantListsOnlyBookingsAssignedToLinkedConsultant() {
        linkConsultant("tv01@example.com", 3);
        when(bookingRepository.findByConsultantId(3)).thenReturn(List.of(own));

        BookingList list = bookingService.findVisibleBookings(consultantAccount);

        assertEquals(1, list.bookings().size());
        assertFalse(list.consultantUnlinked());
        assertFalse(list.bookings().get(0).canCancel());
        verify(bookingRepository, never()).findAll(any(Sort.class));
        verify(bookingRepository, never()).findByAccount_Username(any(), any(Sort.class));
    }

    @Test
    void consultantListShowsOnlyOwnDetailLines() {
        linkConsultant("tv01@example.com", 3);
        Consultant otherConsultant = Consultant.builder().id(9).fullName("Chuyên viên B").build();
        own.getDetails().add(BookingDetail.builder().booking(own)
                .consultationPackage(ConsultationPackage.builder().id(4).name("Gói khác").build())
                .consultant(otherConsultant).price(300000.0).preferredDate(LocalDate.of(2026, 12, 21))
                .preferredTime("10:00 - 12:00").paid(false).build());
        when(bookingRepository.findByConsultantId(3)).thenReturn(List.of(own));

        BookingView view = bookingService.findVisibleBookings(consultantAccount).bookings().get(0);

        assertEquals(1, view.items().size());
        assertEquals(500000.0, view.total());
    }

    @Test
    void unlinkedConsultantGetsEmptyListWithoutError() {
        linkConsultant("khong-khop@example.com", null);

        BookingList list = bookingService.findVisibleBookings(consultantAccount);

        assertTrue(list.bookings().isEmpty());
        assertTrue(list.consultantUnlinked());
    }

    @Test
    void consultantWithoutEmailMatchIsUnlinked() {
        when(accountRepository.findById("tv01")).thenReturn(Optional.of(
                Account.builder().username("tv01").email(" ").build()));

        assertTrue(bookingService.findVisibleBookings(consultantAccount).consultantUnlinked());
        verify(consultantRepository, never()).findByEmailIgnoreCase(any());
    }

    @Test
    void consultantSeesDetailOfAssignedBookingOnly() {
        linkConsultant("tv01@example.com", 3);
        when(bookingRepository.findById(1L)).thenReturn(Optional.of(own));
        Booking foreign = booking(5L, "sv02", BookingStatus.NEW);
        foreign.getDetails().get(0).setConsultant(Consultant.builder().id(8).fullName("Khác").build());
        when(bookingRepository.findById(5L)).thenReturn(Optional.of(foreign));

        assertEquals(LookupOutcome.FOUND, bookingService.findDetail(1L, consultantAccount).outcome());
        assertEquals(LookupOutcome.FORBIDDEN, bookingService.findDetail(5L, consultantAccount).outcome());
    }

    @Test
    void consultantCannotCancelStudentsBooking() {
        when(bookingRepository.findById(1L)).thenReturn(Optional.of(own));

        assertEquals(CancelResult.FORBIDDEN, bookingService.cancel(1L, consultantAccount));
        assertEquals(BookingStatus.NEW, own.getStatus());
        verify(bookingRepository, never()).save(any());
    }

    @Test
    void consultantScheduleContainsOnlyAssignedDetails() {
        linkConsultant("tv01@example.com", 3);
        when(bookingDetailRepository.findByConsultant_Id(eq(3), any(Sort.class)))
                .thenReturn(List.of(own.getDetails().get(0)));

        Schedule schedule = bookingService.findSchedule(consultantAccount);

        assertEquals(1, schedule.rows().size());
        assertEquals("Tên sv01", schedule.rows().get(0).customerName());
        verify(bookingDetailRepository, never()).findAll(any(Sort.class));
    }

    @Test
    void adminScheduleContainsEveryDetail() {
        when(bookingDetailRepository.findAll(any(Sort.class)))
                .thenReturn(List.of(own.getDetails().get(0), other.getDetails().get(0)));

        assertEquals(2, bookingService.findSchedule(admin).rows().size());
    }

    @Test
    void unlinkedConsultantScheduleIsEmpty() {
        linkConsultant("khong-khop@example.com", null);

        Schedule schedule = bookingService.findSchedule(consultantAccount);

        assertTrue(schedule.rows().isEmpty());
        assertTrue(schedule.consultantUnlinked());
    }

    private BookingForm form() {
        BookingForm form = new BookingForm();
        form.setConsultationPackageId(2);
        form.setConsultantId(3);
        form.setPreferredDate(LocalDate.of(2026, 12, 25));
        form.setPreferredTime("08:00 - 10:00");
        form.setNote("Cần tư vấn");
        return form;
    }

    private void stubCreateDependencies() {
        when(accountRepository.findById("sv01")).thenReturn(Optional.of(
                Account.builder().username("sv01").fullname("Sinh viên 1").active(true).build()));
        when(packageRepository.findById(2)).thenReturn(Optional.of(
                ConsultationPackage.builder().id(2).name("Định hướng nghề IT").price(500000.0).active(true).build()));
        when(consultantRepository.findById(3)).thenReturn(Optional.of(
                Consultant.builder().id(3).fullName("Chuyên viên A").active(true).build()));
    }

    @Test
    void createSavesBookingAndDetailWithPackagePrice() {
        stubCreateDependencies();

        assertEquals(CreateResult.CREATED, bookingService.create(form(), "sv01", "abc.pdf", "cv.pdf"));

        ArgumentCaptor<Booking> saved = ArgumentCaptor.forClass(Booking.class);
        verify(bookingRepository).save(saved.capture());
        Booking booking = saved.getValue();
        assertEquals("sv01", booking.getAccount().getUsername());
        assertEquals(BookingStatus.NEW, booking.getStatus());
        assertEquals("Cần tư vấn", booking.getNote());
        assertEquals("abc.pdf", booking.getAttachmentFileName());
        assertEquals("cv.pdf", booking.getAttachmentOriginalName());
        assertEquals(1, booking.getDetails().size());
        BookingDetail detail = booking.getDetails().get(0);
        assertEquals(500000.0, detail.getPrice());
        assertEquals(3, detail.getConsultant().getId());
        assertEquals("08:00 - 10:00", detail.getPreferredTime());
        assertEquals(booking, detail.getBooking());
        assertFalse(detail.getPaid());
    }

    @Test
    void createRejectsPackageAlreadyBooked() {
        stubCreateDependencies();
        when(cartService.hasBooked("sv01", 2)).thenReturn(true);

        assertEquals(CreateResult.ALREADY_BOOKED, bookingService.create(form(), "sv01", null, null));
        verify(bookingRepository, never()).save(any());
    }

    @Test
    void createRejectsUnknownOrInactiveAccount() {
        when(accountRepository.findById("sv01")).thenReturn(Optional.empty());

        assertEquals(CreateResult.ACCOUNT_NOT_FOUND, bookingService.create(form(), "sv01", null, null));

        when(accountRepository.findById("sv01")).thenReturn(Optional.of(
                Account.builder().username("sv01").active(false).build()));

        assertEquals(CreateResult.ACCOUNT_NOT_FOUND, bookingService.create(form(), "sv01", null, null));
        verify(bookingRepository, never()).save(any());
    }

    @Test
    void createRejectsInactivePackageAndConsultant() {
        stubCreateDependencies();
        when(packageRepository.findById(2)).thenReturn(Optional.of(
                ConsultationPackage.builder().id(2).price(1.0).active(false).build()));

        assertEquals(CreateResult.PACKAGE_UNAVAILABLE, bookingService.create(form(), "sv01", null, null));

        when(packageRepository.findById(2)).thenReturn(Optional.of(
                ConsultationPackage.builder().id(2).price(1.0).active(true).build()));
        when(consultantRepository.findById(3)).thenReturn(Optional.of(
                Consultant.builder().id(3).active(false).build()));

        assertEquals(CreateResult.CONSULTANT_UNAVAILABLE, bookingService.create(form(), "sv01", null, null));
        verify(bookingRepository, never()).save(any());
    }
}
