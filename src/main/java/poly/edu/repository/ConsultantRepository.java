package poly.edu.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import poly.edu.entity.Consultant;

@Repository
public interface ConsultantRepository extends JpaRepository<Consultant, Integer> {

    Optional<Consultant> findByEmailIgnoreCase(String email);
}
