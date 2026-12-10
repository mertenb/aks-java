package de.berckemeyer.j25.aks;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import de.berckemeyer.j25.aks.auth.LoginRequest;
import de.berckemeyer.j25.aks.auth.RefreshRequest;
import de.berckemeyer.j25.aks.auth.RegisterRequest;
import de.berckemeyer.j25.aks.user.User;
import de.berckemeyer.j25.aks.user.UserRepository;

@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class AksApplicationTests {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtDecoder jwtDecoder;

    @Test
    void contextLoads() {
    }

    @Test
    void usersReceiveUniqueHandlesAndCanHaveNoPasswordHash() {
        User firstUser = userRepository.saveAndFlush(new User("passkey-one@example.com", null));
        User secondUser = userRepository.saveAndFlush(new User("passkey-two@example.com", null));

        assertThat(firstUser.getUserHandle()).isNotNull();
        assertThat(secondUser.getUserHandle()).isNotEqualTo(firstUser.getUserHandle());
        assertThat(firstUser.getPasswordHash()).isNull();
    }

	@Test
	void protectedApiRejectsRequestsWithoutJwt() throws Exception {
	    mockMvc.perform(get("/api/fields"))
	            .andExpect(status().isUnauthorized());
	}

	@Test
	void loginRejectsUnknownCredentialsAndLogsUnauthorizedStatus(CapturedOutput output) throws Exception {
	    mockMvc.perform(post("/api/auth/token")
	                    .contentType(MediaType.APPLICATION_JSON)
	                    .content(objectMapper.writeValueAsString(
	                            new LoginRequest("unknown@example.com", "not-a-valid-password"))))
	            .andExpect(status().isUnauthorized());

	    assertThat(output.toString())
	            .contains("Response status: POST /api/auth/token -> 401");
	}

	@Test
	void publicRegistrationCreatesTenantAndAdminAccount() throws Exception {
	    String email = "signup-" + System.nanoTime() + "@example.com";
	    String password = "a-secure-test-password";
	    MvcResult registration = mockMvc.perform(post("/api/auth/register")
	                    .contentType(MediaType.APPLICATION_JSON)
	                    .content(objectMapper.writeValueAsString(
	                            new RegisterRequest("Workspace " + System.nanoTime(), email, password))))
	            .andExpect(status().isCreated())
	            .andReturn();
	    Long tenantId = objectMapper.readTree(registration.getResponse().getContentAsString())
	            .get("id")
	            .asLong();

	    MvcResult login = mockMvc.perform(post("/api/auth/token")
	                    .contentType(MediaType.APPLICATION_JSON)
	                    .content(objectMapper.writeValueAsString(java.util.Map.of(
	                            "email", email,
	                            "password", password))))
	            .andExpect(status().isOk())
	            .andReturn();
	    String initialToken = objectMapper.readTree(login.getResponse().getContentAsString())
	            .get("accessToken")
	            .asString();
	    mockMvc.perform(get("/api/fields").header(HttpHeaders.AUTHORIZATION, "Bearer " + initialToken))
	            .andExpect(status().isForbidden());

	    MvcResult selection = mockMvc.perform(post("/api/auth/select-tenant")
	                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + initialToken)
	                    .contentType(MediaType.APPLICATION_JSON)
	                    .content(objectMapper.writeValueAsString(java.util.Map.of("tenantId", tenantId))))
	            .andExpect(status().isOk())
	            .andReturn();
	    var selectedResponse = objectMapper.readTree(selection.getResponse().getContentAsString());
	    assertThat(selectedResponse.get("tenants").get(0).get("id").asLong()).isEqualTo(tenantId);
	    String selectedToken = selectedResponse.get("accessToken").asString();
	    assertThat(selectedToken).isNotEqualTo(initialToken);
	    Number selectedTenantId = jwtDecoder.decode(selectedToken).getClaim("tenant_id");
	    assertThat(selectedTenantId.longValue()).isEqualTo(tenantId);
	    mockMvc.perform(get("/api/fields").header(HttpHeaders.AUTHORIZATION, "Bearer " + selectedToken))
	            .andExpect(status().isOk());
	}

	@Test
	void loginIssuesVerifiablePlatformTokenButDataApiRequiresTenantClaim() throws Exception {
	    String email = "platform-test@example.com";
	    String password = "test-platform-password";
	    User platformAdmin = new User(email, passwordEncoder.encode(password));
	    platformAdmin.setPlatformAdmin(true);
	    userRepository.save(platformAdmin);

	    MvcResult login = mockMvc.perform(post("/api/auth/token")
	                    .contentType(MediaType.APPLICATION_JSON)
	                    .content(objectMapper.writeValueAsString(new LoginRequest(email, password))))
	            .andExpect(status().isOk())
	            .andReturn();
	    String token = objectMapper.readTree(login.getResponse().getContentAsString())
	            .get("accessToken")
	            .asString();
	    String refreshToken = objectMapper.readTree(login.getResponse().getContentAsString())
	            .get("refreshToken")
	            .asString();

	    mockMvc.perform(get("/api/fields").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
	            .andExpect(status().isForbidden());
	    mockMvc.perform(get("/api/tenant-users").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
	            .andExpect(status().isForbidden());

	    MvcResult refresh = mockMvc.perform(post("/api/auth/refresh")
	                    .contentType(MediaType.APPLICATION_JSON)
	                    .content(objectMapper.writeValueAsString(new RefreshRequest(refreshToken))))
	            .andExpect(status().isOk())
	            .andReturn();
	    String rotatedRefreshToken = objectMapper.readTree(refresh.getResponse().getContentAsString())
	            .get("refreshToken")
	            .asString();
	    org.assertj.core.api.Assertions.assertThat(rotatedRefreshToken).isNotEqualTo(refreshToken);

	    mockMvc.perform(post("/api/auth/refresh")
	                    .contentType(MediaType.APPLICATION_JSON)
	                    .content(objectMapper.writeValueAsString(new RefreshRequest(refreshToken))))
	            .andExpect(status().isUnauthorized());
	    mockMvc.perform(post("/api/auth/refresh")
	                    .contentType(MediaType.APPLICATION_JSON)
	                    .content(objectMapper.writeValueAsString(new RefreshRequest(rotatedRefreshToken))))
	            .andExpect(status().isOk());
	}
}
