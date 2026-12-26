package br.com.nevvesdev.coursesubs.domain.billing;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, String> {

    /** Devolve 0 se o evento já foi registrado. Deve rodar dentro de uma transação. */
    @Modifying
    @Query(value = """
            INSERT INTO processed_events (event_id, type, processed_at)
            VALUES (:eventId, :type, now())
            ON CONFLICT (event_id) DO NOTHING
            """, nativeQuery = true)
    int registrar(@Param("eventId") String eventId, @Param("type") String type);
}