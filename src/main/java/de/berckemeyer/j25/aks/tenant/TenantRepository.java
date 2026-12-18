package de.berckemeyer.j25.aks.tenant;

import java.util.Optional;

import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TenantRepository extends JpaRepository<Tenant, Long> {
    boolean existsByNameAndLocation(String name, String location);

    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT tenant FROM Tenant tenant WHERE tenant.id = :tenantId")
    Optional<Tenant> findByIdForUpdate(@Param("tenantId") Long tenantId);
}
