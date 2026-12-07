package de.berckemeyer.j25.aks.action;

import java.util.List;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import de.berckemeyer.j25.aks.auth.TenantRlsContext;
import de.berckemeyer.j25.aks.field.Field;
import de.berckemeyer.j25.aks.field.FieldRepository;
import de.berckemeyer.j25.aks.tenant.Tenant;
import de.berckemeyer.j25.aks.tenant.TenantRepository;

@Service
public class ActionService {
    private final ActionRepository actionRepository;
    private final FieldRepository fieldRepository;
    private final TenantRepository tenantRepository;
    private final TenantRlsContext tenantRlsContext;

    public ActionService(
            ActionRepository actionRepository,
            FieldRepository fieldRepository,
            TenantRepository tenantRepository,
            TenantRlsContext tenantRlsContext) {
        this.actionRepository = actionRepository;
        this.fieldRepository = fieldRepository;
        this.tenantRepository = tenantRepository;
        this.tenantRlsContext = tenantRlsContext;
    }

    @Transactional(readOnly = true)
    public List<Action> getAll(Long tenantId) {
        setTenant(tenantId);
        return actionRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Optional<Action> getById(Long tenantId, Long id) {
        setTenant(tenantId);
        return actionRepository.findById(id);
    }

    @Transactional(readOnly = true)
    public List<Action> getByName(Long tenantId, String name) {
        setTenant(tenantId);
        return actionRepository.findByName(name);
    }

    @Transactional
    public Action create(Long tenantId, Action newAction) {
        newAction.setTenant(requireTenant(tenantId));
        if (newAction.getField() != null) {
            Long fieldId = newAction.getField().getId();
            Field field = fieldId == null ? null : fieldRepository.findById(fieldId).orElse(null);
            if (field == null) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Field not found in this tenant");
            }
            newAction.setField(field);
        }
        return actionRepository.save(newAction);
    }

    private Tenant requireTenant(Long tenantId) {
        setTenant(tenantId);
        return tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Tenant not found"));
    }

    private void setTenant(Long tenantId) {
        if (tenantId == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "JWT has no tenant");
        }
        tenantRlsContext.setTenant(tenantId);
    }
}
