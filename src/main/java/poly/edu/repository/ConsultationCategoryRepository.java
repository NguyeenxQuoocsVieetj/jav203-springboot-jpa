package poly.edu.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import poly.edu.entity.ConsultationCategory;

@Repository
public interface ConsultationCategoryRepository extends JpaRepository<ConsultationCategory, String> {
}
