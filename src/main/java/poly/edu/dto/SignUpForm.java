package poly.edu.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@NoArgsConstructor
public class SignUpForm {

    @NotBlank(message = "{account.validation.username.notBlank}")
    @Size(min = 3, max = 50, message = "{account.validation.username.size}")
    @Pattern(regexp = "^[A-Za-z0-9_.]*$", message = "{account.validation.username.pattern}")
    private String username;

    @ToString.Exclude
    @NotBlank(message = "{account.validation.password.notBlank}")
    @Size(min = 6, max = 72, message = "{account.validation.password.size}")
    private String password;

    @ToString.Exclude
    @NotBlank(message = "{account.validation.confirmPassword.notBlank}")
    private String confirmPassword;

    @NotBlank(message = "{account.validation.fullname.notBlank}")
    @Size(max = 100, message = "{account.validation.fullname.size}")
    private String fullname;

    @NotBlank(message = "{account.validation.email.notBlank}")
    @Email(message = "{account.validation.email.invalid}")
    @Size(max = 100, message = "{account.validation.email.size}")
    private String email;
}
