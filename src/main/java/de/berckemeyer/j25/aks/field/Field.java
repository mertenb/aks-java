package de.berckemeyer.j25.aks.field;

import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;

import de.berckemeyer.j25.aks.action.Action;
import de.berckemeyer.j25.aks.common.AuditableEntity;
import de.berckemeyer.j25.aks.tenant.Tenant;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;

@Entity
public class Field extends AuditableEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;
    private Integer fieldNr;

    @Column(name = "agrar_id")
    private Integer agrarId;

    @Column(name = "field_size_sqm", nullable = false)
    private Integer fieldSizeSqm;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false, updatable = false)
    private Tenant tenant;

    @OneToMany(mappedBy = "field")
    private List<Action> actions = new ArrayList<>();

    public Field() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Integer getFieldNr() {
        return fieldNr;
    }

    public void setFieldNr(Integer fieldNr) {
        this.fieldNr = fieldNr;
    }

    @JsonProperty("agrar-id")
    public Integer getAgrarId() {
        return agrarId;
    }

    @JsonProperty("agrar-id")
    public void setAgrarId(Integer agrarId) {
        this.agrarId = agrarId;
    }

    @JsonProperty("field-size-sqm")
    public Integer getFieldSizeSqm() {
        return fieldSizeSqm;
    }

    @JsonProperty("field-size-sqm")
    public void setFieldSizeSqm(Integer fieldSizeSqm) {
        this.fieldSizeSqm = fieldSizeSqm;
    }

    @JsonIgnore
    public Tenant getTenant() {
        return tenant;
    }

    public void setTenant(Tenant tenant) {
        this.tenant = tenant;
    }

    @JsonIgnore
    public List<Action> getActions() {
        return actions;
    }

    public void setActions(List<Action> actions) {
        this.actions = actions;
    }
}
