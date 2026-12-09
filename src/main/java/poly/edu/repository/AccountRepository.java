package poly.edu.repository;

import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import poly.edu.entity.Account;
import poly.edu.entity.Enum.AccountRole;

@Repository
public interface AccountRepository extends JpaRepository<Account, String> {

    @Query("SELECT a FROM Account a "
            + "WHERE (:keyword IS NULL OR LOWER(a.username) LIKE LOWER(CONCAT('%', :keyword, '%')) "
            + "OR LOWER(a.email) LIKE LOWER(CONCAT('%', :keyword, '%'))) "
            + "AND (:role IS NULL OR a.role = :role) "
            + "AND (:active IS NULL OR a.active = :active)")
    List<Account> search(@Param("keyword") String keyword,
                         @Param("role") AccountRole role,
                         @Param("active") Boolean active,
                         Sort sort);
}
