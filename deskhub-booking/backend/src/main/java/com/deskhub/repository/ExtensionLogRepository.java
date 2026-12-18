package com.deskhub.repository;

import com.deskhub.model.ExtensionLog;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ExtensionLogRepository extends JpaRepository<ExtensionLog, Long> {
  @Query("SELECT e FROM ExtensionLog e WHERE e.booking.id = :bookingId ORDER BY e.id ASC")
  List<ExtensionLog> findByBookingIdOrderByIdAsc(@Param("bookingId") Long bookingId);
}
