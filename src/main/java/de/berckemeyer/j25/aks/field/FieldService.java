package de.berckemeyer.j25.aks.field;

import java.util.List;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import de.berckemeyer.j25.aks.action.Action;
import de.berckemeyer.j25.aks.action.ActionRepository;
import de.berckemeyer.j25.aks.auth.TenantRlsContext;
import de.berckemeyer.j25.aks.tenant.Tenant;
import de.berckemeyer.j25.aks.tenant.TenantRepository;

@Service
public class FieldService {
    private final FieldRepository fieldRepository;
    private final ActionRepository actionRepository;
    private final TenantRepository tenantRepository;
    private final TenantRlsContext tenantRlsContext;

    public FieldService(
            FieldRepository fieldRepository,
            ActionRepository actionRepository,
            TenantRepository tenantRepository,
            TenantRlsContext tenantRlsContext) {
        this.fieldRepository = fieldRepository;
        this.actionRepository = actionRepository;
        this.tenantRepository = tenantRepository;
        this.tenantRlsContext = tenantRlsContext;
    }

    @Transactional(readOnly = true)
    public List<Field> getAll(Long tenantId) {
        setTenant(tenantId);
        return fieldRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Optional<Field> getById(Long tenantId, Long id) {
        setTenant(tenantId);
        return fieldRepository.findById(id);
    }

    @Transactional(readOnly = true)
    public List<Field> getByName(Long tenantId, String name) {
        setTenant(tenantId);
        return fieldRepository.findByName(name);
    }

    @Transactional(readOnly = true)
    public Optional<List<Action>> getActions(Long tenantId, Long fieldId) {
        setTenant(tenantId);
        if (!fieldRepository.existsById(fieldId)) {
            return Optional.empty();
        }
        return Optional.of(actionRepository.findByFieldId(fieldId));
    }

    @Transactional
    public Field create(Long tenantId, Field newField) {
        newField.setTenant(requireTenant(tenantId));
        if (newField.getFieldSizeSqm() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Field size is required");
        }
        return fieldRepository.save(newField);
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
