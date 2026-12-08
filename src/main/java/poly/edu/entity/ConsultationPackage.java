package poly.edu.entity;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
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
@Table(name = "ConsultationPackages")
public class ConsultationPackage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "Id")
    private Integer id;

    @Column(name = "Name", length = 150, nullable = false)
    private String name;

    @Column(name = "CategoryId", length = 20, insertable = false, updatable = false)
    private String categoryId;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "CategoryId", nullable = false)
    private ConsultationCategory category;

    @Column(name = "Image", length = 255)
    private String image;

    @Column(name = "Price", nullable = false)
    private Double price;

    @Column(name = "Duration", nullable = false)
    private Integer duration;

    @Column(name = "Description", length = 500)
    private String description;

    @Column(name = "Active", nullable = false)
    private Boolean active;

    @Column(name = "ConsultantId")
    private Integer consultantId;

    @Builder.Default
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @OneToMany(mappedBy = "consultationPackage")
    private List<BookingDetail> bookingDetails = new ArrayList<>();
}
