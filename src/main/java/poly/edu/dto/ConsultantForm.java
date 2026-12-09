package poly.edu.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class ConsultantForm {

    private Integer id;

    @NotBlank(message = "{validation.consultantName.notBlank}")
    @Size(max = 100, message = "{validation.consultantName.size}")
    private String fullName;

    @Email(message = "{account.validation.email.invalid}")
    @Size(max = 100, message = "{account.validation.email.size}")
    private String email;

    @Size(max = 100, message = "{validation.specialty.size}")
    private String specialty;

    private Boolean active = Boolean.TRUE;
}
