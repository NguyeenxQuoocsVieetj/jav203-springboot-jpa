package poly.edu.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class ForgotPasswordForm {

    @NotBlank(message = "{account.validation.username.notBlank}")
    @Size(max = 50, message = "{account.validation.username.size}")
    private String username;

    @NotBlank(message = "{account.validation.email.notBlank}")
    @Email(message = "{account.validation.email.invalid}")
    @Size(max = 100, message = "{account.validation.email.size}")
    private String email;
}
