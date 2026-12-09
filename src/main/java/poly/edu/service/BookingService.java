package poly.edu.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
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

@Service
@RequiredArgsConstructor
public class BookingService {

    public enum CancelResult {
        CANCELLED, NOT_FOUND, FORBIDDEN, ALREADY_DONE, ALREADY_CANCELLED
    }

    public enum LookupOutcome {
        FOUND, NOT_FOUND, FORBIDDEN
    }

    public enum CreateResult {
        CREATED, ACCOUNT_NOT_FOUND, PACKAGE_UNAVAILABLE, CONSULTANT_UNAVAILABLE, ALREADY_BOOKED
    }

    public record BookingItemView(Integer packageId, String packageName, Integer consultantId,
                                  String consultantName, Double price, LocalDate preferredDate,
                                  String preferredTime, boolean paid) {
    }

    public record BookingView(Long id, String username, String fullname, LocalDate bookingDate,
                              BookingStatus status, String note, double total,
                              List<BookingItemView> items, boolean canCancel) {

        public String packageNames() {
            return String.join(", ", items.stream().map(BookingItemView::packageName).toList());
        }
    }

    public record BookingList(List<BookingView> bookings, boolean consultantUnlinked) {
    }

    public record BookingLookup(LookupOutcome outcome, BookingView booking) {
    }

    public record PackageHistoryView(Long bookingId, Integer packageId, String packageName,
                                     String consultantName, Double price, LocalDate preferredDate,
                                     String preferredTime, BookingStatus status) {
    }

    public record ScheduleRow(Long bookingId, String customerName, String packageName, String consultantName,
                              LocalDate preferredDate, String preferredTime, BookingStatus status) {
    }

    public record Schedule(List<ScheduleRow> rows, boolean consultantUnlinked) {
    }

