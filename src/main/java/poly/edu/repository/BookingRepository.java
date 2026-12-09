package poly.edu.repository;

import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import poly.edu.entity.Booking;
import poly.edu.entity.Enum.BookingStatus;

@Repository
public interface BookingRepository extends JpaRepository<Booking, Long> {

    List<Booking> findByAccount_Username(String username, Sort sort);

    boolean existsByAccount_UsernameAndStatusNotAndDetails_ConsultationPackage_Id(String username,
                                                                                 BookingStatus status,
                                                                                 Integer packageId);
}
