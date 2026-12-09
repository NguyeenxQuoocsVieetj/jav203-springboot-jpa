package poly.edu.service;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import poly.edu.dto.AccountAdminForm;
import poly.edu.entity.Account;
import poly.edu.entity.Enum.AccountRole;
import poly.edu.repository.AccountRepository;
import poly.edu.repository.BookingRepository;

@Service
@RequiredArgsConstructor
public class AccountAdminService {

    public enum SaveResult {
        SAVED, NOT_FOUND, DUPLICATE_USERNAME, PASSWORD_REQUIRED, SELF_PROTECTED
    }

    public enum ToggleResult {
        LOCKED, UNLOCKED, NOT_FOUND, SELF_PROTECTED
    }

    public enum DeleteResult {
        DELETED, NOT_FOUND, SELF_PROTECTED, HAS_BOOKINGS
    }

    private final AccountRepository accountRepository;
    private final BookingRepository bookingRepository;
    private final AccountService accountService;

    @Transactional(readOnly = true)
    public List<Account> search(String keyword, AccountRole role, Boolean active) {
        return accountRepository.search(blankToNull(keyword), role, active, Sort.by("username"));
    }

    @Transactional(readOnly = true)
    public Optional<AccountAdminForm> findForm(String username) {
        if (username == null) {
            return Optional.empty();
        }
        return accountRepository.findById(username).map(a -> {
            AccountAdminForm form = new AccountAdminForm();
            form.setUsername(a.getUsername());
            form.setFullname(a.getFullname());
            form.setEmail(a.getEmail());
            form.setRole(a.getRole());
            form.setActive(a.getActive());
            return form;
        });
    }

    @Transactional
    public SaveResult create(AccountAdminForm form) {
        String username = form.getUsername().trim();
        if (accountRepository.existsById(username)) {
            return SaveResult.DUPLICATE_USERNAME;
        }
        if (form.getPassword() == null || form.getPassword().isBlank()) {
            return SaveResult.PASSWORD_REQUIRED;
        }
        accountRepository.save(Account.builder()
                .username(username)
                .password(accountService.encodePassword(form.getPassword()))
                .fullname(form.getFullname().trim())
                .email(form.getEmail().trim())
                .role(form.getRole())
                .active(Boolean.TRUE.equals(form.getActive()))
                .build());
        return SaveResult.SAVED;
    }

    @Transactional
    public SaveResult update(AccountAdminForm form, String currentUsername) {
        Optional<Account> existing = form.getUsername() == null ? Optional.empty()
                : accountRepository.findById(form.getUsername().trim());
        if (existing.isEmpty()) {
            return SaveResult.NOT_FOUND;
        }
        Account account = existing.get();
        boolean self = account.getUsername().equals(currentUsername);
        if (self && (form.getRole() != account.getRole() || !Boolean.TRUE.equals(form.getActive()))) {
            return SaveResult.SELF_PROTECTED;
        }
        account.setFullname(form.getFullname().trim());
        account.setEmail(form.getEmail().trim());
        account.setRole(form.getRole());
        account.setActive(Boolean.TRUE.equals(form.getActive()));
        if (form.getPassword() != null && !form.getPassword().isBlank()) {
            account.setPassword(accountService.encodePassword(form.getPassword()));
        }
        accountRepository.save(account);
        return SaveResult.SAVED;
    }

    @Transactional
    public ToggleResult toggleActive(String username, String currentUsername) {
        Optional<Account> found = username == null ? Optional.empty() : accountRepository.findById(username);
        if (found.isEmpty()) {
            return ToggleResult.NOT_FOUND;
        }
        if (found.get().getUsername().equals(currentUsername)) {
            return ToggleResult.SELF_PROTECTED;
        }
        boolean nowActive = !Boolean.TRUE.equals(found.get().getActive());
        found.get().setActive(nowActive);
        accountRepository.save(found.get());
        return nowActive ? ToggleResult.UNLOCKED : ToggleResult.LOCKED;
    }

    @Transactional
    public DeleteResult delete(String username, String currentUsername) {
        if (username == null || !accountRepository.existsById(username)) {
            return DeleteResult.NOT_FOUND;
        }
        if (username.equals(currentUsername)) {
            return DeleteResult.SELF_PROTECTED;
        }
        if (bookingRepository.existsByAccount_Username(username)) {
            return DeleteResult.HAS_BOOKINGS;
        }
        accountRepository.deleteById(username);
        return DeleteResult.DELETED;
    }

    private String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
