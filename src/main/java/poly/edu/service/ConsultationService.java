package poly.edu.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import poly.edu.dto.BookingForm;
import poly.edu.entity.Booking;
import poly.edu.entity.Consultant;
import poly.edu.entity.ConsultationCategory;
import poly.edu.entity.ConsultationPackage;
import poly.edu.entity.Enum.BookingStatus;
import poly.edu.repository.BookingDetailRepository;
import poly.edu.repository.ConsultantRepository;
import poly.edu.repository.ConsultationCategoryRepository;
import poly.edu.repository.ConsultationPackageRepository;

@Service
public class ConsultationService {

    public static final int PAGE_SIZE = 6;
    public static final String SORT_DEFAULT = "default";
    public static final String SORT_PRICE_ASC = "price-asc";
    public static final String SORT_PRICE_DESC = "price-desc";
    public static final String SORT_NAME_ASC = "name-asc";
    public static final String SORT_NAME_DESC = "name-desc";
    public static final String SORT_NEWEST = "newest";
    public static final String SORT_POPULAR = "popular";
    public static final List<String> SORT_OPTIONS = List.of(SORT_DEFAULT, SORT_PRICE_ASC, SORT_PRICE_DESC,
            SORT_NAME_ASC, SORT_NAME_DESC, SORT_NEWEST, SORT_POPULAR);

    private final ConsultationCategoryRepository categoryRepository;
    private final ConsultationPackageRepository packageRepository;
    private final ConsultantRepository consultantRepository;
    private final BookingDetailRepository bookingDetailRepository;
    private final List<Booking> bookings = new ArrayList<>();

    public ConsultationService(ConsultationCategoryRepository categoryRepository,
                               ConsultationPackageRepository packageRepository,
                               ConsultantRepository consultantRepository,
                               BookingDetailRepository bookingDetailRepository) {
        this.categoryRepository = categoryRepository;
        this.packageRepository = packageRepository;
        this.consultantRepository = consultantRepository;
        this.bookingDetailRepository = bookingDetailRepository;
        seedBookings();
    }

    public List<ConsultationCategory> findCategories() {
        return categoryRepository.findAll(Sort.by("name"));
    }

    public Map<String, String> findCategoryNames() {
        return categoryRepository.findAll().stream()
                .collect(Collectors.toMap(ConsultationCategory::getId, ConsultationCategory::getName));
    }

    public Map<Integer, String> findPackageNames() {
        return packageRepository.findAll().stream()
                .collect(Collectors.toMap(ConsultationPackage::getId, ConsultationPackage::getName));
    }

    public Map<Integer, String> findConsultantNames() {
        return consultantRepository.findAll().stream()
                .collect(Collectors.toMap(Consultant::getId, Consultant::getFullName));
    }

    public List<ConsultationPackage> findActivePackages() {
        return packageRepository.findByActive(true, Sort.by("id"));
    }

    public List<Consultant> findActiveConsultants() {
        return consultantRepository.findAll(Sort.by("id")).stream()
                .filter(c -> Boolean.TRUE.equals(c.getActive()))
                .toList();
    }

    public Page<ConsultationPackage> searchPackages(String keyword, String categoryId, Double minPrice,
                                                    Double maxPrice, String sort, int page) {
        String normalizedKeyword = normalize(keyword);
        String normalizedCategory = normalize(categoryId);
        String sortKey = normalizeSort(sort);
        int pageIndex = Math.max(page, 1) - 1;
        Page<ConsultationPackage> result = queryPackages(normalizedKeyword, normalizedCategory,
                minPrice, maxPrice, sortKey, pageIndex);
        if (pageIndex > 0 && pageIndex >= result.getTotalPages() && result.getTotalPages() > 0) {
            result = queryPackages(normalizedKeyword, normalizedCategory, minPrice, maxPrice, sortKey,
                    result.getTotalPages() - 1);
        }
        return result;
    }

    public String normalizeSort(String sort) {
        String value = normalize(sort);
        return value != null && SORT_OPTIONS.contains(value) ? value : SORT_DEFAULT;
    }

    public String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public List<ConsultationPackage> searchByKeyword(String keyword) {
        return searchAllActive(normalize(keyword), null, null, null);
    }

    public List<ConsultationPackage> findByCategory(String categoryId) {
        return searchAllActive(null, normalize(categoryId), null, null);
    }

    public List<ConsultationPackage> findByPriceRange(Double min, Double max) {
        return searchAllActive(null, null, min, max);
    }

    public Optional<ConsultationPackage> findPackageById(Integer id) {
        if (id == null) {
            return Optional.empty();
        }
        return packageRepository.findById(id)
                .filter(p -> Boolean.TRUE.equals(p.getActive()));
    }

    public List<ConsultationPackage> findRelatedPackages(String categoryId, Integer excludeId, int limit) {
        String normalized = normalize(categoryId);
        if (normalized == null || limit <= 0) {
            return List.of();
        }
        return packageRepository.search(null, normalized, null, null, true,
                        PageRequest.of(0, limit + 1, Sort.by("id")))
                .getContent().stream()
                .filter(p -> !p.getId().equals(excludeId))
                .limit(limit)
                .toList();
    }

