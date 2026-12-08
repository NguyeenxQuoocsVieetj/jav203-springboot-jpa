package poly.edu.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import poly.edu.dto.BookingForm;
import poly.edu.entity.ConsultationPackage;
import poly.edu.entity.Enum.BookingStatus;
import poly.edu.repository.BookingDetailRepository;
import poly.edu.repository.ConsultantRepository;
import poly.edu.repository.ConsultationCategoryRepository;
import poly.edu.repository.ConsultationPackageRepository;
import poly.edu.support.TestCatalog;

@ExtendWith(MockitoExtension.class)
class ConsultationServiceTest {

    @Mock
    private ConsultationCategoryRepository categoryRepository;

    @Mock
    private ConsultationPackageRepository packageRepository;

    @Mock
    private ConsultantRepository consultantRepository;

    @Mock
    private BookingDetailRepository bookingDetailRepository;

    private ConsultationService service;

    @BeforeEach
    void setUp() {
        TestCatalog.stub(categoryRepository, packageRepository, consultantRepository, bookingDetailRepository);
        service = new ConsultationService(categoryRepository, packageRepository, consultantRepository,
                bookingDetailRepository);
    }

    @Test
    void featuredPackagesOnlyContainActiveItemsAndRespectLimit() {
        var featured = service.findFeaturedPackages(3);

        assertEquals(3, featured.size());
        assertTrue(featured.stream().allMatch(p -> Boolean.TRUE.equals(p.getActive())));
    }

    @Test
    void mostBookedPackageComesFirst() {
        var featured = service.findFeaturedPackages(3);

        assertEquals(2, featured.get(0).getId());
        verify(packageRepository).searchOrderByPopularity(isNull(), isNull(), isNull(), isNull(), eq(true),
                any(Pageable.class));
    }

    @Test
    void featuredConsultantsExcludeInactiveOnesAndFollowBookingCount() {
        var featured = service.findFeaturedConsultants(10);

        assertTrue(featured.stream().allMatch(c -> Boolean.TRUE.equals(c.getActive())));
        assertTrue(featured.stream().noneMatch(c -> c.getId() == 5));
        assertEquals(List.of(2, 1, 3, 4), featured.stream().map(c -> c.getId()).toList());
    }

    @Test
    void searchByKeywordTrimsAndIgnoresCase() {
        var result = service.searchByKeyword("  CV  ");

        assertEquals(1, result.size());
        assertEquals(3, result.get(0).getId());
        verify(packageRepository).search(eq("CV"), isNull(), isNull(), isNull(), eq(true), any(Pageable.class));
    }

    @Test
    void priceRangeIsInclusive() {
        var result = service.findByPriceRange(350000.0, 400000.0);

        assertEquals(2, result.size());
    }

    @Test
    void blankKeywordAndCategoryBecomeNull() {
        service.searchPackages("   ", "", null, null, null, 1);

        verify(packageRepository).search(isNull(), isNull(), isNull(), isNull(), eq(true), any(Pageable.class));
    }

    @Test
    void searchPackagesUsesSixPerPageAndOneBasedPage() {
        var pageable = ArgumentCaptor.forClass(Pageable.class);

        service.searchPackages(null, null, null, null, null, 1);

        verify(packageRepository).search(isNull(), isNull(), isNull(), isNull(), eq(true), pageable.capture());
        assertEquals(0, pageable.getValue().getPageNumber());
        assertEquals(ConsultationService.PAGE_SIZE, pageable.getValue().getPageSize());
        assertEquals(6, ConsultationService.PAGE_SIZE);
    }

    @Test
    void pageBelowOneFallsBackToFirstPage() {
        var page = service.searchPackages(null, null, null, null, null, -3);

        assertEquals(0, page.getNumber());
    }

    @Test
    void pageBeyondLastIsClampedToLastPage() {
        TestCatalog.stub(categoryRepository, packageRepository, consultantRepository, bookingDetailRepository,
                manyPackages(13));

        var page = service.searchPackages(null, null, null, null, null, 10);

        assertEquals(2, page.getNumber());
        assertEquals(3, page.getTotalPages());
        assertEquals(13, page.getTotalElements());
        assertEquals(1, page.getContent().size());
    }

    @Test
    void sortKeysMapToRepositorySort() {
        assertEquals(Sort.by(Sort.Order.asc("price"), Sort.Order.asc("id")), sortFor("price-asc"));
        assertEquals(Sort.by(Sort.Order.desc("price"), Sort.Order.asc("id")), sortFor("price-desc"));
        assertEquals(Sort.by(Sort.Order.asc("name"), Sort.Order.asc("id")), sortFor("name-asc"));
        assertEquals(Sort.by(Sort.Order.desc("name"), Sort.Order.asc("id")), sortFor("name-desc"));
        assertEquals(Sort.by(Sort.Order.desc("id")), sortFor("newest"));
        assertEquals(Sort.by(Sort.Order.asc("id")), sortFor("khong-hop-le"));
    }

    @Test
    void popularSortUsesPopularityQuery() {
        var page = service.searchPackages(null, null, null, null, "popular", 1);

        assertEquals(List.of(2, 3, 5, 1, 4, 6), page.getContent().stream().map(ConsultationPackage::getId).toList());
        verify(packageRepository, never()).search(any(), any(), any(), any(), any(), any(Pageable.class));
    }

    @Test
    void relatedPackagesExcludeCurrentAndRespectLimit() {
        var related = service.findRelatedPackages("CAREER", 2, 3);

        assertEquals(List.of(6), related.stream().map(ConsultationPackage::getId).toList());
    }

    @Test
    void inactivePackageIsNotFound() {
        assertTrue(service.findPackageById(7).isEmpty());
        assertTrue(service.findPackageById(null).isEmpty());
    }

    @Test
    void consultantLookupHandlesNullId() {
        assertTrue(service.findConsultantById(null).isEmpty());
        assertTrue(service.isActiveConsultant(2));
        assertFalse(service.isActiveConsultant(5));
    }

    @Test
    void saveBookingIncreasesCount() {
        var form = new BookingForm();
        form.setConsultationPackageId(1);
        form.setConsultantId(4);
        form.setFullName("Nguyễn Văn A");

        var saved = service.saveBooking(form, null, null);

        assertEquals(18, service.countBookings());
        assertEquals(BookingStatus.NEW, saved.getStatus());
        assertEquals(18L, saved.getId());
    }

    @Test
    void countsMatchSeedData() {
        assertEquals(6, service.countActivePackages());
        assertEquals(17, service.countBookings());
        verify(packageRepository, times(1)).countByActive(true);
    }

    private Sort sortFor(String key) {
        var pageable = ArgumentCaptor.forClass(Pageable.class);
        clearInvocations(packageRepository);
        service.searchPackages(null, null, null, null, key, 1);
        verify(packageRepository).search(any(), any(), any(), any(), any(), pageable.capture());
        return pageable.getValue().getSort();
    }

    private static List<ConsultationPackage> manyPackages(int count) {
        List<ConsultationPackage> list = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            list.add(TestCatalog.pkg(i, "Goi " + i, "STUDY", 100000.0 * i, 60, 1, true));
        }
        return list;
    }
}
