package poly.edu.repository;

import java.util.List;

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

    @Query("SELECT DISTINCT b FROM Booking b JOIN b.details d WHERE d.consultant.id = :consultantId ORDER BY b.id DESC")
    List<Booking> findByConsultantId(@Param("consultantId") Integer consultantId);

    boolean existsByAccount_UsernameAndStatusNotAndDetails_ConsultationPackage_Id(String username,
                                                                                 BookingStatus status,
                                                                                 Integer packageId);
}
