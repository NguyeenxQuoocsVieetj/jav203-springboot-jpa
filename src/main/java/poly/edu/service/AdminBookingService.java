package poly.edu.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import poly.edu.entity.Booking;
import poly.edu.entity.BookingDetail;
import poly.edu.entity.Enum.BookingStatus;
import poly.edu.repository.BookingRepository;

@Service
@RequiredArgsConstructor
public class AdminBookingService {

    public static final int PAGE_SIZE = 10;

    public enum StatusResult {
        UPDATED, NOT_FOUND, INVALID_TRANSITION
    }

    public record BookingRow(Long id, String username, String fullname, LocalDate bookingDate,
                             BookingStatus status, double total, String packageNames) {
    }

    private final BookingRepository bookingRepository;

    public static List<BookingStatus> allowedTransitions(BookingStatus from) {
        if (from == null) {
            return List.of();
        }
        return switch (from) {
            case NEW -> List.of(BookingStatus.CONFIRMED, BookingStatus.CANCELLED);
            case CONFIRMED -> List.of(BookingStatus.DONE, BookingStatus.CANCELLED);
            case DONE, CANCELLED -> List.of();
        };
    }

    @Transactional(readOnly = true)
    public Page<BookingRow> search(BookingStatus status, LocalDate fromDate, LocalDate toDate,
                                   Integer consultantId, int page) {
        int pageIndex = Math.max(page, 1) - 1;
        Sort order = Sort.by(Sort.Order.desc("id"));
        Page<Booking> result = bookingRepository.filter(status, fromDate, toDate, consultantId,
                PageRequest.of(pageIndex, PAGE_SIZE, order));
        if (pageIndex > 0 && result.getTotalPages() > 0 && pageIndex >= result.getTotalPages()) {
            result = bookingRepository.filter(status, fromDate, toDate, consultantId,
                    PageRequest.of(result.getTotalPages() - 1, PAGE_SIZE, order));
        }
        return result.map(this::toRow);
    }

    @Transactional
    public StatusResult updateStatus(Long id, BookingStatus target) {
        Optional<Booking> booking = id == null ? Optional.empty() : bookingRepository.findById(id);
        if (booking.isEmpty()) {
            return StatusResult.NOT_FOUND;
        }
        if (target == null || !allowedTransitions(booking.get().getStatus()).contains(target)) {
            return StatusResult.INVALID_TRANSITION;
        }
        booking.get().setStatus(target);
        bookingRepository.save(booking.get());
        return StatusResult.UPDATED;
    }

    private BookingRow toRow(Booking booking) {
        double total = booking.getDetails().stream()
                .mapToDouble(d -> d.getPrice() == null ? 0 : d.getPrice()).sum();
        String packages = String.join(", ", booking.getDetails().stream()
                .map(BookingDetail::getConsultationPackage)
                .map(p -> p.getName()).toList());
        return new BookingRow(booking.getId(), booking.getAccount().getUsername(),
                booking.getAccount().getFullname(), booking.getBookingDate(), booking.getStatus(), total, packages);
    }
}
