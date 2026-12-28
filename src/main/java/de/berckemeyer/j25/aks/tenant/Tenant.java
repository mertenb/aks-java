package de.berckemeyer.j25.aks.tenant;

import de.berckemeyer.j25.aks.common.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "tenant", uniqueConstraints = @UniqueConstraint(
        name = "uq_tenant_name_location",
        columnNames = { "name", "location" }))
public class Tenant extends AuditableEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(length = 50, nullable = false) // DATEV limit ist auch 50 char 
    private String name;

    @Column(length = 50, nullable = false)
    private String location;

    public Tenant() {
    }

    public Tenant(String name, String location) {
        this.name = name;
        this.location = location;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getLocation() {
        return location;
    }
}
