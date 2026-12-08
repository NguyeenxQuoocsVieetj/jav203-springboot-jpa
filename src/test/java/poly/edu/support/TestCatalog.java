package poly.edu.support;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.lenient;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;

import org.mockito.invocation.InvocationOnMock;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import poly.edu.entity.Consultant;
import poly.edu.entity.ConsultationCategory;
import poly.edu.entity.ConsultationPackage;
import poly.edu.repository.BookingDetailRepository;
import poly.edu.repository.ConsultantRepository;
import poly.edu.repository.ConsultationCategoryRepository;
import poly.edu.repository.ConsultationPackageRepository;

public final class TestCatalog {

    public static final Map<Integer, Long> PACKAGE_BOOKINGS = Map.of(2, 5L, 3, 4L, 5, 3L, 1, 2L, 4, 2L, 6, 1L);
    public static final Map<Integer, Long> CONSULTANT_BOOKINGS = Map.of(2, 7L, 3, 4L, 1, 4L, 4, 2L);

    private TestCatalog() {
    }

    public static List<ConsultationCategory> categories() {
        return List.of(
                new ConsultationCategory("STUDY", "Tư vấn học tập"),
                new ConsultationCategory("CAREER", "Định hướng nghề nghiệp"),
                new ConsultationCategory("SKILL", "Kỹ năng nghề nghiệp"));
    }

    public static List<Consultant> consultants() {
        return List.of(
                consultant(1, "Nguyễn Minh Anh", "Định hướng nghề nghiệp", true),
                consultant(2, "Trần Quốc Huy", "Lập trình và Công nghệ thông tin", true),
                consultant(3, "Lê Thu Hà", "Kỹ năng phỏng vấn và CV", true),
                consultant(4, "Phạm Đức Long", "Lộ trình học tập", true),
                consultant(5, "Vũ Hải Yến", "Tạm nghỉ", false));
    }

    public static List<ConsultationPackage> packages() {
        return List.of(
                pkg(1, "Tư vấn chọn ngành học", "STUDY", 300000.0, 60, 4, true),
                pkg(2, "Định hướng nghề IT", "CAREER", 500000.0, 90, 2, true),
                pkg(3, "Chuẩn bị CV và phỏng vấn", "SKILL", 400000.0, 60, 3, true),
                pkg(4, "Lập lộ trình học Lập trình Web", "STUDY", 600000.0, 120, 2, true),
                pkg(5, "Xây dựng thương hiệu cá nhân", "SKILL", 350000.0, 60, 1, true),
                pkg(6, "Định hướng du học", "CAREER", 800000.0, 90, 1, true),
                pkg(7, "Gói cũ đã ngừng", "CAREER", 200000.0, 45, 5, false));
    }

    public static void stub(ConsultationCategoryRepository categoryRepository,
                            ConsultationPackageRepository packageRepository,
                            ConsultantRepository consultantRepository,
                            BookingDetailRepository bookingDetailRepository) {
        stub(categoryRepository, packageRepository, consultantRepository, bookingDetailRepository, packages());
    }

