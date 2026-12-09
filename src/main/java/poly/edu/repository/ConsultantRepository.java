package poly.edu.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import poly.edu.entity.Consultant;

@Repository
public interface ConsultantRepository extends JpaRepository<Consultant, Integer> {

    Optional<Consultant> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Integer id);

    @Query("SELECT c FROM Consultant c WHERE (:specialty IS NULL OR LOWER(c.specialty) LIKE LOWER(CONCAT('%', :specialty, '%')))")
    List<Consultant> filterBySpecialty(@Param("specialty") String specialty, Sort sort);

    @Query("SELECT DISTINCT c.specialty FROM Consultant c WHERE c.specialty IS NOT NULL ORDER BY c.specialty")
    List<String> findDistinctSpecialties();
}
