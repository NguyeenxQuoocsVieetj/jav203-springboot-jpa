package poly.edu.entity;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;
import poly.edu.entity.Enum.AccountRole;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "Accounts")
public class Account {

    @Id
    @Column(name = "Username", length = 50)
    private String username;

    @ToString.Exclude
    @Column(name = "Password", length = 100, nullable = false)
    private String password;

    @Column(name = "Fullname", length = 100, nullable = false)
    private String fullname;

    @Column(name = "Email", length = 100, nullable = false)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(name = "Role", length = 20, nullable = false)
    private AccountRole role;

    @Column(name = "Active", nullable = false)
    private Boolean active;

    @Builder.Default
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @OneToMany(mappedBy = "account")
    private List<Booking> bookings = new ArrayList<>();
}