    public static void stub(ConsultationCategoryRepository categoryRepository,
                            ConsultationPackageRepository packageRepository,
                            ConsultantRepository consultantRepository,
                            BookingDetailRepository bookingDetailRepository,
                            List<ConsultationPackage> packages) {
        List<ConsultationCategory> categories = categories();
        List<Consultant> consultants = consultants();

        lenient().when(categoryRepository.findAll()).thenReturn(categories);
        lenient().when(categoryRepository.findAll(any(Sort.class))).thenReturn(categories);

        lenient().when(consultantRepository.findAll()).thenReturn(consultants);
        lenient().when(consultantRepository.findAll(any(Sort.class))).thenReturn(consultants);
        lenient().when(consultantRepository.findById(anyInt())).thenAnswer(inv -> consultants.stream()
                .filter(c -> c.getId().equals(inv.getArgument(0))).findFirst());

        lenient().when(packageRepository.findAll()).thenReturn(packages);
        lenient().when(packageRepository.findById(anyInt())).thenAnswer(inv -> packages.stream()
                .filter(p -> p.getId().equals(inv.getArgument(0))).findFirst());
        lenient().when(packageRepository.findByActive(anyBoolean(), any(Sort.class))).thenAnswer(inv -> packages.stream()
                .filter(p -> p.getActive().equals(inv.getArgument(0))).toList());
        lenient().when(packageRepository.countByActive(anyBoolean())).thenAnswer(inv -> packages.stream()
                .filter(p -> p.getActive().equals(inv.getArgument(0))).count());
        lenient().when(packageRepository.search(any(), any(), any(), any(), any(), any(Pageable.class)))
                .thenAnswer(inv -> page(filter(packages, inv), inv.getArgument(5), sortComparator(inv.getArgument(5))));
        lenient().when(packageRepository.searchOrderByPopularity(any(), any(), any(), any(), any(), any(Pageable.class)))
                .thenAnswer(inv -> page(filter(packages, inv), inv.getArgument(5), popularity()));

        List<Object[]> consultantCounts = new ArrayList<>();
        consultants.forEach(c -> consultantCounts.add(new Object[] {
                c.getId(), c.getFullName(), CONSULTANT_BOOKINGS.getOrDefault(c.getId(), 0L).intValue()}));
        lenient().when(bookingDetailRepository.countDetailsByConsultant()).thenReturn(consultantCounts);
    }

    public static ConsultationPackage pkg(int id, String name, String categoryId, double price,
                                          int duration, Integer consultantId, boolean active) {
        return ConsultationPackage.builder()
                .id(id).name(name).categoryId(categoryId).price(price).duration(duration)
                .description("Mô tả " + name).active(active).consultantId(consultantId).build();
    }

    private static Consultant consultant(int id, String name, String specialty, boolean active) {
        return Consultant.builder().id(id).fullName(name).specialty(specialty).active(active).build();
    }

    private static List<ConsultationPackage> filter(List<ConsultationPackage> packages, InvocationOnMock inv) {
        String keyword = inv.getArgument(0);
        String categoryId = inv.getArgument(1);
        Double min = inv.getArgument(2);
        Double max = inv.getArgument(3);
        Boolean active = inv.getArgument(4);
        Predicate<ConsultationPackage> matches = p ->
                (keyword == null || p.getName().toLowerCase(Locale.ROOT).contains(keyword.toLowerCase(Locale.ROOT)))
                        && (categoryId == null || categoryId.equals(p.getCategoryId()))
                        && (min == null || p.getPrice() >= min)
                        && (max == null || p.getPrice() <= max)
                        && (active == null || active.equals(p.getActive()));
        return packages.stream().filter(matches).toList();
    }

    private static Comparator<ConsultationPackage> popularity() {
        return Comparator.comparingLong((ConsultationPackage p) -> PACKAGE_BOOKINGS.getOrDefault(p.getId(), 0L))
                .reversed()
                .thenComparing(ConsultationPackage::getId);
    }

    private static Comparator<ConsultationPackage> sortComparator(Pageable pageable) {
        Comparator<ConsultationPackage> comparator = (a, b) -> 0;
        for (Sort.Order order : pageable.getSort()) {
            Comparator<ConsultationPackage> next = switch (order.getProperty()) {
                case "price" -> Comparator.comparing(ConsultationPackage::getPrice);
                case "name" -> Comparator.comparing(ConsultationPackage::getName);
                default -> Comparator.comparing(ConsultationPackage::getId);
            };
            comparator = comparator.thenComparing(order.isAscending() ? next : next.reversed());
        }
        return comparator;
    }

    private static Page<ConsultationPackage> page(List<ConsultationPackage> items, Pageable pageable,
                                                  Comparator<ConsultationPackage> comparator) {
        List<ConsultationPackage> sorted = items.stream().sorted(comparator).toList();
        if (pageable.isUnpaged()) {
            return new PageImpl<>(sorted);
        }
        int from = (int) Math.min(pageable.getOffset(), sorted.size());
        int to = Math.min(from + pageable.getPageSize(), sorted.size());
        return new PageImpl<>(sorted.subList(from, to), pageable, sorted.size());
    }
}

