package poly.edu.service;

import java.security.SecureRandom;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import poly.edu.dto.CurrentAccount;
import poly.edu.dto.SignUpForm;
import poly.edu.entity.Account;
import poly.edu.entity.Enum.AccountRole;
import poly.edu.repository.AccountRepository;

@Service
public class AccountService {

    public enum LoginStatus {
        SUCCESS, INVALID_CREDENTIALS, INACTIVE
    }

    public record LoginResult(LoginStatus status, CurrentAccount account) {
    }

    private static final String TEMP_PASSWORD_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";
    private static final int TEMP_PASSWORD_LENGTH = 10;

    private final AccountRepository accountRepository;
    private final PasswordEncoder passwordEncoder;
    private final SecureRandom random = new SecureRandom();
    private final String dummyHash;

    @Autowired
    public AccountService(AccountRepository accountRepository) {
        this(accountRepository, new BCryptPasswordEncoder());
    }

    public AccountService(AccountRepository accountRepository, PasswordEncoder passwordEncoder) {
        this.accountRepository = accountRepository;
        this.passwordEncoder = passwordEncoder;
        this.dummyHash = passwordEncoder.encode("dummy-password-for-timing");
    }

    public String encodePassword(String rawPassword) {
        return passwordEncoder.encode(rawPassword);
    }

    public boolean usernameExists(String username) {
        return username != null && accountRepository.existsById(username.trim());
    }

    @Transactional
    public Account register(SignUpForm form) {
        String username = form.getUsername().trim();
        if (accountRepository.existsById(username)) {
            throw new IllegalStateException("Username already exists");
        }
        Account account = Account.builder()
                .username(username)
                .password(passwordEncoder.encode(form.getPassword()))
                .fullname(form.getFullname().trim())
                .email(form.getEmail().trim())
                .role(AccountRole.STUDENT)
                .active(true)
                .build();
        return accountRepository.save(account);
    }

    public LoginResult login(String username, String rawPassword) {
        Optional<Account> found = username == null ? Optional.empty() : accountRepository.findById(username.trim());
        if (found.isEmpty()) {
            passwordEncoder.matches(rawPassword == null ? "" : rawPassword, dummyHash);
            return new LoginResult(LoginStatus.INVALID_CREDENTIALS, null);
        }
        Account account = found.get();
        if (rawPassword == null || !passwordEncoder.matches(rawPassword, account.getPassword())) {
            return new LoginResult(LoginStatus.INVALID_CREDENTIALS, null);
        }
        if (!Boolean.TRUE.equals(account.getActive())) {
            return new LoginResult(LoginStatus.INACTIVE, null);
        }
        return new LoginResult(LoginStatus.SUCCESS, toCurrent(account));
    }

    public Optional<Account> findByUsername(String username) {
        return username == null ? Optional.empty() : accountRepository.findById(username);
    }

    @Transactional
    public CurrentAccount updateProfile(String username, String fullname, String email) {
        Account account = accountRepository.findById(username)
                .orElseThrow(() -> new IllegalStateException("Account not found"));
        account.setFullname(fullname.trim());
        account.setEmail(email.trim());
        return toCurrent(accountRepository.save(account));
    }

    @Transactional
    public boolean changePassword(String username, String currentPassword, String newPassword) {
        Optional<Account> found = accountRepository.findById(username);
        if (found.isEmpty() || !passwordEncoder.matches(currentPassword, found.get().getPassword())) {
            return false;
        }
        Account account = found.get();
        account.setPassword(passwordEncoder.encode(newPassword));
        accountRepository.save(account);
        return true;
    }

    @Transactional
    public Optional<String> resetPassword(String username, String email) {
        if (username == null || email == null) {
            return Optional.empty();
        }
        Optional<Account> found = accountRepository.findById(username.trim())
                .filter(a -> Boolean.TRUE.equals(a.getActive()))
                .filter(a -> a.getEmail() != null && a.getEmail().equalsIgnoreCase(email.trim()));
        if (found.isEmpty()) {
            return Optional.empty();
        }
        String temporaryPassword = generateTemporaryPassword();
        Account account = found.get();
        account.setPassword(passwordEncoder.encode(temporaryPassword));
        accountRepository.save(account);
        return Optional.of(temporaryPassword);
    }

    private String generateTemporaryPassword() {
        StringBuilder builder = new StringBuilder(TEMP_PASSWORD_LENGTH);
        for (int i = 0; i < TEMP_PASSWORD_LENGTH; i++) {
            builder.append(TEMP_PASSWORD_CHARS.charAt(random.nextInt(TEMP_PASSWORD_CHARS.length())));
        }
        return builder.toString();
    }

    private CurrentAccount toCurrent(Account account) {
        return new CurrentAccount(account.getUsername(), account.getFullname(), account.getRole());
    }
}