    public Optional<Consultant> findConsultantById(Integer id) {
        if (id == null) {
            return Optional.empty();
        }
        return consultantRepository.findById(id);
    }

    public List<ConsultationPackage> findFeaturedPackages(int limit) {
        if (limit <= 0) {
            return List.of();
        }
        return packageRepository.searchOrderByPopularity(null, null, null, null, true,
                PageRequest.of(0, limit)).getContent();
    }

    public List<Consultant> findFeaturedConsultants(int limit) {
        Map<Integer, Long> counts = new HashMap<>();
        for (Object[] row : bookingDetailRepository.countDetailsByConsultant()) {
            counts.put(((Number) row[0]).intValue(), ((Number) row[2]).longValue());
        }
        return findActiveConsultants().stream()
                .sorted(Comparator.comparingLong((Consultant c) -> counts.getOrDefault(c.getId(), 0L))
                        .reversed()
                        .thenComparing(Consultant::getId))
                .limit(Math.max(limit, 0))
                .toList();
    }

    public long countActivePackages() {
        return packageRepository.countByActive(true);
    }

    public long countBookings() {
        return bookings.size();
    }

    public Booking saveBooking(BookingForm form, String attachmentFileName, String attachmentOriginalName) {
        Booking booking = Booking.builder()
                .id((long) bookings.size() + 1)
                .packageId(form.getConsultationPackageId())
                .consultantId(form.getConsultantId())
                .fullName(form.getFullName())
                .email(form.getEmail())
                .phone(form.getPhone())
                .preferredDate(form.getPreferredDate())
                .preferredTime(form.getPreferredTime())
                .note(form.getNote())
                .status(BookingStatus.NEW)
                .attachmentFileName(attachmentFileName)
                .attachmentOriginalName(attachmentOriginalName)
                .build();
        bookings.add(booking);
        return booking;
    }

    public List<String> findTimeSlots() {
        return List.of("08:00 - 10:00", "10:00 - 12:00", "13:30 - 15:30", "15:30 - 17:30");
    }

    public boolean isActivePackage(Integer id) {
        return findPackageById(id).isPresent();
    }

    public boolean isActiveConsultant(Integer id) {
        return findConsultantById(id)
                .map(c -> Boolean.TRUE.equals(c.getActive()))
                .orElse(false);
    }

    public List<Booking> findAllBookings() {
        return List.copyOf(bookings);
    }

    private Page<ConsultationPackage> queryPackages(String keyword, String categoryId, Double minPrice,
                                                    Double maxPrice, String sortKey, int pageIndex) {
        if (SORT_POPULAR.equals(sortKey)) {
            return packageRepository.searchOrderByPopularity(keyword, categoryId, minPrice, maxPrice, true,
                    PageRequest.of(pageIndex, PAGE_SIZE));
        }
        return packageRepository.search(keyword, categoryId, minPrice, maxPrice, true,
                PageRequest.of(pageIndex, PAGE_SIZE, toSort(sortKey)));
    }

    private Sort toSort(String sortKey) {
        return switch (sortKey) {
            case SORT_PRICE_ASC -> Sort.by(Sort.Order.asc("price"), Sort.Order.asc("id"));
            case SORT_PRICE_DESC -> Sort.by(Sort.Order.desc("price"), Sort.Order.asc("id"));
            case SORT_NAME_ASC -> Sort.by(Sort.Order.asc("name"), Sort.Order.asc("id"));
            case SORT_NAME_DESC -> Sort.by(Sort.Order.desc("name"), Sort.Order.asc("id"));
            case SORT_NEWEST -> Sort.by(Sort.Order.desc("id"));
            default -> Sort.by(Sort.Order.asc("id"));
        };
    }

    private List<ConsultationPackage> searchAllActive(String keyword, String categoryId, Double min, Double max) {
        return packageRepository.search(keyword, categoryId, min, max, true,
                Pageable.unpaged(Sort.by("id"))).getContent();
    }

    private void seedBookings() {
        addBookings(2, 2, 5);
        addBookings(3, 3, 4);
        addBookings(5, 1, 3);
        addBookings(1, 4, 2);
        addBookings(4, 2, 2);
        addBookings(6, 1, 1);
    }

    private void addBookings(int packageId, int consultantId, int times) {
        for (int i = 0; i < times; i++) {
            int id = bookings.size() + 1;
            bookings.add(Booking.builder()
                    .id((long) id)
                    .packageId(packageId)
                    .consultantId(consultantId)
                    .fullName("Sinh viên mẫu " + id)
                    .email("sinhvien" + id + "@example.com")
                    .phone("0900000" + String.format("%03d", id))
                    .preferredDate(LocalDate.of(2026, 11, 20).plusDays(id))
                    .preferredTime("08:00 - 10:00")
                    .status(BookingStatus.values()[id % BookingStatus.values().length])
                    .build());
        }
    }
}
