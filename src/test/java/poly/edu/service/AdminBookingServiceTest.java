package poly.edu.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import poly.edu.entity.Account;
import poly.edu.entity.Booking;
import poly.edu.entity.BookingDetail;
import poly.edu.entity.ConsultationPackage;
import poly.edu.entity.Enum.BookingStatus;
import poly.edu.repository.BookingRepository;
import poly.edu.service.AdminBookingService.BookingRow;
import poly.edu.service.AdminBookingService.StatusResult;

@ExtendWith(MockitoExtension.class)
class AdminBookingServiceTest {

    @Mock
    private BookingRepository bookingRepository;

    @InjectMocks
    private AdminBookingService service;

    private Booking booking(Long id, BookingStatus status) {
        Booking booking = Booking.builder().id(id).bookingDate(LocalDate.of(2026, 12, 1)).status(status)
                .account(Account.builder().username("sv01").fullname("Sinh viên").build()).build();
        booking.getDetails().add(BookingDetail.builder().booking(booking)
                .consultationPackage(ConsultationPackage.builder().id(1).name("Gói A").build()).price(300000.0).build());
        booking.getDetails().add(BookingDetail.builder().booking(booking)
                .consultationPackage(ConsultationPackage.builder().id(2).name("Gói B").build()).price(200000.0).build());
        return booking;
    }

    @Test
    void transitionRulesAreForwardOnlyAndFinalStatesAreLocked() {
        assertEquals(List.of(BookingStatus.CONFIRMED, BookingStatus.CANCELLED),
                AdminBookingService.allowedTransitions(BookingStatus.NEW));
        assertEquals(List.of(BookingStatus.DONE, BookingStatus.CANCELLED),
                AdminBookingService.allowedTransitions(BookingStatus.CONFIRMED));
        assertTrue(AdminBookingService.allowedTransitions(BookingStatus.DONE).isEmpty());
        assertTrue(AdminBookingService.allowedTransitions(BookingStatus.CANCELLED).isEmpty());
        assertTrue(AdminBookingService.allowedTransitions(null).isEmpty());
    }

    @Test
    void searchPassesFiltersToRepositoryQueryAndMapsRows() {
        when(bookingRepository.filter(eq(BookingStatus.NEW), eq(LocalDate.of(2026, 12, 1)), isNull(), eq(3),
                any(Pageable.class))).thenReturn(new PageImpl<>(List.of(booking(7L, BookingStatus.NEW)),
                PageRequest.of(0, 10), 1));

        Page<BookingRow> page = service.search(BookingStatus.NEW, LocalDate.of(2026, 12, 1), null, 3, 1);

        BookingRow row = page.getContent().get(0);
        assertEquals(7L, row.id());
        assertEquals(500000.0, row.total());
        assertEquals("Gói A, Gói B", row.packageNames());
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(bookingRepository).filter(any(), any(), any(), any(), pageable.capture());
        assertEquals(10, pageable.getValue().getPageSize());
        assertEquals("id: DESC", pageable.getValue().getSort().toString());
    }

    @Test
    void searchClampsPageBeyondLastPage() {
        when(bookingRepository.filter(any(), any(), any(), any(), eq(PageRequest.of(8, 10,
                org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Order.desc("id"))))))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(8, 10), 12));
        when(bookingRepository.filter(any(), any(), any(), any(), eq(PageRequest.of(1, 10,
                org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Order.desc("id"))))))
                .thenReturn(new PageImpl<>(List.of(booking(1L, BookingStatus.NEW)), PageRequest.of(1, 10), 12));

        assertEquals(1, service.search(null, null, null, null, 9).getNumber());
    }

    @Test
    void updateStatusFollowsTransitionRules() {
        Booking booking = booking(7L, BookingStatus.NEW);
        when(bookingRepository.findById(7L)).thenReturn(Optional.of(booking));

        assertEquals(StatusResult.INVALID_TRANSITION, service.updateStatus(7L, BookingStatus.DONE));
        assertEquals(StatusResult.INVALID_TRANSITION, service.updateStatus(7L, BookingStatus.NEW));
        assertEquals(StatusResult.INVALID_TRANSITION, service.updateStatus(7L, null));
        assertEquals(BookingStatus.NEW, booking.getStatus());
        verify(bookingRepository, never()).save(any());

        assertEquals(StatusResult.UPDATED, service.updateStatus(7L, BookingStatus.CONFIRMED));
        assertEquals(BookingStatus.CONFIRMED, booking.getStatus());
        assertEquals(StatusResult.UPDATED, service.updateStatus(7L, BookingStatus.DONE));
        verify(bookingRepository, org.mockito.Mockito.times(2)).save(booking);
    }

    @Test
    void cancelledAndDoneBookingsCannotBeReopened() {
        Booking cancelled = booking(8L, BookingStatus.CANCELLED);
        Booking done = booking(9L, BookingStatus.DONE);
        when(bookingRepository.findById(8L)).thenReturn(Optional.of(cancelled));
        when(bookingRepository.findById(9L)).thenReturn(Optional.of(done));

        assertEquals(StatusResult.INVALID_TRANSITION, service.updateStatus(8L, BookingStatus.NEW));
        assertEquals(StatusResult.INVALID_TRANSITION, service.updateStatus(8L, BookingStatus.CONFIRMED));
        assertEquals(StatusResult.INVALID_TRANSITION, service.updateStatus(9L, BookingStatus.CANCELLED));
        assertEquals(BookingStatus.CANCELLED, cancelled.getStatus());
        assertEquals(BookingStatus.DONE, done.getStatus());
    }

    @Test
    void updateStatusOfMissingBookingIsNotFound() {
        when(bookingRepository.findById(99L)).thenReturn(Optional.empty());

        assertEquals(StatusResult.NOT_FOUND, service.updateStatus(99L, BookingStatus.CONFIRMED));
        assertEquals(StatusResult.NOT_FOUND, service.updateStatus(null, BookingStatus.CONFIRMED));
    }
}
