package poly.edu.dto;

import java.io.Serializable;
import java.time.LocalDate;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CartItem implements Serializable {

    private static final long serialVersionUID = 1L;

    private Integer packageId;
    private Integer consultantId;
    private LocalDate preferredDate;
    private String preferredTime;

    public boolean isComplete() {
        return packageId != null && consultantId != null && preferredDate != null
                && preferredTime != null && !preferredTime.isBlank();
    }
}
