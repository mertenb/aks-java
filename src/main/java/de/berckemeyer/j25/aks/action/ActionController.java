package de.berckemeyer.j25.aks.action;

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
@RequestMapping("/api/actions")
public class ActionController {
    private final ActionService actionService;

    public ActionController(ActionService actionService) {
        this.actionService = actionService;
    }

    @GetMapping
    public List<Action> getAll(@AuthenticationPrincipal Jwt jwt) {
        return actionService.getAll(TenantClaims.tenantId(jwt));
    }

    @GetMapping("/{id}")
    public ResponseEntity<Action> getById(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return ResponseEntity.of(actionService.getById(TenantClaims.tenantId(jwt), id));
    }

    @GetMapping("/name/{name}")
    public ResponseEntity<List<Action>> getByName(@AuthenticationPrincipal Jwt jwt, @PathVariable String name) {
        List<Action> actions = actionService.getByName(TenantClaims.tenantId(jwt), name);
        return actions.isEmpty() ? ResponseEntity.notFound().build() : ResponseEntity.ok(actions);
    }

    @PostMapping
    public ResponseEntity<Action> create(@AuthenticationPrincipal Jwt jwt, @RequestBody Action newAction) {
        Action saved = actionService.create(TenantClaims.tenantId(jwt), newAction);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(saved.getId())
                .toUri();
        return ResponseEntity.created(location).body(saved);
    }
}
