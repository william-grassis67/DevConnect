package back.controller;

import back.model.RegistroModel;
import back.repository.UsuarioRepository;
import back.repository.UserFollowRepository;
import com.devconnect.DevConnectApplication;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = DevConnectApplication.class)
@AutoConfigureMockMvc
class UserFeatureTests {

    private static final String PASSWORD = "SecurePassword123!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private UserFollowRepository followRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void clearUsers() {
        followRepository.deleteAll();
        usuarioRepository.deleteAll();
    }

    @Test
    void followIsIdempotentAndUpdatesProfileAndConnectionCounts() throws Exception {
        long followerId = register("ana@example.com", "ana_dev");
        long targetId = register("bruno@example.com", "bruno_dev");
        String token = login("ana@example.com");

        mockMvc.perform(post("/api/users/{id}/follow", targetId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.following").value(true))
                .andExpect(jsonPath("$.targetFollowerCount").value(1))
                .andExpect(jsonPath("$.currentFollowingCount").value(1));

        mockMvc.perform(post("/api/users/{id}/follow", targetId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.targetFollowerCount").value(1));
        assertEquals(1, followRepository.count());

        mockMvc.perform(get("/api/users/{id}/profile", targetId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.following").value(true))
                .andExpect(jsonPath("$.followerCount").value(1))
                .andExpect(jsonPath("$.followingCount").value(0));

        mockMvc.perform(get("/api/users/{id}/followers", targetId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].nickname").value("ana_dev"));
        mockMvc.perform(get("/api/users/{id}/following", followerId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].nickname").value("bruno_dev"));

        mockMvc.perform(delete("/api/users/{id}/follow", targetId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.following").value(false))
                .andExpect(jsonPath("$.targetFollowerCount").value(0))
                .andExpect(jsonPath("$.currentFollowingCount").value(0));
        assertEquals(0, followRepository.count());
    }

    @Test
    void followingSelfAndCallingPrivateUserRoutesWithoutJwtAreRejected() throws Exception {
        long userId = register("ana@example.com", "ana_dev");
        String token = login("ana@example.com");

        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/users/search").param("query", "ana"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/users/{id}/follow", userId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("invalid_user_request"));
        assertEquals(0, followRepository.count());
    }

    @Test
    void userSearchIsPagedAndReturnsOnlyPublicFieldsAndProfileCanBeEdited() throws Exception {
        register("ana@example.com", "ana_dev");
        register("bruno@example.com", "bruno_dev");
        String token = login("ana@example.com");

        mockMvc.perform(get("/api/users/search")
                        .header("Authorization", bearer(token))
                        .param("query", "BRUNO")
                        .param("page", "0")
                        .param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].nickname").value("bruno_dev"))
                .andExpect(jsonPath("$.content[0].email").doesNotExist())
                .andExpect(jsonPath("$.content[0].senha").doesNotExist())
                .andExpect(jsonPath("$.totalElements").value(1));

        mockMvc.perform(get("/api/users/search")
                        .header("Authorization", bearer(token))
                        .param("query", "ana")
                        .param("size", "51"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/users/me/profile")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"Ana Carvalho","nickname":"ana_carvalho","bio":"Java e APIs"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Ana Carvalho"))
                .andExpect(jsonPath("$.nickname").value("ana_carvalho"))
                .andExpect(jsonPath("$.bio").value("Java e APIs"));

        assertEquals("ana_carvalho",
                usuarioRepository.findByEmail("ana@example.com").orElseThrow().getNickname());

        mockMvc.perform(put("/api/users/me/profile")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"Ana Carvalho","nickname":"bruno_dev","bio":""}
                                """))
                .andExpect(status().isConflict());
    }

    @Test
    void avatarUploadUsesGeneratedNameIsPubliclyReadableAndCanBeRemoved() throws Exception {
        long userId = register("ana@example.com", "ana_dev");
        String token = login("ana@example.com");
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "user-controlled-name.exe",
                MediaType.IMAGE_PNG_VALUE,
                validPng());

        mockMvc.perform(multipart("/api/users/me/avatar")
                        .file(file)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avatarUrl").value("/api/users/" + userId + "/avatar"));

        String avatarKey = usuarioRepository.findByEmail("ana@example.com")
                .orElseThrow()
                .getAvatarKey();
        assertNotNull(avatarKey);
        assertTrue(avatarKey.matches("^[a-f0-9-]{36}\\.png$"));
        assertNotEquals("user-controlled-name.exe", avatarKey);

        mockMvc.perform(get("/api/users/{id}/avatar", userId))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .content().contentType(MediaType.IMAGE_PNG));

        mockMvc.perform(delete("/api/users/me/avatar")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avatarUrl").doesNotExist());
        assertNull(usuarioRepository.findByEmail("ana@example.com").orElseThrow().getAvatarKey());
        mockMvc.perform(get("/api/users/{id}/avatar", userId))
                .andExpect(status().isNotFound());
    }

    @Test
    void avatarRejectsExecutablePayloadAndOversizedImage() throws Exception {
        register("ana@example.com", "ana_dev");
        String token = login("ana@example.com");

        mockMvc.perform(multipart("/api/users/me/avatar")
                        .file(new MockMultipartFile(
                                "file", "fake.png", MediaType.IMAGE_PNG_VALUE, "MZ-not-an-image".getBytes()))
                        .header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("invalid_avatar"));

        byte[] oversized = new byte[5 * 1024 * 1024 + 1];
        mockMvc.perform(multipart("/api/users/me/avatar")
                        .file(new MockMultipartFile(
                                "file", "large.png", MediaType.IMAGE_PNG_VALUE, oversized))
                        .header("Authorization", bearer(token)))
                        .andExpect(status().isBadRequest())
                        .andExpect(jsonPath("$.message").value("A foto deve ter no máximo 5 MB."));
    }

    private long register(String email, String nickname) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"Nome Teste","nickname":"%s","email":"%s","senha":"%s"}
                                """.formatted(nickname, email, PASSWORD)))
                .andExpect(status().isCreated());
        RegistroModel user = usuarioRepository.findByEmail(email).orElseThrow();
        return user.getId();
    }

    private String login(String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s"}
                                """.formatted(email, PASSWORD)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());
        return response.get("accessToken").asText();
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    private static byte[] validPng() throws Exception {
        BufferedImage image = new BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return output.toByteArray();
    }
}