    private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "id");

    private final BookingRepository bookingRepository;
    private final BookingDetailRepository bookingDetailRepository;
    private final AccountRepository accountRepository;
    private final ConsultantRepository consultantRepository;
    private final ConsultationPackageRepository packageRepository;
    private final CartService cartService;

    @Transactional
    public CreateResult create(BookingForm form, String username, String attachmentFileName,
                               String attachmentOriginalName) {
        Optional<Account> account = accountRepository.findById(username);
        if (account.isEmpty() || !Boolean.TRUE.equals(account.get().getActive())) {
            return CreateResult.ACCOUNT_NOT_FOUND;
        }
        Optional<ConsultationPackage> pkg = form.getConsultationPackageId() == null ? Optional.empty()
                : packageRepository.findById(form.getConsultationPackageId())
                        .filter(p -> Boolean.TRUE.equals(p.getActive()));
        if (pkg.isEmpty()) {
            return CreateResult.PACKAGE_UNAVAILABLE;
        }
        Optional<Consultant> consultant = form.getConsultantId() == null ? Optional.empty()
                : consultantRepository.findById(form.getConsultantId())
                        .filter(c -> Boolean.TRUE.equals(c.getActive()));
        if (consultant.isEmpty()) {
            return CreateResult.CONSULTANT_UNAVAILABLE;
        }
        if (cartService.hasBooked(username, pkg.get().getId())) {
            return CreateResult.ALREADY_BOOKED;
        }

        BookingDetail detail = BookingDetail.builder()
                .consultationPackage(pkg.get())
                .consultant(consultant.get())
                .price(pkg.get().getPrice())
                .preferredDate(form.getPreferredDate())
                .preferredTime(form.getPreferredTime())
                .paid(false)
                .build();
        Booking booking = Booking.builder()
                .account(account.get())
                .bookingDate(LocalDate.now())
                .status(BookingStatus.NEW)
                .note(form.getNote())
                .attachmentFileName(attachmentFileName)
                .attachmentOriginalName(attachmentOriginalName)
                .build();
        booking.getDetails().add(detail);
        detail.setBooking(booking);
        bookingRepository.save(booking);
        return CreateResult.CREATED;
    }

    @Transactional(readOnly = true)
    public BookingList findVisibleBookings(CurrentAccount viewer) {
        if (viewer.getRole() == AccountRole.ADMIN) {
            return new BookingList(toViews(bookingRepository.findAll(NEWEST_FIRST), viewer, null), false);
        }
        if (viewer.getRole() == AccountRole.CONSULTANT) {
            Optional<Integer> consultantId = linkedConsultantId(viewer);
            if (consultantId.isEmpty()) {
                return new BookingList(List.of(), true);
            }
            return new BookingList(
                    toViews(bookingRepository.findByConsultantId(consultantId.get()), viewer, consultantId.get()),
                    false);
        }
        return new BookingList(
                toViews(bookingRepository.findByAccount_Username(viewer.getUsername(), NEWEST_FIRST), viewer, null),
                false);
    }

    @Transactional(readOnly = true)
    public BookingLookup findDetail(Long id, CurrentAccount viewer) {
        Optional<Booking> booking = id == null ? Optional.empty() : bookingRepository.findById(id);
        if (booking.isEmpty()) {
            return new BookingLookup(LookupOutcome.NOT_FOUND, null);
        }
        Integer consultantId = viewer.getRole() == AccountRole.CONSULTANT
                ? linkedConsultantId(viewer).orElse(null) : null;
        boolean assigned = consultantId != null && booking.get().getDetails().stream()
                .anyMatch(d -> d.getConsultant().getId().equals(consultantId));
        if (!isOwnerOrAdmin(booking.get(), viewer) && !assigned) {
            return new BookingLookup(LookupOutcome.FORBIDDEN, null);
        }
        boolean restrict = assigned && !isOwnerOrAdmin(booking.get(), viewer);
        return new BookingLookup(LookupOutcome.FOUND, toView(booking.get(), viewer, restrict ? consultantId : null));
    }

    @Transactional
    public CancelResult cancel(Long id, CurrentAccount viewer) {
        Optional<Booking> found = id == null ? Optional.empty() : bookingRepository.findById(id);
        if (found.isEmpty()) {
            return CancelResult.NOT_FOUND;
        }
        Booking booking = found.get();
        if (!isOwnerOrAdmin(booking, viewer)) {
            return CancelResult.FORBIDDEN;
        }
        if (booking.getStatus() == BookingStatus.DONE) {
            return CancelResult.ALREADY_DONE;
        }
        if (booking.getStatus() == BookingStatus.CANCELLED) {
            return CancelResult.ALREADY_CANCELLED;
        }
        booking.setStatus(BookingStatus.CANCELLED);
        bookingRepository.save(booking);
        return CancelResult.CANCELLED;
    }

    @Transactional(readOnly = true)
    public List<PackageHistoryView> findBookedPackages(String username) {
        Sort sort = Sort.by(Sort.Direction.DESC, "booking.bookingDate").and(Sort.by(Sort.Direction.DESC, "id"));
        return bookingDetailRepository.findByBooking_Account_Username(username, sort).stream()
                .map(d -> new PackageHistoryView(d.getBooking().getId(),
                        d.getConsultationPackage().getId(),
                        d.getConsultationPackage().getName(),
                        d.getConsultant().getFullName(),
                        d.getPrice(),
                        d.getPreferredDate(),
                        d.getPreferredTime(),
                        d.getBooking().getStatus()))
                .toList();
    }

    @Transactional(readOnly = true)
    public Schedule findSchedule(CurrentAccount viewer) {
        Sort sort = Sort.by(Sort.Direction.ASC, "preferredDate").and(Sort.by(Sort.Direction.ASC, "id"));
        List<BookingDetail> details;
        if (viewer.getRole() == AccountRole.ADMIN) {
            details = bookingDetailRepository.findAll(sort);
        } else {
            Optional<Integer> consultantId = viewer.getRole() == AccountRole.CONSULTANT
                    ? linkedConsultantId(viewer) : Optional.empty();
            if (consultantId.isEmpty()) {
                return new Schedule(List.of(), true);
            }
            details = bookingDetailRepository.findByConsultant_Id(consultantId.get(), sort);
        }
        return new Schedule(details.stream()
                .map(d -> new ScheduleRow(d.getBooking().getId(), d.getBooking().getAccount().getFullname(),
                        d.getConsultationPackage().getName(), d.getConsultant().getFullName(),
                        d.getPreferredDate(), d.getPreferredTime(), d.getBooking().getStatus()))
                .toList(), false);
    }

    private Optional<Integer> linkedConsultantId(CurrentAccount viewer) {
        return accountRepository.findById(viewer.getUsername())
                .map(Account::getEmail)
                .filter(email -> !email.isBlank())
                .flatMap(consultantRepository::findByEmailIgnoreCase)
                .map(Consultant::getId);
    }

    private boolean isOwnerOrAdmin(Booking booking, CurrentAccount viewer) {
        return viewer.getRole() == AccountRole.ADMIN
                || booking.getAccount().getUsername().equals(viewer.getUsername());
    }

    private List<BookingView> toViews(List<Booking> bookings, CurrentAccount viewer, Integer onlyConsultantId) {
        return bookings.stream().map(b -> toView(b, viewer, onlyConsultantId)).toList();
    }

    private BookingView toView(Booking booking, CurrentAccount viewer, Integer onlyConsultantId) {
        List<BookingItemView> items = booking.getDetails().stream()
                .filter(d -> onlyConsultantId == null || d.getConsultant().getId().equals(onlyConsultantId))
                .map(this::toItem)
                .toList();
        double total = items.stream().mapToDouble(i -> i.price() == null ? 0 : i.price()).sum();
        boolean cancellable = booking.getStatus() != BookingStatus.DONE
                && booking.getStatus() != BookingStatus.CANCELLED
                && isOwnerOrAdmin(booking, viewer);
        return new BookingView(booking.getId(), booking.getAccount().getUsername(),
                booking.getAccount().getFullname(), booking.getBookingDate(), booking.getStatus(),
                booking.getNote(), total, items, cancellable);
    }

    private BookingItemView toItem(BookingDetail detail) {
        return new BookingItemView(detail.getConsultationPackage().getId(),
                detail.getConsultationPackage().getName(), detail.getConsultant().getId(),
                detail.getConsultant().getFullName(), detail.getPrice(), detail.getPreferredDate(),
                detail.getPreferredTime(), Boolean.TRUE.equals(detail.getPaid()));
    }
}
