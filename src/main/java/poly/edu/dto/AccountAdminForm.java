package poly.edu.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;
import poly.edu.entity.Enum.AccountRole;

@Data
@NoArgsConstructor
public class AccountAdminForm {

    @NotBlank(message = "{account.validation.username.notBlank}")
    @Size(min = 3, max = 50, message = "{account.validation.username.size}")
    @Pattern(regexp = "^[A-Za-z0-9_.]*$", message = "{account.validation.username.pattern}")
    private String username;

    @ToString.Exclude
    private String password;

    @NotBlank(message = "{account.validation.fullname.notBlank}")
    @Size(max = 100, message = "{account.validation.fullname.size}")
    private String fullname;

    @NotBlank(message = "{account.validation.email.notBlank}")
    @Email(message = "{account.validation.email.invalid}")
    @Size(max = 100, message = "{account.validation.email.size}")
    private String email;

    @NotNull(message = "{validation.role.notNull}")
    private AccountRole role;

    private Boolean active = Boolean.TRUE;
}
