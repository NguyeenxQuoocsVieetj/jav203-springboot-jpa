package poly.edu.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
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
import org.springframework.mock.web.MockMultipartFile;

import poly.edu.dto.PackageForm;
import poly.edu.entity.ConsultationCategory;
import poly.edu.entity.ConsultationPackage;
import poly.edu.repository.BookingDetailRepository;
import poly.edu.repository.ConsultantRepository;
import poly.edu.repository.ConsultationCategoryRepository;
import poly.edu.repository.ConsultationPackageRepository;
import poly.edu.service.PackageAdminService.DeleteResult;
import poly.edu.service.PackageAdminService.SaveResult;

@ExtendWith(MockitoExtension.class)
class PackageAdminServiceTest {

    @Mock
    private ConsultationPackageRepository packageRepository;

    @Mock
    private ConsultationCategoryRepository categoryRepository;

    @Mock
    private ConsultantRepository consultantRepository;

    @Mock
    private BookingDetailRepository bookingDetailRepository;

    @Mock
    private ImageStorageService imageStorageService;

    @InjectMocks
    private PackageAdminService service;

    private PackageForm form() {
        PackageForm form = new PackageForm();
        form.setName("  Gói mới  ");
        form.setCategoryId("STUDY");
        form.setPrice(450000.0);
        form.setDuration(60);
        form.setDescription("   ");
        form.setActive(true);
        form.setConsultantId(2);
        return form;
    }

    private ConsultationPackage existing() {
        return ConsultationPackage.builder().id(5).name("Cũ").price(1.0).duration(30).active(true)
                .image("/media/images/old.png").build();
    }

    @Test
    void unknownSortFallsBackToDefault() {
        assertEquals("id-asc", service.normalizeSort("name; DROP TABLE"));
        assertEquals("price-desc", service.normalizeSort(" price-desc "));
        assertEquals("id-asc", service.normalizeSort(null));
    }

    @Test
    void searchPassesFiltersAndPageSizeSix() {
        when(packageRepository.search(eq("web"), eq("STUDY"), isNull(), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(existing()), PageRequest.of(1, 6), 8));

        Page<ConsultationPackage> page = service.search(" web ", "STUDY", "price-asc", 2);

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(packageRepository).search(eq("web"), eq("STUDY"), isNull(), isNull(), isNull(), pageable.capture());
        assertEquals(1, pageable.getValue().getPageNumber());
        assertEquals(6, pageable.getValue().getPageSize());
        assertEquals("price: ASC,id: ASC", pageable.getValue().getSort().toString());
        assertEquals(1, page.getContent().size());
    }

