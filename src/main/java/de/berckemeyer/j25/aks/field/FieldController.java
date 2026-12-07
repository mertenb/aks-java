package de.berckemeyer.j25.aks.field;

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

import de.berckemeyer.j25.aks.action.Action;
import de.berckemeyer.j25.aks.auth.TenantClaims;

@RestController
@RequestMapping("/api/fields")
public class FieldController {
    private final FieldService fieldService;

    public FieldController(FieldService fieldService) {
        this.fieldService = fieldService;
    }

    @GetMapping
    public List<Field> getAll(@AuthenticationPrincipal Jwt jwt) {
        return fieldService.getAll(TenantClaims.tenantId(jwt));
    }

    @GetMapping("/{id}")
    public ResponseEntity<Field> getById(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return ResponseEntity.of(fieldService.getById(TenantClaims.tenantId(jwt), id));
    }

    @GetMapping("/name/{name}")
    public ResponseEntity<List<Field>> getByName(@AuthenticationPrincipal Jwt jwt, @PathVariable String name) {
        List<Field> fields = fieldService.getByName(TenantClaims.tenantId(jwt), name);
        return fields.isEmpty() ? ResponseEntity.notFound().build() : ResponseEntity.ok(fields);
    }

    @GetMapping("/{id}/actions")
    public ResponseEntity<List<Action>> getActions(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return ResponseEntity.of(fieldService.getActions(TenantClaims.tenantId(jwt), id));
    }

    @PostMapping
    public ResponseEntity<Field> create(@AuthenticationPrincipal Jwt jwt, @RequestBody Field newField) {
        Field saved = fieldService.create(TenantClaims.tenantId(jwt), newField);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(saved.getId())
                .toUri();
        return ResponseEntity.created(location).body(saved);
    }
}
