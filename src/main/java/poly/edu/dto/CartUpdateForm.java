package poly.edu.dto;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CartUpdateForm {

    @NotNull(message = "{validation.package.notNull}")
    private Integer packageId;

    @NotNull(message = "{validation.consultant.notNull}")
    private Integer consultantId;

    @NotNull(message = "{validation.date.notNull}")
    @FutureOrPresent(message = "{validation.date.past}")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate preferredDate;

    @NotBlank(message = "{validation.time.notBlank}")
    private String preferredTime;
}
