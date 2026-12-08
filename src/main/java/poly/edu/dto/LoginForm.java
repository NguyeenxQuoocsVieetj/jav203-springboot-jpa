package poly.edu.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@NoArgsConstructor
public class LoginForm {

    @NotBlank(message = "{account.validation.username.notBlank}")
    @Size(max = 50, message = "{account.validation.username.size}")
    private String username;

    @ToString.Exclude
    @NotBlank(message = "{account.validation.password.notBlank}")
    @Size(max = 72, message = "{account.validation.password.size}")
    private String password;
}
