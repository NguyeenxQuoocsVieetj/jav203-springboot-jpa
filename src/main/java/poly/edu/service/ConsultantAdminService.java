package poly.edu.service;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import poly.edu.dto.ConsultantForm;
import poly.edu.entity.Consultant;
import poly.edu.repository.BookingDetailRepository;
import poly.edu.repository.ConsultantRepository;
import poly.edu.repository.ConsultationPackageRepository;

@Service
@RequiredArgsConstructor
public class ConsultantAdminService {

    public enum SaveResult {
        SAVED, NOT_FOUND, DUPLICATE_EMAIL
    }

    public enum ToggleResult {
        LOCKED, UNLOCKED, NOT_FOUND
    }

    public enum DeleteResult {
        DELETED, NOT_FOUND, HAS_BOOKINGS, DEFAULT_OF_PACKAGES
    }

    private final ConsultantRepository consultantRepository;
    private final BookingDetailRepository bookingDetailRepository;
    private final ConsultationPackageRepository packageRepository;

    @Transactional(readOnly = true)
    public List<Consultant> search(String specialty) {
        return consultantRepository.filterBySpecialty(blankToNull(specialty), Sort.by("id"));
    }

    @Transactional(readOnly = true)
    public List<String> specialties() {
        return consultantRepository.findDistinctSpecialties();
    }

    @Transactional(readOnly = true)
    public Optional<ConsultantForm> findForm(Integer id) {
        if (id == null) {
            return Optional.empty();
        }
        return consultantRepository.findById(id).map(c -> {
            ConsultantForm form = new ConsultantForm();
            form.setId(c.getId());
            form.setFullName(c.getFullName());
            form.setEmail(c.getEmail());
            form.setSpecialty(c.getSpecialty());
            form.setActive(c.getActive());
            return form;
        });
    }

    @Transactional
    public SaveResult create(ConsultantForm form) {
        String email = blankToNull(form.getEmail());
        if (email != null && consultantRepository.existsByEmailIgnoreCase(email)) {
            return SaveResult.DUPLICATE_EMAIL;
        }
        consultantRepository.save(apply(new Consultant(), form, email));
        return SaveResult.SAVED;
    }

    @Transactional
    public SaveResult update(ConsultantForm form) {
        Optional<Consultant> existing = form.getId() == null ? Optional.empty()
                : consultantRepository.findById(form.getId());
        if (existing.isEmpty()) {
            return SaveResult.NOT_FOUND;
        }
        String email = blankToNull(form.getEmail());
        if (email != null && consultantRepository.existsByEmailIgnoreCaseAndIdNot(email, form.getId())) {
            return SaveResult.DUPLICATE_EMAIL;
        }
        consultantRepository.save(apply(existing.get(), form, email));
        return SaveResult.SAVED;
    }

    @Transactional
    public ToggleResult toggleActive(Integer id) {
        Optional<Consultant> consultant = id == null ? Optional.empty() : consultantRepository.findById(id);
        if (consultant.isEmpty()) {
            return ToggleResult.NOT_FOUND;
        }
        boolean nowActive = !Boolean.TRUE.equals(consultant.get().getActive());
        consultant.get().setActive(nowActive);
        consultantRepository.save(consultant.get());
        return nowActive ? ToggleResult.UNLOCKED : ToggleResult.LOCKED;
    }

    @Transactional
    public DeleteResult delete(Integer id) {
        if (id == null || !consultantRepository.existsById(id)) {
            return DeleteResult.NOT_FOUND;
        }
        if (bookingDetailRepository.existsByConsultant_Id(id)) {
            return DeleteResult.HAS_BOOKINGS;
        }
        if (packageRepository.existsByConsultantId(id)) {
            return DeleteResult.DEFAULT_OF_PACKAGES;
        }
        consultantRepository.deleteById(id);
        return DeleteResult.DELETED;
    }

    private Consultant apply(Consultant target, ConsultantForm form, String email) {
        target.setFullName(form.getFullName().trim());
        target.setEmail(email);
        target.setSpecialty(blankToNull(form.getSpecialty()));
        target.setActive(Boolean.TRUE.equals(form.getActive()));
        return target;
    }

    private String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
