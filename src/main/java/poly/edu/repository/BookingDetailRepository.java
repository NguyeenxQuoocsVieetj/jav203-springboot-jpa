package poly.edu.repository;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import poly.edu.entity.BookingDetail;

@Repository
public interface BookingDetailRepository extends JpaRepository<BookingDetail, Long> {

    List<BookingDetail> findByBooking_Account_Username(String username, Sort sort);

    List<BookingDetail> findByConsultant_Id(Integer consultantId, Sort sort);

    boolean existsByConsultationPackage_Id(Integer packageId);

    boolean existsByConsultant_Id(Integer consultantId);

    @Query("SELECT bd FROM BookingDetail bd "
            + "WHERE (:bookingId IS NULL OR bd.booking.id = :bookingId) "
            + "AND (:consultantId IS NULL OR bd.consultant.id = :consultantId) "
            + "AND (:packageId IS NULL OR bd.consultationPackage.id = :packageId) "
            + "AND (:paid IS NULL OR bd.paid = :paid) "
            + "AND (:fromDate IS NULL OR bd.preferredDate >= :fromDate) "
            + "AND (:toDate IS NULL OR bd.preferredDate <= :toDate)")
    List<BookingDetail> filter(@Param("bookingId") Long bookingId,
                               @Param("consultantId") Integer consultantId,
                               @Param("packageId") Integer packageId,
                               @Param("paid") Boolean paid,
                               @Param("fromDate") LocalDate fromDate,
                               @Param("toDate") LocalDate toDate,
                               Sort sort);

    @Query(value = "SELECT c.Id AS ConsultantId, c.FullName AS FullName, COUNT(bd.Id) AS TotalDetails "
            + "FROM Consultants c "
            + "LEFT JOIN BookingDetails bd ON bd.ConsultantId = c.Id "
            + "GROUP BY c.Id, c.FullName "
            + "ORDER BY TotalDetails DESC, c.Id ASC",
            nativeQuery = true)
    List<Object[]> countDetailsByConsultant();
}
