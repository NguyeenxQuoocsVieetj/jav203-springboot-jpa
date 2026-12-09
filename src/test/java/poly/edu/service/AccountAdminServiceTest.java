package poly.edu.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import poly.edu.dto.AccountAdminForm;
import poly.edu.entity.Account;
import poly.edu.entity.Enum.AccountRole;
import poly.edu.repository.AccountRepository;
import poly.edu.repository.BookingRepository;
import poly.edu.service.AccountAdminService.DeleteResult;
import poly.edu.service.AccountAdminService.SaveResult;
import poly.edu.service.AccountAdminService.ToggleResult;

@ExtendWith(MockitoExtension.class)
class AccountAdminServiceTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private AccountService accountService;

    @InjectMocks
    private AccountAdminService service;

    private AccountAdminForm form(String username, String password, AccountRole role, boolean active) {
        AccountAdminForm form = new AccountAdminForm();
        form.setUsername(username);
        form.setPassword(password);
        form.setFullname(" Họ Tên ");
        form.setEmail(" a@example.com ");
        form.setRole(role);
        form.setActive(active);
        return form;
    }

    private Account account(String username, AccountRole role, boolean active) {
        return Account.builder().username(username).password("$2a$hash").fullname("Tên").email("e@example.com")
                .role(role).active(active).build();
    }

    @Test
    void searchTrimsKeywordAndPassesRoleAndActive() {
        service.search("  an ", AccountRole.STUDENT, true);
        service.search("  ", null, null);

        verify(accountRepository).search(eq("an"), eq(AccountRole.STUDENT), eq(true), any(Sort.class));
        verify(accountRepository).search(isNull(), isNull(), isNull(), any(Sort.class));
    }

    @Test
    void createStoresBcryptHashNeverThePlainPassword() {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        when(accountService.encodePassword("matkhau123")).thenAnswer(inv -> encoder.encode("matkhau123"));

        assertEquals(SaveResult.SAVED, service.create(form(" newuser ", "matkhau123", AccountRole.CONSULTANT, true)));

        ArgumentCaptor<Account> saved = ArgumentCaptor.forClass(Account.class);
        verify(accountRepository).save(saved.capture());
        Account account = saved.getValue();
        assertEquals("newuser", account.getUsername());
        assertNotEquals("matkhau123", account.getPassword());
        assertTrue(encoder.matches("matkhau123", account.getPassword()));
        assertEquals(AccountRole.CONSULTANT, account.getRole());
        assertEquals("a@example.com", account.getEmail());
        assertTrue(account.getActive());
    }

    @Test
    void createRejectsDuplicateUsernameAndMissingPassword() {
        when(accountRepository.existsById("taken")).thenReturn(true);

        assertEquals(SaveResult.DUPLICATE_USERNAME, service.create(form("taken", "matkhau123", AccountRole.STUDENT, true)));
        assertEquals(SaveResult.PASSWORD_REQUIRED, service.create(form("fresh", "  ", AccountRole.STUDENT, true)));
        assertEquals(SaveResult.PASSWORD_REQUIRED, service.create(form("fresh", null, AccountRole.STUDENT, true)));
        verify(accountRepository, never()).save(any());
    }

    @Test
    void updateWithBlankPasswordKeepsExistingHash() {
        Account existing = account("sv01", AccountRole.STUDENT, true);
        when(accountRepository.findById("sv01")).thenReturn(Optional.of(existing));

        assertEquals(SaveResult.SAVED, service.update(form("sv01", "", AccountRole.CONSULTANT, false), "admin"));

        assertEquals("$2a$hash", existing.getPassword());
        assertEquals(AccountRole.CONSULTANT, existing.getRole());
        assertFalse(existing.getActive());
        assertEquals("Họ Tên", existing.getFullname());
        verify(accountService, never()).encodePassword(any());
    }

    @Test
    void updateWithNewPasswordReEncodesIt() {
        Account existing = account("sv01", AccountRole.STUDENT, true);
        when(accountRepository.findById("sv01")).thenReturn(Optional.of(existing));
        when(accountService.encodePassword("moi12345")).thenReturn("$2a$newhash");

        assertEquals(SaveResult.SAVED, service.update(form("sv01", "moi12345", AccountRole.STUDENT, true), "admin"));
        assertEquals("$2a$newhash", existing.getPassword());
    }

    @Test
    void adminCannotChangeOwnRoleOrDeactivateSelf() {
        Account self = account("admin", AccountRole.ADMIN, true);
        when(accountRepository.findById("admin")).thenReturn(Optional.of(self));

        assertEquals(SaveResult.SELF_PROTECTED, service.update(form("admin", "", AccountRole.STUDENT, true), "admin"));
        assertEquals(SaveResult.SELF_PROTECTED, service.update(form("admin", "", AccountRole.ADMIN, false), "admin"));
        assertEquals(AccountRole.ADMIN, self.getRole());
        assertTrue(self.getActive());
        verify(accountRepository, never()).save(any());

        assertEquals(SaveResult.SAVED, service.update(form("admin", "", AccountRole.ADMIN, true), "admin"));
    }

    @Test
    void updateOfMissingAccountIsNotFound() {
        when(accountRepository.findById("none")).thenReturn(Optional.empty());

        assertEquals(SaveResult.NOT_FOUND, service.update(form("none", "", AccountRole.STUDENT, true), "admin"));
    }

    @Test
    void toggleFlipsOtherAccountsButNeverOwn() {
        Account other = account("sv01", AccountRole.STUDENT, true);
        when(accountRepository.findById("sv01")).thenReturn(Optional.of(other));
        when(accountRepository.findById("admin")).thenReturn(Optional.of(account("admin", AccountRole.ADMIN, true)));

        assertEquals(ToggleResult.LOCKED, service.toggleActive("sv01", "admin"));
        assertFalse(other.getActive());
        assertEquals(ToggleResult.UNLOCKED, service.toggleActive("sv01", "admin"));
        assertEquals(ToggleResult.SELF_PROTECTED, service.toggleActive("admin", "admin"));
        when(accountRepository.findById("none")).thenReturn(Optional.empty());
        assertEquals(ToggleResult.NOT_FOUND, service.toggleActive("none", "admin"));
    }

    @Test
    void deleteBlocksSelfAndAccountsWithBookings() {
        when(accountRepository.existsById("admin")).thenReturn(true);
        when(accountRepository.existsById("sv01")).thenReturn(true);
        when(bookingRepository.existsByAccount_Username("sv01")).thenReturn(true);

        assertEquals(DeleteResult.SELF_PROTECTED, service.delete("admin", "admin"));
        assertEquals(DeleteResult.HAS_BOOKINGS, service.delete("sv01", "admin"));
        verify(accountRepository, never()).deleteById(any());
    }

    @Test
    void deleteRemovesAccountWithoutBookings() {
        when(accountRepository.existsById("sv02")).thenReturn(true);
        when(bookingRepository.existsByAccount_Username("sv02")).thenReturn(false);

        assertEquals(DeleteResult.DELETED, service.delete("sv02", "admin"));
        verify(accountRepository).deleteById("sv02");
        when(accountRepository.existsById("none")).thenReturn(false);
        assertEquals(DeleteResult.NOT_FOUND, service.delete("none", "admin"));
    }
}