    @Test
    void searchClampsPageBeyondLastPage() {
        when(packageRepository.search(isNull(), isNull(), isNull(), isNull(), isNull(),
                eq(PageRequest.of(9, 6, org.springframework.data.domain.Sort.by("id")))))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(9, 6), 8));
        when(packageRepository.search(isNull(), isNull(), isNull(), isNull(), isNull(),
                eq(PageRequest.of(1, 6, org.springframework.data.domain.Sort.by("id")))))
                .thenReturn(new PageImpl<>(List.of(existing()), PageRequest.of(1, 6), 8));

        Page<ConsultationPackage> page = service.search(null, null, null, 10);

        assertEquals(1, page.getNumber());
    }

    @Test
    void createSavesTrimmedPackageWithCategoryAndUploadedImage() throws IOException {
        MockMultipartFile image = new MockMultipartFile("image", "a.png", "image/png", "x".getBytes());
        PackageForm form = form();
        form.setImage(image);
        when(categoryRepository.findById("STUDY")).thenReturn(Optional.of(new ConsultationCategory("STUDY", "Học")));
        when(consultantRepository.existsById(2)).thenReturn(true);
        when(imageStorageService.isAllowed(image)).thenReturn(true);
        when(imageStorageService.store(image)).thenReturn("/media/images/new.png");

        assertEquals(SaveResult.SAVED, service.create(form));

        ArgumentCaptor<ConsultationPackage> saved = ArgumentCaptor.forClass(ConsultationPackage.class);
        verify(packageRepository).save(saved.capture());
        ConsultationPackage pkg = saved.getValue();
        assertEquals("Gói mới", pkg.getName());
        assertEquals("STUDY", pkg.getCategory().getId());
        assertNull(pkg.getDescription());
        assertEquals("/media/images/new.png", pkg.getImage());
        assertEquals(2, pkg.getConsultantId());
    }

    @Test
    void createRejectsUnknownCategoryAndConsultant() throws IOException {
        when(categoryRepository.findById("STUDY")).thenReturn(Optional.empty());

        assertEquals(SaveResult.CATEGORY_NOT_FOUND, service.create(form()));

        when(categoryRepository.findById("STUDY")).thenReturn(Optional.of(new ConsultationCategory("STUDY", "Học")));
        when(consultantRepository.existsById(2)).thenReturn(false);

        assertEquals(SaveResult.CONSULTANT_NOT_FOUND, service.create(form()));
        verify(packageRepository, never()).save(any());
    }

    @Test
    void createRejectsDisallowedImage() throws IOException {
        MockMultipartFile image = new MockMultipartFile("image", "a.exe", "application/octet-stream", "x".getBytes());
        PackageForm form = form();
        form.setImage(image);
        when(categoryRepository.findById("STUDY")).thenReturn(Optional.of(new ConsultationCategory("STUDY", "Học")));
        when(consultantRepository.existsById(2)).thenReturn(true);
        when(imageStorageService.isAllowed(image)).thenReturn(false);

        assertEquals(SaveResult.IMAGE_REJECTED, service.create(form));
        verify(imageStorageService, never()).store(any());
        verify(packageRepository, never()).save(any());
    }

    @Test
    void updateKeepsOldImageWhenNoNewFileAndReplacesItOtherwise() throws IOException {
        ConsultationPackage pkg = existing();
        PackageForm form = form();
        form.setId(5);
        when(packageRepository.findById(5)).thenReturn(Optional.of(pkg));
        when(categoryRepository.findById("STUDY")).thenReturn(Optional.of(new ConsultationCategory("STUDY", "Học")));
        when(consultantRepository.existsById(2)).thenReturn(true);

        assertEquals(SaveResult.SAVED, service.update(form));
        assertEquals("/media/images/old.png", pkg.getImage());
        verify(imageStorageService, never()).deleteQuietly(any());

        MockMultipartFile image = new MockMultipartFile("image", "b.jpg", "image/jpeg", "x".getBytes());
        form.setImage(image);
        when(imageStorageService.isAllowed(image)).thenReturn(true);
        when(imageStorageService.store(image)).thenReturn("/media/images/b.jpg");

        assertEquals(SaveResult.SAVED, service.update(form));
        assertEquals("/media/images/b.jpg", pkg.getImage());
        verify(imageStorageService).deleteQuietly("/media/images/old.png");
    }

    @Test
    void updateOfMissingPackageIsNotFound() throws IOException {
        PackageForm form = form();
        form.setId(99);
        when(packageRepository.findById(99)).thenReturn(Optional.empty());

        assertEquals(SaveResult.NOT_FOUND, service.update(form));
        assertEquals(SaveResult.NOT_FOUND, service.update(form()));
    }

    @Test
    void deleteIsBlockedWhenPackageHasBookings() {
        when(packageRepository.findById(5)).thenReturn(Optional.of(existing()));
        when(bookingDetailRepository.existsByConsultationPackage_Id(5)).thenReturn(true);

        assertEquals(DeleteResult.HAS_BOOKINGS, service.delete(5));
        verify(packageRepository, never()).deleteById(any());
        verify(imageStorageService, never()).deleteQuietly(any());
    }

    @Test
    void deleteRemovesPackageAndItsImage() {
        when(packageRepository.findById(5)).thenReturn(Optional.of(existing()));
        when(bookingDetailRepository.existsByConsultationPackage_Id(5)).thenReturn(false);

        assertEquals(DeleteResult.DELETED, service.delete(5));
        verify(packageRepository).deleteById(5);
        verify(imageStorageService).deleteQuietly("/media/images/old.png");
    }

    @Test
    void deleteOfMissingPackageIsNotFound() {
        when(packageRepository.findById(99)).thenReturn(Optional.empty());

        assertEquals(DeleteResult.NOT_FOUND, service.delete(99));
        assertTrue(service.findForm(null).isEmpty());
    }
}
