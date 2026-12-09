package poly.edu.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;

import poly.edu.dto.ConsultantForm;
import poly.edu.entity.Consultant;
import poly.edu.repository.BookingDetailRepository;
import poly.edu.repository.ConsultantRepository;
import poly.edu.repository.ConsultationPackageRepository;
import poly.edu.service.ConsultantAdminService.DeleteResult;
import poly.edu.service.ConsultantAdminService.SaveResult;
import poly.edu.service.ConsultantAdminService.ToggleResult;

@ExtendWith(MockitoExtension.class)
class ConsultantAdminServiceTest {

    @Mock
    private ConsultantRepository consultantRepository;

    @Mock
    private BookingDetailRepository bookingDetailRepository;

    @Mock
    private ConsultationPackageRepository packageRepository;

    @InjectMocks
    private ConsultantAdminService service;

    private ConsultantForm form() {
        ConsultantForm form = new ConsultantForm();
        form.setFullName("  Nguyễn Minh Anh ");
        form.setEmail(" Anh@Example.com ");
        form.setSpecialty("  ");
        form.setActive(true);
        return form;
    }

    @Test
    void searchPassesTrimmedSpecialtyOrNull() {
        when(consultantRepository.filterBySpecialty(any(), any(Sort.class))).thenReturn(List.of());

        service.search("  lập trình ");
        service.search("   ");

        verify(consultantRepository).filterBySpecialty(org.mockito.ArgumentMatchers.eq("lập trình"), any(Sort.class));
        verify(consultantRepository).filterBySpecialty(isNull(), any(Sort.class));
    }

    @Test
    void createSavesTrimmedValuesAndBlankSpecialtyBecomesNull() {
        when(consultantRepository.existsByEmailIgnoreCase("Anh@Example.com")).thenReturn(false);

        assertEquals(SaveResult.SAVED, service.create(form()));

        ArgumentCaptor<Consultant> saved = ArgumentCaptor.forClass(Consultant.class);
        verify(consultantRepository).save(saved.capture());
        assertEquals("Nguyễn Minh Anh", saved.getValue().getFullName());
        assertEquals("Anh@Example.com", saved.getValue().getEmail());
        assertNull(saved.getValue().getSpecialty());
        assertTrue(saved.getValue().getActive());
    }

    @Test
    void createAllowsEmptyEmailWithoutDuplicateCheck() {
        ConsultantForm form = form();
        form.setEmail("  ");

        assertEquals(SaveResult.SAVED, service.create(form));
        verify(consultantRepository, never()).existsByEmailIgnoreCase(any());
    }

    @Test
    void createBlocksDuplicateEmail() {
        when(consultantRepository.existsByEmailIgnoreCase("Anh@Example.com")).thenReturn(true);

        assertEquals(SaveResult.DUPLICATE_EMAIL, service.create(form()));
        verify(consultantRepository, never()).save(any());
    }

    @Test
    void updateBlocksEmailOfAnotherConsultantButNotItsOwn() {
        ConsultantForm form = form();
        form.setId(4);
        Consultant existing = Consultant.builder().id(4).fullName("Cũ").active(true).build();
        when(consultantRepository.findById(4)).thenReturn(Optional.of(existing));
        when(consultantRepository.existsByEmailIgnoreCaseAndIdNot("Anh@Example.com", 4)).thenReturn(true);

        assertEquals(SaveResult.DUPLICATE_EMAIL, service.update(form));
        verify(consultantRepository, never()).save(any());

        when(consultantRepository.existsByEmailIgnoreCaseAndIdNot("Anh@Example.com", 4)).thenReturn(false);

        assertEquals(SaveResult.SAVED, service.update(form));
        assertEquals("Nguyễn Minh Anh", existing.getFullName());
    }

    @Test
    void updateOfMissingConsultantIsNotFound() {
        ConsultantForm form = form();
        form.setId(99);
        when(consultantRepository.findById(99)).thenReturn(Optional.empty());

        assertEquals(SaveResult.NOT_FOUND, service.update(form));
        assertEquals(SaveResult.NOT_FOUND, service.update(form()));
    }

    @Test
    void toggleFlipsActiveFlag() {
        Consultant consultant = Consultant.builder().id(2).active(true).build();
        when(consultantRepository.findById(2)).thenReturn(Optional.of(consultant));

        assertEquals(ToggleResult.LOCKED, service.toggleActive(2));
        assertFalse(consultant.getActive());
        assertEquals(ToggleResult.UNLOCKED, service.toggleActive(2));
        assertTrue(consultant.getActive());
        when(consultantRepository.findById(9)).thenReturn(Optional.empty());
        assertEquals(ToggleResult.NOT_FOUND, service.toggleActive(9));
    }

    @Test
    void deleteIsBlockedByBookingsThenByDefaultPackages() {
        when(consultantRepository.existsById(2)).thenReturn(true);
        when(bookingDetailRepository.existsByConsultant_Id(2)).thenReturn(true);

        assertEquals(DeleteResult.HAS_BOOKINGS, service.delete(2));

        when(bookingDetailRepository.existsByConsultant_Id(2)).thenReturn(false);
        when(packageRepository.existsByConsultantId(2)).thenReturn(true);

        assertEquals(DeleteResult.DEFAULT_OF_PACKAGES, service.delete(2));
        verify(consultantRepository, never()).deleteById(any());
    }

    @Test
    void deleteRemovesFreeConsultant() {
        when(consultantRepository.existsById(3)).thenReturn(true);
        when(bookingDetailRepository.existsByConsultant_Id(3)).thenReturn(false);
        when(packageRepository.existsByConsultantId(3)).thenReturn(false);

        assertEquals(DeleteResult.DELETED, service.delete(3));
        verify(consultantRepository).deleteById(3);
        when(consultantRepository.existsById(9)).thenReturn(false);
        assertEquals(DeleteResult.NOT_FOUND, service.delete(9));
    }
}
