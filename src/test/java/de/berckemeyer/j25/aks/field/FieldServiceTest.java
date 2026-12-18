package de.berckemeyer.j25.aks.field;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import de.berckemeyer.j25.aks.action.ActionRepository;
import de.berckemeyer.j25.aks.auth.TenantRlsContext;
import de.berckemeyer.j25.aks.tenant.Tenant;
import de.berckemeyer.j25.aks.tenant.TenantRepository;

class FieldServiceTest {
    private final FieldRepository fieldRepository = mock(FieldRepository.class);
    private final ActionRepository actionRepository = mock(ActionRepository.class);
    private final TenantRepository tenantRepository = mock(TenantRepository.class);
    private final TenantRlsContext tenantRlsContext = mock(TenantRlsContext.class);
    private final FieldService fieldService =
            new FieldService(fieldRepository, actionRepository, tenantRepository, tenantRlsContext);

    @Test
    void createRejectsFieldWithoutRequiredSize() {
        when(tenantRepository.findById(1L)).thenReturn(Optional.of(new Tenant("tenant", "0000 UndefinedLocation")));

        assertThatThrownBy(() -> fieldService.create(1L, new Field()))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(exception -> assertThat(((ResponseStatusException) exception).getStatusCode())
                        .isEqualTo(HttpStatus.BAD_REQUEST));

        verify(fieldRepository, never()).save(org.mockito.ArgumentMatchers.any());
    }
}
