package poly.edu.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CategoryForm {

    @NotBlank(message = "{validation.category.id.notBlank}")
    @Pattern(regexp = "^[A-Za-z0-9_-]{1,20}$", message = "{validation.category.id.pattern}")
    private String id;

    @NotBlank(message = "{validation.category.name.notBlank}")
    @Size(max = 100, message = "{validation.category.name.size}")
    private String name;
}
