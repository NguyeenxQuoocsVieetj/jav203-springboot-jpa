package poly.edu.entity;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "ConsultationCategories")
public class ConsultationCategory {

    @Id
    @Column(name = "Id", length = 20)
    private String id;

    @Column(name = "Name", length = 100, nullable = false)
    private String name;

    @Builder.Default
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @OneToMany(mappedBy = "category")
    private List<ConsultationPackage> packages = new ArrayList<>();

    public ConsultationCategory(String id, String name) {
        this.id = id;
        this.name = name;
        this.packages = new ArrayList<>();
    }
}
