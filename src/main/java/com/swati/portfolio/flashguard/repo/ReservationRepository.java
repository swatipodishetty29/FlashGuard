package com.swati.portfolio.flashguard.repo;
import com.swati.portfolio.flashguard.domain.Reservation;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant; import java.util.*;
public interface ReservationRepository extends JpaRepository<Reservation,Long> {
 Optional<Reservation> findByIdempotencyKey(String key);
 List<Reservation> findByStatusAndExpiresAtBefore(String status, Instant now);
}
