package poly.edu.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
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

import poly.edu.dto.CategoryForm;
import poly.edu.entity.ConsultationCategory;
import poly.edu.repository.ConsultationCategoryRepository;
import poly.edu.repository.ConsultationPackageRepository;
import poly.edu.service.CategoryAdminService.CategoryRow;
import poly.edu.service.CategoryAdminService.DeleteResult;
import poly.edu.service.CategoryAdminService.SaveResult;

@ExtendWith(MockitoExtension.class)
class CategoryAdminServiceTest {

    @Mock
    private ConsultationCategoryRepository categoryRepository;

    @Mock
    private ConsultationPackageRepository packageRepository;

    @InjectMocks
    private CategoryAdminService service;

    @Test
    void rowsCarryPackageCounts() {
        when(categoryRepository.findAll(any(Sort.class))).thenReturn(List.of(
                new ConsultationCategory("STUDY", "Tư vấn học tập"),
                new ConsultationCategory("SKILL", "Kỹ năng")));
        when(packageRepository.countByCategory_Id("STUDY")).thenReturn(2L);
        when(packageRepository.countByCategory_Id("SKILL")).thenReturn(0L);

        List<CategoryRow> rows = service.findRows();

        assertEquals(2, rows.size());
        assertEquals(2L, rows.get(0).packageCount());
        assertEquals(0L, rows.get(1).packageCount());
    }

    @Test
    void createSavesTrimmedCategory() {
        when(categoryRepository.existsById("NEW")).thenReturn(false);

        assertEquals(SaveResult.SAVED, service.create(new CategoryForm(" NEW ", " Loại mới ")));

        ArgumentCaptor<ConsultationCategory> saved = ArgumentCaptor.forClass(ConsultationCategory.class);
        verify(categoryRepository).save(saved.capture());
        assertEquals("NEW", saved.getValue().getId());
        assertEquals("Loại mới", saved.getValue().getName());
    }

    @Test
    void createRejectsDuplicateId() {
        when(categoryRepository.existsById("STUDY")).thenReturn(true);

        assertEquals(SaveResult.DUPLICATE_ID, service.create(new CategoryForm("STUDY", "Trùng")));
        verify(categoryRepository, never()).save(any());
    }

    @Test
    void updateChangesNameOnly() {
        ConsultationCategory existing = new ConsultationCategory("STUDY", "Cũ");
        when(categoryRepository.findById("STUDY")).thenReturn(Optional.of(existing));

        assertEquals(SaveResult.SAVED, service.update(new CategoryForm("STUDY", "Tên mới")));
        assertEquals("Tên mới", existing.getName());
        verify(categoryRepository).save(existing);
    }

    @Test
    void updateOfMissingCategoryIsNotFound() {
        when(categoryRepository.findById("NONE")).thenReturn(Optional.empty());

        assertEquals(SaveResult.NOT_FOUND, service.update(new CategoryForm("NONE", "x")));
        verify(categoryRepository, never()).save(any());
    }

    @Test
    void deleteIsBlockedWhenCategoryHasPackages() {
        when(categoryRepository.existsById("STUDY")).thenReturn(true);
        when(packageRepository.countByCategory_Id("STUDY")).thenReturn(2L);

        assertEquals(DeleteResult.HAS_PACKAGES, service.delete("STUDY"));
        verify(categoryRepository, never()).deleteById(any());
    }

    @Test
    void deleteRemovesEmptyCategory() {
        when(categoryRepository.existsById("SKILL")).thenReturn(true);
        when(packageRepository.countByCategory_Id("SKILL")).thenReturn(0L);

        assertEquals(DeleteResult.DELETED, service.delete("SKILL"));
        verify(categoryRepository).deleteById("SKILL");
    }

    @Test
    void deleteOfMissingCategoryIsNotFound() {
        when(categoryRepository.existsById("NONE")).thenReturn(false);

        assertEquals(DeleteResult.NOT_FOUND, service.delete("NONE"));
        assertTrue(service.findForm(null).isEmpty());
    }
}
