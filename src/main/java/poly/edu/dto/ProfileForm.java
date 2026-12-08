package poly.edu.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProfileForm {

    @NotBlank(message = "{account.validation.fullname.notBlank}")
    @Size(max = 100, message = "{account.validation.fullname.size}")
    private String fullname;

    @NotBlank(message = "{account.validation.email.notBlank}")
    @Email(message = "{account.validation.email.invalid}")
    @Size(max = 100, message = "{account.validation.email.size}")
    private String email;
}
