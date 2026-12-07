package de.berckemeyer.j25.aks.action;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

class ActionControllerTest {

    private final ActionService actionService = mock(ActionService.class);
    private final ActionController controller = new ActionController(actionService);
    private final Jwt jwt = mock(Jwt.class);

    @BeforeEach
    void setUpRequestContext() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/actions");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        when(jwt.getClaim("tenant_id")).thenReturn(1L);
    }

    @AfterEach
    void clearRequestContext() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void getByNameReturnsNotFoundWhenThereAreNoMatches() {
        when(actionService.getByName(1L, "missing")).thenReturn(List.of());

        ResponseEntity<List<Action>> response = controller.getByName(jwt, "missing");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void getByIdReturnsNotFoundWhenThereIsNoMatch() {
        when(actionService.getById(1L, 7L)).thenReturn(Optional.empty());

        ResponseEntity<Action> response = controller.getById(jwt, 7L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void createReturnsCreatedWithLocation() {
        Action action = new Action();
        action.setId(7L);
        when(actionService.create(1L, action)).thenReturn(action);

        ResponseEntity<Action> response = controller.create(jwt, action);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isSameAs(action);
        assertThat(response.getHeaders().getLocation()).hasToString("http://localhost/api/actions/7");
    }
}
