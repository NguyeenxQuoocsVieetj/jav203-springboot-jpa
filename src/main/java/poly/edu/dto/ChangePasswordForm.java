package poly.edu.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@NoArgsConstructor
@ToString(onlyExplicitlyIncluded = true)
public class ChangePasswordForm {

    @NotBlank(message = "{account.validation.currentPassword.notBlank}")
    @Size(max = 72, message = "{account.validation.password.size}")
    private String currentPassword;

    @NotBlank(message = "{account.validation.password.notBlank}")
    @Size(min = 6, max = 72, message = "{account.validation.password.size}")
    private String newPassword;

    @NotBlank(message = "{account.validation.confirmPassword.notBlank}")
    private String confirmPassword;
}
