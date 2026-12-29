package com.reservas.practica.complejo;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CanchaRepository extends JpaRepository<Cancha, Long> {
    List<Cancha> findByComplejoIdAndActivaTrue(Long complejoId);

    @Query("SELECT c FROM Cancha c JOIN FETCH c.complejo WHERE c.id = :id")
    Optional<Cancha> findByIdWithComplejo(@Param("id") Long id);

    @Query("SELECT c FROM Cancha c JOIN FETCH c.complejo ORDER BY c.id")
    List<Cancha> findAllWithComplejo();

    @Query("SELECT c FROM Cancha c JOIN FETCH c.complejo WHERE c.complejo.id = :complejoId ORDER BY c.id")
    List<Cancha> findByComplejoIdWithComplejo(@Param("complejoId") Long complejoId);
}
