package de.berckemeyer.j25.aks.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

@Component
public class TenantRlsContext {
    @PersistenceContext
    private EntityManager entityManager;

    @Value("${spring.datasource.url:}")
    private String datasourceUrl;

    public void setTenant(Long tenantId) {
        setContext(tenantId, false);
    }

    public void setPlatformAdmin() {
        setContext(null, true);
    }

    private void setContext(Long tenantId, boolean platformAdmin) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("RLS context must be set inside a database transaction");
        }
        // H2 is used for application-level tests; PostgreSQL enforces RLS in production.
        if (datasourceUrl.startsWith("jdbc:h2:")) {
            return;
        }
        entityManager.createNativeQuery("SELECT set_config('app.tenant_id', :tenantId, TRUE)")
                .setParameter("tenantId", tenantId == null ? "" : tenantId.toString())
                .getSingleResult();
        entityManager.createNativeQuery("SELECT set_config('app.platform_admin', :platformAdmin, TRUE)")
                .setParameter("platformAdmin", Boolean.toString(platformAdmin))
                .getSingleResult();
    }
}
