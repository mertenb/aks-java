package de.berckemeyer.j25.aks.todo;

import java.net.URI;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import de.berckemeyer.j25.aks.auth.TenantClaims;

@RestController
@RequestMapping("/api/todos")
public class TodoController {
    private final TodoService todoService;

    public TodoController(TodoService todoService) {
        this.todoService = todoService;
    }

    @GetMapping
    public List<Todo> getAll(@AuthenticationPrincipal Jwt jwt) {
        return todoService.getAll(TenantClaims.tenantId(jwt));
    }

    @GetMapping("/{id}")
    public ResponseEntity<Todo> getById(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return ResponseEntity.of(todoService.getById(TenantClaims.tenantId(jwt), id));
    }

    @PostMapping
    public ResponseEntity<Todo> create(@AuthenticationPrincipal Jwt jwt, @RequestBody Todo newTodo) {
        Todo saved = todoService.create(TenantClaims.tenantId(jwt), newTodo);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(saved.getId())
                .toUri();
        return ResponseEntity.created(location).body(saved);
    }

}
