package poly.edu.repository;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import poly.edu.entity.Booking;
import poly.edu.entity.Enum.BookingStatus;

@Repository
public interface BookingRepository extends JpaRepository<Booking, Long> {

    List<Booking> findByAccount_Username(String username, Sort sort);

    boolean existsByAccount_Username(String username);

    @Query(value = "SELECT b FROM Booking b "
            + "WHERE (:status IS NULL OR b.status = :status) "
            + "AND (:fromDate IS NULL OR b.bookingDate >= :fromDate) "
            + "AND (:toDate IS NULL OR b.bookingDate <= :toDate) "
            + "AND (:consultantId IS NULL OR EXISTS (SELECT d.id FROM BookingDetail d "
            + "WHERE d.booking = b AND d.consultant.id = :consultantId))",
            countQuery = "SELECT COUNT(b) FROM Booking b "
            + "WHERE (:status IS NULL OR b.status = :status) "
            + "AND (:fromDate IS NULL OR b.bookingDate >= :fromDate) "
            + "AND (:toDate IS NULL OR b.bookingDate <= :toDate) "
            + "AND (:consultantId IS NULL OR EXISTS (SELECT d.id FROM BookingDetail d "
            + "WHERE d.booking = b AND d.consultant.id = :consultantId))")
    Page<Booking> filter(@Param("status") BookingStatus status,
                         @Param("fromDate") LocalDate fromDate,
                         @Param("toDate") LocalDate toDate,
                         @Param("consultantId") Integer consultantId,
                         Pageable pageable);

    @Query("SELECT DISTINCT b FROM Booking b JOIN b.details d WHERE d.consultant.id = :consultantId ORDER BY b.id DESC")
    List<Booking> findByConsultantId(@Param("consultantId") Integer consultantId);

    boolean existsByAccount_UsernameAndStatusNotAndDetails_ConsultationPackage_Id(String username,
                                                                                 BookingStatus status,
                                                                                 Integer packageId);
}
