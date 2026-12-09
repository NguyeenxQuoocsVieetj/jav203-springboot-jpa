package poly.edu.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import poly.edu.dto.SignUpForm;
import poly.edu.entity.Account;
import poly.edu.entity.Enum.AccountRole;
import poly.edu.repository.AccountRepository;
import poly.edu.service.AccountService.LoginStatus;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

    private static final String RAW = "matkhau123";

    @Mock
    private AccountRepository accountRepository;

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);

    private AccountService service;

    @BeforeEach
    void setUp() {
        service = new AccountService(accountRepository, encoder);
        lenient().when(accountRepository.save(any(Account.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private Account account(String username, boolean active) {
        return Account.builder().username(username).password(encoder.encode(RAW))
                .fullname("Nguyễn Văn An").email("sv01@example.com")
                .role(AccountRole.STUDENT).active(active).build();
    }

    private SignUpForm signUpForm(String username) {
        SignUpForm form = new SignUpForm();
        form.setUsername(username);
        form.setPassword(RAW);
        form.setConfirmPassword(RAW);
        form.setFullname("  Trần Thị Bình  ");
        form.setEmail("sv02@example.com");
        return form;
    }

    @Test
    void registerRejectsDuplicateUsername() {
        when(accountRepository.existsById("sv01")).thenReturn(true);

        assertThrows(IllegalStateException.class, () -> service.register(signUpForm("sv01")));
        verify(accountRepository, never()).save(any());
    }

    @Test
    void encodePasswordProducesVerifiableBcryptHash() {
        String hash = service.encodePassword(RAW);

        assertTrue(hash.startsWith("$2"));
        assertTrue(encoder.matches(RAW, hash));
    }

    @Test
    void registerStoresBcryptHash() {
        when(accountRepository.existsById("sv09")).thenReturn(false);
        ArgumentCaptor<Account> saved = ArgumentCaptor.forClass(Account.class);

        service.register(signUpForm(" sv09 "));

        verify(accountRepository).save(saved.capture());
        Account account = saved.getValue();
        assertEquals("sv09", account.getUsername());
        assertEquals("Trần Thị Bình", account.getFullname());
        assertEquals(AccountRole.STUDENT, account.getRole());
        assertTrue(account.getActive());
        assertNotEquals(RAW, account.getPassword());
        assertTrue(account.getPassword().startsWith("$2"));
        assertTrue(encoder.matches(RAW, account.getPassword()));
    }

    @Test
    void loginSucceedsWithCorrectPassword() {
        when(accountRepository.findById("sv01")).thenReturn(Optional.of(account("sv01", true)));

        var result = service.login("sv01", RAW);

        assertEquals(LoginStatus.SUCCESS, result.status());
        assertEquals("sv01", result.account().getUsername());
        assertEquals("Nguyễn Văn An", result.account().getFullname());
        assertEquals(AccountRole.STUDENT, result.account().getRole());
    }

    @Test
    void loginFailsWithWrongPassword() {
        when(accountRepository.findById("sv01")).thenReturn(Optional.of(account("sv01", true)));

        var result = service.login("sv01", "sai-mat-khau");

        assertEquals(LoginStatus.INVALID_CREDENTIALS, result.status());
        assertNull(result.account());
    }

    @Test
    void unknownUsernameGivesSameResultAsWrongPassword() {
        when(accountRepository.findById("khongco")).thenReturn(Optional.empty());

        var result = service.login("khongco", RAW);

        assertEquals(LoginStatus.INVALID_CREDENTIALS, result.status());
        assertNull(result.account());
    }

    @Test
    void inactiveAccountCannotLogin() {
        when(accountRepository.findById("sv02")).thenReturn(Optional.of(account("sv02", false)));

        var result = service.login("sv02", RAW);

        assertEquals(LoginStatus.INACTIVE, result.status());
        assertNull(result.account());
    }

    @Test
    void inactiveAccountWithWrongPasswordDoesNotRevealStatus() {
        when(accountRepository.findById("sv02")).thenReturn(Optional.of(account("sv02", false)));

        assertEquals(LoginStatus.INVALID_CREDENTIALS, service.login("sv02", "sai-mat-khau").status());
    }

    @Test
    void changePasswordFailsWhenCurrentPasswordIsWrong() {
        when(accountRepository.findById("sv01")).thenReturn(Optional.of(account("sv01", true)));

        assertFalse(service.changePassword("sv01", "sai-mat-khau", "moi123456"));
        verify(accountRepository, never()).save(any());
    }

    @Test
    void changePasswordStoresNewHash() {
        Account account = account("sv01", true);
        when(accountRepository.findById("sv01")).thenReturn(Optional.of(account));

        assertTrue(service.changePassword("sv01", RAW, "moi123456"));

        assertNotEquals("moi123456", account.getPassword());
        assertTrue(encoder.matches("moi123456", account.getPassword()));
        verify(accountRepository).save(account);
    }

    @Test
    void forgotPasswordWithUnknownUsernameReturnsEmpty() {
        when(accountRepository.findById("khongco")).thenReturn(Optional.empty());

        assertTrue(service.resetPassword("khongco", "a@example.com").isEmpty());
        verify(accountRepository, never()).save(any());
    }

    @Test
    void forgotPasswordWithWrongEmailReturnsEmpty() {
        when(accountRepository.findById("sv01")).thenReturn(Optional.of(account("sv01", true)));

        assertTrue(service.resetPassword("sv01", "khac@example.com").isEmpty());
        verify(accountRepository, never()).save(any());
    }

    @Test
    void forgotPasswordCreatesHashedTemporaryPassword() {
        Account account = account("sv01", true);
        when(accountRepository.findById("sv01")).thenReturn(Optional.of(account));

        Optional<String> temporary = service.resetPassword("sv01", "SV01@example.com");

        assertTrue(temporary.isPresent());
        assertEquals(10, temporary.get().length());
        assertNotEquals(temporary.get(), account.getPassword());
        assertTrue(encoder.matches(temporary.get(), account.getPassword()));
        assertFalse(encoder.matches(RAW, account.getPassword()));
    }

    @Test
    void updateProfileChangesNameAndEmail() {
        Account account = account("sv01", true);
        when(accountRepository.findById("sv01")).thenReturn(Optional.of(account));

        var current = service.updateProfile("sv01", " Tên Mới ", "moi@example.com");

        assertEquals("Tên Mới", account.getFullname());
        assertEquals("moi@example.com", account.getEmail());
        assertEquals("Tên Mới", current.getFullname());
    }

    @Test
    void defaultConstructorUsesBcrypt() {
        AccountService real = new AccountService(accountRepository);
        when(accountRepository.existsById(anyString())).thenReturn(false);
        ArgumentCaptor<Account> saved = ArgumentCaptor.forClass(Account.class);

        real.register(signUpForm("sv10"));

        verify(accountRepository).save(saved.capture());
        assertTrue(saved.getValue().getPassword().startsWith("$2a$10$"));
    }
}
