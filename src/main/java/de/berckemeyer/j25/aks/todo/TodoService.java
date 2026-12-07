package de.berckemeyer.j25.aks.todo;

import java.util.List;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import de.berckemeyer.j25.aks.auth.TenantRlsContext;
import de.berckemeyer.j25.aks.tenant.Tenant;
import de.berckemeyer.j25.aks.tenant.TenantRepository;

@Service
public class TodoService {
    private final TodoRepository todoRepository;
    private final TenantRepository tenantRepository;
    private final TenantRlsContext tenantRlsContext;

    public TodoService(TodoRepository todoRepository, TenantRepository tenantRepository, TenantRlsContext tenantRlsContext) {
        this.todoRepository = todoRepository;
        this.tenantRepository = tenantRepository;
        this.tenantRlsContext = tenantRlsContext;
    }

    @Transactional(readOnly = true)
    public List<Todo> getAll(Long tenantId) {
        setTenant(tenantId);
        return todoRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Optional<Todo> getById(Long tenantId, Long id) {
        setTenant(tenantId);
        return todoRepository.findById(id);
    }

    @Transactional
    public Todo create(Long tenantId, Todo todo) {
        setTenant(tenantId);
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Tenant not found"));
        todo.setTenant(tenant);
        return todoRepository.save(todo);
    }

    private void setTenant(Long tenantId) {
        if (tenantId == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "JWT has no tenant");
        }
        tenantRlsContext.setTenant(tenantId);
    }
}
