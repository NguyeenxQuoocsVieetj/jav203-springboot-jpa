package poly.edu.repository;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import poly.edu.entity.ConsultationPackage;

@Repository
public interface ConsultationPackageRepository extends JpaRepository<ConsultationPackage, Integer> {

    Page<ConsultationPackage> findByCategory_Id(String categoryId, Pageable pageable);

    List<ConsultationPackage> findByActive(Boolean active, Sort sort);

    long countByActive(Boolean active);

    long countByCategory_Id(String categoryId);

    boolean existsByConsultantId(Integer consultantId);

    Page<ConsultationPackage> findByPriceBetween(Double minPrice, Double maxPrice, Pageable pageable);

    Page<ConsultationPackage> findByNameContainingIgnoreCase(String keyword, Pageable pageable);

    @Query("SELECT p FROM ConsultationPackage p "
            + "WHERE (:keyword IS NULL OR LOWER(p.name) LIKE LOWER(CONCAT('%', :keyword, '%'))) "
            + "AND (:categoryId IS NULL OR p.category.id = :categoryId) "
            + "AND (:minPrice IS NULL OR p.price >= :minPrice) "
            + "AND (:maxPrice IS NULL OR p.price <= :maxPrice) "
            + "AND (:active IS NULL OR p.active = :active)")
    Page<ConsultationPackage> search(@Param("keyword") String keyword,
                                     @Param("categoryId") String categoryId,
                                     @Param("minPrice") Double minPrice,
                                     @Param("maxPrice") Double maxPrice,
                                     @Param("active") Boolean active,
                                     Pageable pageable);

    @Query(value = "SELECT p FROM ConsultationPackage p LEFT JOIN p.bookingDetails bd "
            + "WHERE (:keyword IS NULL OR LOWER(p.name) LIKE LOWER(CONCAT('%', :keyword, '%'))) "
            + "AND (:categoryId IS NULL OR p.category.id = :categoryId) "
            + "AND (:minPrice IS NULL OR p.price >= :minPrice) "
            + "AND (:maxPrice IS NULL OR p.price <= :maxPrice) "
            + "AND (:active IS NULL OR p.active = :active) "
            + "GROUP BY p "
            + "ORDER BY COUNT(bd) DESC, p.id ASC",
            countQuery = "SELECT COUNT(p) FROM ConsultationPackage p "
            + "WHERE (:keyword IS NULL OR LOWER(p.name) LIKE LOWER(CONCAT('%', :keyword, '%'))) "
            + "AND (:categoryId IS NULL OR p.category.id = :categoryId) "
            + "AND (:minPrice IS NULL OR p.price >= :minPrice) "
            + "AND (:maxPrice IS NULL OR p.price <= :maxPrice) "
            + "AND (:active IS NULL OR p.active = :active)")
    Page<ConsultationPackage> searchOrderByPopularity(@Param("keyword") String keyword,
                                                      @Param("categoryId") String categoryId,
                                                      @Param("minPrice") Double minPrice,
                                                      @Param("maxPrice") Double maxPrice,
                                                      @Param("active") Boolean active,
                                                      Pageable pageable);
}
