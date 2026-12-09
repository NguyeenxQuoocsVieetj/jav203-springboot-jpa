package poly.edu.service;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import lombok.RequiredArgsConstructor;
import poly.edu.dto.PackageForm;
import poly.edu.entity.Consultant;
import poly.edu.entity.ConsultationCategory;
import poly.edu.entity.ConsultationPackage;
import poly.edu.repository.BookingDetailRepository;
import poly.edu.repository.ConsultantRepository;
import poly.edu.repository.ConsultationCategoryRepository;
import poly.edu.repository.ConsultationPackageRepository;

@Service
@RequiredArgsConstructor
public class PackageAdminService {

    public static final int PAGE_SIZE = 6;
    public static final String SORT_DEFAULT = "id-asc";
    public static final List<String> SORT_OPTIONS = List.of(SORT_DEFAULT, "id-desc", "name-asc", "name-desc",
            "price-asc", "price-desc");

    public enum SaveResult {
        SAVED, NOT_FOUND, CATEGORY_NOT_FOUND, CONSULTANT_NOT_FOUND, IMAGE_REJECTED
    }

    public enum DeleteResult {
        DELETED, NOT_FOUND, HAS_BOOKINGS
    }

    private final ConsultationPackageRepository packageRepository;
    private final ConsultationCategoryRepository categoryRepository;
    private final ConsultantRepository consultantRepository;
    private final BookingDetailRepository bookingDetailRepository;
    private final ImageStorageService imageStorageService;

    public String normalizeSort(String sort) {
        return sort != null && SORT_OPTIONS.contains(sort.trim()) ? sort.trim() : SORT_DEFAULT;
    }

    @Transactional(readOnly = true)
    public Page<ConsultationPackage> search(String keyword, String categoryId, String sort, int page) {
        String normalizedKeyword = blankToNull(keyword);
        String normalizedCategory = blankToNull(categoryId);
        Sort order = toSort(normalizeSort(sort));
        int pageIndex = Math.max(page, 1) - 1;
        Page<ConsultationPackage> result = packageRepository.search(normalizedKeyword, normalizedCategory, null, null,
                null, PageRequest.of(pageIndex, PAGE_SIZE, order));
        if (pageIndex > 0 && result.getTotalPages() > 0 && pageIndex >= result.getTotalPages()) {
            result = packageRepository.search(normalizedKeyword, normalizedCategory, null, null, null,
                    PageRequest.of(result.getTotalPages() - 1, PAGE_SIZE, order));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public Optional<PackageForm> findForm(Integer id) {
        if (id == null) {
            return Optional.empty();
        }
        return packageRepository.findById(id).map(p -> {
            PackageForm form = new PackageForm();
            form.setId(p.getId());
            form.setName(p.getName());
            form.setCategoryId(p.getCategoryId());
            form.setPrice(p.getPrice());
            form.setDuration(p.getDuration());
            form.setDescription(p.getDescription());
            form.setActive(p.getActive());
            form.setConsultantId(p.getConsultantId());
            form.setCurrentImage(p.getImage());
            return form;
        });
    }

    @Transactional(readOnly = true)
    public Optional<String> findCurrentImage(Integer id) {
        if (id == null) {
            return Optional.empty();
        }
        return packageRepository.findById(id).map(ConsultationPackage::getImage);
    }

    @Transactional(readOnly = true)
    public Map<String, String> categoryNames() {
        return categoryRepository.findAll().stream()
                .collect(Collectors.toMap(ConsultationCategory::getId, ConsultationCategory::getName));
    }

    @Transactional(readOnly = true)
    public List<ConsultationCategory> categories() {
        return categoryRepository.findAll(Sort.by("name"));
    }

    @Transactional(readOnly = true)
    public List<Consultant> consultants() {
        return consultantRepository.findAll(Sort.by("id"));
    }

    @Transactional(readOnly = true)
    public Map<Integer, String> consultantNames() {
        return consultantRepository.findAll().stream()
                .collect(Collectors.toMap(Consultant::getId, Consultant::getFullName, (a, b) -> a));
    }

    @Transactional
    public SaveResult create(PackageForm form) throws IOException {
        return save(new ConsultationPackage(), form);
    }

    @Transactional
    public SaveResult update(PackageForm form) throws IOException {
        Optional<ConsultationPackage> existing = form.getId() == null ? Optional.empty()
                : packageRepository.findById(form.getId());
        if (existing.isEmpty()) {
            return SaveResult.NOT_FOUND;
        }
        return save(existing.get(), form);
    }

    @Transactional
    public DeleteResult delete(Integer id) {
        Optional<ConsultationPackage> pkg = id == null ? Optional.empty() : packageRepository.findById(id);
        if (pkg.isEmpty()) {
            return DeleteResult.NOT_FOUND;
        }
        if (bookingDetailRepository.existsByConsultationPackage_Id(id)) {
            return DeleteResult.HAS_BOOKINGS;
        }
        String image = pkg.get().getImage();
        packageRepository.deleteById(id);
        imageStorageService.deleteQuietly(image);
        return DeleteResult.DELETED;
    }

    private SaveResult save(ConsultationPackage target, PackageForm form) throws IOException {
        Optional<ConsultationCategory> category = categoryRepository.findById(form.getCategoryId());
        if (category.isEmpty()) {
            return SaveResult.CATEGORY_NOT_FOUND;
        }
        if (form.getConsultantId() != null && !consultantRepository.existsById(form.getConsultantId())) {
            return SaveResult.CONSULTANT_NOT_FOUND;
        }
        MultipartFile image = form.getImage();
        boolean hasNewImage = image != null && !image.isEmpty();
        if (hasNewImage && !imageStorageService.isAllowed(image)) {
            return SaveResult.IMAGE_REJECTED;
        }

        String oldImage = target.getImage();
        target.setName(form.getName().trim());
        target.setCategory(category.get());
        target.setPrice(form.getPrice());
        target.setDuration(form.getDuration());
        target.setDescription(blankToNull(form.getDescription()));
        target.setActive(Boolean.TRUE.equals(form.getActive()));
        target.setConsultantId(form.getConsultantId());
        if (hasNewImage) {
            target.setImage(imageStorageService.store(image));
        }
        packageRepository.save(target);
        if (hasNewImage) {
            imageStorageService.deleteQuietly(oldImage);
        }
        return SaveResult.SAVED;
    }

    private Sort toSort(String key) {
        return switch (key) {
            case "id-desc" -> Sort.by(Sort.Order.desc("id"));
            case "name-asc" -> Sort.by(Sort.Order.asc("name"), Sort.Order.asc("id"));
            case "name-desc" -> Sort.by(Sort.Order.desc("name"), Sort.Order.asc("id"));
            case "price-asc" -> Sort.by(Sort.Order.asc("price"), Sort.Order.asc("id"));
            case "price-desc" -> Sort.by(Sort.Order.desc("price"), Sort.Order.asc("id"));
            default -> Sort.by(Sort.Order.asc("id"));
        };
    }

    private String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
