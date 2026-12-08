package poly.edu.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import poly.edu.entity.Consultant;

@Repository
public interface ConsultantRepository extends JpaRepository<Consultant, Integer> {
}
