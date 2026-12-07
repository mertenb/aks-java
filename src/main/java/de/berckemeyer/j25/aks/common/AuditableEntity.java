package de.berckemeyer.j25.aks.common;

import java.time.Instant;

import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;

@MappedSuperclass
public abstract class AuditableEntity {
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "lastchanged_at", nullable = false)
    private Instant lastChangedAt;

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        lastChangedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        lastChangedAt = Instant.now();
    }

    @JsonProperty("created-at")
    public Instant getCreatedAt() {
        return createdAt;
    }

    @JsonProperty("lastchanged-at")
    public Instant getLastChangedAt() {
        return lastChangedAt;
    }
}
