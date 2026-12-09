package poly.edu.service;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import poly.edu.dto.CategoryForm;
import poly.edu.entity.ConsultationCategory;
import poly.edu.repository.ConsultationCategoryRepository;
import poly.edu.repository.ConsultationPackageRepository;

@Service
@RequiredArgsConstructor
public class CategoryAdminService {

    public enum SaveResult {
        SAVED, DUPLICATE_ID, NOT_FOUND
    }

    public enum DeleteResult {
        DELETED, NOT_FOUND, HAS_PACKAGES
    }

    public record CategoryRow(String id, String name, long packageCount) {
    }

    private final ConsultationCategoryRepository categoryRepository;
    private final ConsultationPackageRepository packageRepository;

    @Transactional(readOnly = true)
    public List<CategoryRow> findRows() {
        return categoryRepository.findAll(Sort.by("id")).stream()
                .map(c -> new CategoryRow(c.getId(), c.getName(), packageRepository.countByCategory_Id(c.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public Optional<CategoryForm> findForm(String id) {
        if (id == null) {
            return Optional.empty();
        }
        return categoryRepository.findById(id).map(c -> new CategoryForm(c.getId(), c.getName()));
    }

    @Transactional
    public SaveResult create(CategoryForm form) {
        String id = form.getId().trim();
        if (categoryRepository.existsById(id)) {
            return SaveResult.DUPLICATE_ID;
        }
        categoryRepository.save(new ConsultationCategory(id, form.getName().trim()));
        return SaveResult.SAVED;
    }

    @Transactional
    public SaveResult update(CategoryForm form) {
        Optional<ConsultationCategory> category = form.getId() == null ? Optional.empty()
                : categoryRepository.findById(form.getId().trim());
        if (category.isEmpty()) {
            return SaveResult.NOT_FOUND;
        }
        category.get().setName(form.getName().trim());
        categoryRepository.save(category.get());
        return SaveResult.SAVED;
    }

    @Transactional
    public DeleteResult delete(String id) {
        if (id == null || !categoryRepository.existsById(id)) {
            return DeleteResult.NOT_FOUND;
        }
        if (packageRepository.countByCategory_Id(id) > 0) {
            return DeleteResult.HAS_PACKAGES;
        }
        categoryRepository.deleteById(id);
        return DeleteResult.DELETED;
    }
}
