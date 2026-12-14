package back.controller;

import back.model.RegistroModel;
import back.repository.UsuarioRepository;
import back.repository.UserFollowRepository;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import com.devconnect.DevConnectApplication;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = DevConnectApplication.class)
@AutoConfigureMockMvc
class AuthControllerTests {

    private static final String PASSWORD = "Password123!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private UserFollowRepository followRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtEncoder jwtEncoder;

    @BeforeEach
    void clearUsers() {
        followRepository.deleteAll();
        usuarioRepository.deleteAll();
    }

    @Test
    void registerCreatesUserWithHashedPasswordAndSafeResponse() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registrationJson("ana@example.com", "ana_dev")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.email").value("ana@example.com"))
                .andExpect(jsonPath("$.senha").doesNotExist())
                .andExpect(jsonPath("$.password_hash").doesNotExist());

        RegistroModel saved = usuarioRepository.findByEmail("ana@example.com").orElseThrow();
        assertNotEquals(PASSWORD, saved.getSenha());
        assertTrue(saved.getSenha().startsWith("$2"));
    }

    @Test
    void registerRejectsDuplicateEmail() throws Exception {
        register("ana@example.com", "ana_dev");

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registrationJson("ANA@example.com", "ana_other")))
                .andExpect(status().isConflict());
    }

    @Test
    void registerRejectsDuplicateUsername() throws Exception {
        register("ana@example.com", "ana_dev");

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registrationJson("other@example.com", "ANA_DEV")))
                .andExpect(status().isConflict());
    }

    @Test
    void loginReturnsJwtAndRejectsIncorrectPassword() throws Exception {
        register("ana@example.com", "ana_dev");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson("ana@example.com", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson("ana@example.com", "incorrecta")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Email ou senha incorretos."));
    }

    @Test
    void meRejectsRequestWithoutToken() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void corsAllowsLocalOriginsMethodsAndBearerHeadersOnRegistrationPreflight() throws Exception {
        String[] origins = {
                "http://localhost:5500",
                "http://localhost:3000",
                "http://localhost:5173"
        };
        String[] methods = {"GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"};

        for (String origin : origins) {
            for (String method : methods) {
                mockMvc.perform(options("/api/auth/register")
                                .header("Origin", origin)
                                .header("Access-Control-Request-Method", method)
                                .header("Access-Control-Request-Headers", "authorization,content-type"))
                        .andExpect(status().isOk())
                        .andExpect(header().string("Access-Control-Allow-Origin", origin))
                        .andExpect(header().string("Access-Control-Allow-Methods", containsString(method)))
                        .andExpect(header().string("Access-Control-Allow-Headers", containsString("authorization")))
                        .andExpect(header().string("Access-Control-Allow-Headers", containsString("content-type")));
            }
        }
    }

    @Test
    void meReturnsOnlyPublicUserFieldsWithValidToken() throws Exception {
        register("ana@example.com", "ana_dev");
        String token = loginAndGetToken();

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("ana@example.com"))
                .andExpect(jsonPath("$.nickname").value("ana_dev"))
                .andExpect(jsonPath("$.senha").doesNotExist())
                .andExpect(jsonPath("$.password_hash").doesNotExist());
    }

    @Test
    void meRejectsExpiredToken() throws Exception {
        String token = tokenFor("ana@example.com", Instant.now().minusSeconds(60));

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void meRejectsMalformedToken() throws Exception {
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized());
    }

    private void register(String email, String nickname) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registrationJson(email, nickname)))
                .andExpect(status().isCreated());
    }

    private String loginAndGetToken() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson("ana@example.com", PASSWORD)))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());
        return response.get("accessToken").asText();
    }

    private String tokenFor(String subject, Instant expiresAt) {
        Instant issuedAt = expiresAt.minusSeconds(60);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("devconnect")
                .subject(subject)
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(),
                claims
        )).getTokenValue();
    }

    private String registrationJson(String email, String nickname) {
        return """
                {
                  "nome": "Ana Dev",
                  "nickname": "%s",
                  "email": "%s",
                  "senha": "%s"
                }
                """.formatted(nickname, email, PASSWORD);
    }

    private String loginJson(String email, String password) {
        return """
                {
                  "email": "%s",
                  "password": "%s"
                }
                """.formatted(email, password);
    }
}
