package de.berckemeyer.j25.aks.tenantuser;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface TenantUserRepository extends JpaRepository<TenantUser, Long> {
    Optional<TenantUser> findByTenant_IdAndUser_Id(Long tenantId, Long userId);

    Optional<TenantUser> findByTenant_IdAndUser_Email(Long tenantId, String email);

    List<TenantUser> findAllByUser_IdOrderByTenant_NameAscTenant_LocationAsc(Long userId);

    List<TenantUser> findAllByTenant_IdOrderByUser_EmailAsc(Long tenantId);

    long countByTenant_IdAndRole_Name(Long tenantId, String roleName);
}
