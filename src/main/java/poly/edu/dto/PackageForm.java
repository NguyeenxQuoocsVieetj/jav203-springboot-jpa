package poly.edu.dto;

import org.springframework.web.multipart.MultipartFile;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class PackageForm {

    private Integer id;

    @NotBlank(message = "{validation.packageName.notBlank}")
    @Size(max = 150, message = "{validation.packageName.size}")
    private String name;

    @NotBlank(message = "{validation.packageCategory.notBlank}")
    private String categoryId;

    @NotNull(message = "{validation.price.notNull}")
    @Positive(message = "{validation.price.positive}")
    private Double price;

    @NotNull(message = "{validation.duration.notNull}")
    @Min(value = 1, message = "{validation.duration.min}")
    private Integer duration;

    @Size(max = 500, message = "{validation.description.size}")
    private String description;

    private Boolean active = Boolean.TRUE;

    private Integer consultantId;

    private String currentImage;

    private MultipartFile image;
}
