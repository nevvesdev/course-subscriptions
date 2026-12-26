package br.com.nevvesdev.coursesubs.domain.billing;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "processed_events")
public class ProcessedEvent {

    @Id
    @Column(name = "event_id")
    private String eventId;

    private String type;

    @Column(name = "processed_at")
    private Instant processedAt;

    protected ProcessedEvent() {
    }
}