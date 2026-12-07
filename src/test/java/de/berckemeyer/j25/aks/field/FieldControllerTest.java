package de.berckemeyer.j25.aks.field;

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

import de.berckemeyer.j25.aks.action.Action;

class FieldControllerTest {

    private final FieldService fieldService = mock(FieldService.class);
    private final FieldController controller = new FieldController(fieldService);
    private final Jwt jwt = mock(Jwt.class);

    @BeforeEach
    void setUpRequestContext() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/fields");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        when(jwt.getClaim("tenant_id")).thenReturn(1L);
    }

    @AfterEach
    void clearRequestContext() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void getByNameReturnsNotFoundWhenThereAreNoMatches() {
        when(fieldService.getByName(1L, "missing")).thenReturn(List.of());

        ResponseEntity<List<Field>> response = controller.getByName(jwt, "missing");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void getActionsReturnsNotFoundWhenFieldDoesNotExist() {
        when(fieldService.getActions(1L, 1L)).thenReturn(Optional.empty());

        ResponseEntity<List<Action>> response = controller.getActions(jwt, 1L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void getActionsReturnsActionsOfField() {
        Action action = new Action();
        action.setName("open");
        when(fieldService.getActions(1L, 1L)).thenReturn(Optional.of(List.of(action)));

        ResponseEntity<List<Action>> response = controller.getActions(jwt, 1L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsExactly(action);
    }

    @Test
    void createReturnsCreatedWithLocation() {
        Field field = new Field();
        field.setId(9L);
        when(fieldService.create(1L, field)).thenReturn(field);

        ResponseEntity<Field> response = controller.create(jwt, field);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isSameAs(field);
        assertThat(response.getHeaders().getLocation()).hasToString("http://localhost/api/fields/9");
    }
}
