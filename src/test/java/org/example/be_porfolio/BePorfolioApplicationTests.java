package org.example.be_porfolio;

import com.google.analytics.data.v1beta.BetaAnalyticsDataClient;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.example.be_porfolio.Entity.Project;
import org.example.be_porfolio.Repository.ProjectRepository;
import org.example.be_porfolio.Security.JwtTokenProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Date;
import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// Khai báo thẳng ở đây để thắng .env: test không bao giờ chạm DB thật
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:portfolio;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "jwt.secret=test-only-secret-0123456789-abcdefghijklmnop",
        "jwt.expiration=3600000",
        "jwt.cookie.secure=true",
        // Cổng 1 không ai nghe: lỡ có upload cũng không tới S3 thật
        "app.storage.endpoint=http://127.0.0.1:1", "app.storage.bucket=test",
        "app.storage.access-key=test", "app.storage.secret-key=test", "app.storage.project-folder=portfolio",
        "ga4.credentials.json={}",
        "app.client-ip-header=X-Test-Client-IP",
        "springdoc.api-docs.enabled=false", "springdoc.swagger-ui.enabled=false",
        "app.admin.username=owner", "app.admin.email=owner@example.com", "app.admin.password=test-password-123"
})
@AutoConfigureMockMvc
class BePorfolioApplicationTests {

    private static final String LOGIN = "{\"username\":\"owner\",\"password\":\"%s\"}";

    @Autowired MockMvc mvc;
    @Autowired ProjectRepository projects;
    @MockitoBean BetaAnalyticsDataClient ga4;

    private String adminToken() throws Exception {
        String body = mvc.perform(post("/api/auth/login").header("X-Test-Client-IP", "admin-" + System.nanoTime())
                        .contentType(MediaType.APPLICATION_JSON).content(LOGIN.formatted("test-password-123")))
                .andExpect(status().isOk())
                .andExpect(cookie().httpOnly("access_token", true))
                .andExpect(cookie().secure("access_token", true))
                .andExpect(cookie().maxAge("access_token", 3600))
                .andReturn().getResponse().getContentAsString();
        return body.replaceAll(".*\"accessToken\":\"([^\"]+)\".*", "$1");
    }

    @ParameterizedTest
    @CsvSource({
            "GET,/api/contacts", "GET,/api/projects/admin/all", "GET,/api/projects/admin/1",
            "GET,/api/dashboard/summary", "GET,/api/auth/me", "POST,/api/auth/register",
            "POST,/api/projects", "PUT,/api/projects/1", "DELETE,/api/projects/1",
            "POST,/api/certificates", "POST,/api/tech-stacks", "DELETE,/api/tech-stacks/1",
            "PUT,/api/tech-stacks/1", "PUT,/api/certificates/1", "DELETE,/api/certificates/1",
            "POST,/api/seo", "PUT,/api/profile", "POST,/api/media/upload"})
    void adminApiRejectsAnonymous(String method, String path) throws Exception {
        mvc.perform(request(HttpMethod.valueOf(method), path)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/health", "/api/projects", "/api/certificates", "/api/tech-stacks",
            "/api/profile"})
    void publicApiStaysOpen(String path) throws Exception {
        mvc.perform(get(path)).andExpect(status().isOk());
    }

    @Test
    void adminTokenWorksInHeaderButNotInQuery() throws Exception {
        String token = adminToken();
        mvc.perform(get("/api/contacts").header("Authorization", "Bearer " + token)).andExpect(status().isOk());
        mvc.perform(get("/api/contacts").param("access_token", token)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/tech-stacks").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Java\",\"category\":\"BACKEND\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void updateProjectSavesSlugThumbnailAndMedia() throws Exception {
        String token = "Bearer " + adminToken();
        String body = """
                {"title":"T","slug":"%s","thumbnail":"%s","published":true,"sortOrder":1,"techStackIds":[],
                 "mediaList":[{"mediaUrl":"%s","mediaType":"IMAGE","isThumbnail":false}]}""";
        mvc.perform(post("/api/projects").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(body.formatted("before", "a.webp", "m1.webp")))
                .andExpect(status().isOk());
        Long id = projects.findBySlug("before").orElseThrow().getId();

        mvc.perform(put("/api/projects/" + id).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(body.formatted("after", "b.webp", "m2.webp")))
                .andExpect(status().isOk());

        mvc.perform(get("/api/projects/after"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.thumbnail").value("b.webp"))
                .andExpect(jsonPath("$.mediaList.length()").value(1))
                .andExpect(jsonPath("$.mediaList[0].mediaUrl").value("m2.webp"));
    }

    @Test
    void projectStoresMobileAppLinks() throws Exception {
        String token = "Bearer " + adminToken();
        String body = """
                {"title":"T","slug":"with-app","published":true,"sortOrder":1,"techStackIds":[]%s}""";
        String store = "https://apps.apple.com/vn/app/id1";
        mvc.perform(post("/api/projects").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content(body.formatted(",\"hasMobileApp\":true,\"googlePlayUrl\":\"\",\"appStoreUrl\":\"" + store + "\"")))
                .andExpect(status().isOk());
        String url = "/api/projects/" + projects.findBySlug("with-app").orElseThrow().getId();

        // Client cũ không gửi trường app thì link vẫn còn
        mvc.perform(put(url).header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content(body.formatted("")))
                .andExpect(jsonPath("$.hasMobileApp").value(true))
                .andExpect(jsonPath("$.appStoreUrl").value(store))
                .andExpect(jsonPath("$.googlePlayUrl").isEmpty());

        mvc.perform(put(url).header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content(body.formatted(",\"hasMobileApp\":true,\"appStoreUrl\":\"javascript:alert(1)\"")))
                .andExpect(status().isBadRequest());

        mvc.perform(put(url).header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content(body.formatted(",\"hasMobileApp\":false,\"appStoreUrl\":\"" + store + "\"")))
                .andExpect(jsonPath("$.hasMobileApp").value(false))
                .andExpect(jsonPath("$.appStoreUrl").isEmpty());
    }

    @Test
    void certificateCanBeUpdatedAndDeleted() throws Exception {
        String token = "Bearer " + adminToken();
        String body = "{\"name\":\"%s\",\"organization\":\"Org\"}";
        String created = mvc.perform(post("/api/certificates").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(body.formatted("Cert cu")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String url = "/api/certificates/" + com.jayway.jsonpath.JsonPath.read(created, "$.id");

        mvc.perform(put(url).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(body.formatted("Cert moi")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Cert moi"));
        mvc.perform(put(url).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(body.formatted(" ")))
                .andExpect(status().isBadRequest());
        mvc.perform(delete(url).header("Authorization", token)).andExpect(status().isNoContent());
        mvc.perform(put(url).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(body.formatted("Cert moi")))
                .andExpect(status().isNotFound());
    }

    @Test
    void techStackCanBeUpdatedButNotToTakenName() throws Exception {
        String token = "Bearer " + adminToken();
        String body = "{\"name\":\"%s\",\"category\":\"%s\"}";
        mvc.perform(post("/api/tech-stacks").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(body.formatted("Edit A", "TOOLS")))
                .andExpect(status().isOk());
        String created = mvc.perform(post("/api/tech-stacks").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(body.formatted("Edit B", "TOOLS")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String url = "/api/tech-stacks/" + com.jayway.jsonpath.JsonPath.read(created, "$.id");

        mvc.perform(put(url).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(body.formatted("Edit B", "BACKEND")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.category").value("BACKEND"));
        mvc.perform(put(url).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(body.formatted("Edit A", "BACKEND")))
                .andExpect(status().isConflict());
        mvc.perform(put("/api/tech-stacks/999999").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(body.formatted("Edit C", "BACKEND")))
                .andExpect(status().isNotFound());
    }

    @Test
    void portraitCanBeChangedAndRemovedByAdmin() throws Exception {
        String token = "Bearer " + adminToken();
        String url = "https://cdn.example.com/portrait.webp";
        mvc.perform(put("/api/profile").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"portraitUrl\":\"" + url + "\"}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/profile")).andExpect(jsonPath("$.portraitUrl").value(url));

        mvc.perform(put("/api/profile").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"portraitUrl\":\"javascript:alert(1)\"}"))
                .andExpect(status().isBadRequest());

        mvc.perform(put("/api/profile").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"portraitUrl\":\"\"}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/profile")).andExpect(jsonPath("$.portraitUrl").isEmpty());
    }

    @Test
    void tokenSignedWithLeakedKeyIsRejected() throws Exception {
        // Khoá cũ từng nằm trong repo public
        String forged = Jwts.builder().subject("owner").claim("role", "ROLE_ADMIN")
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(Keys.hmacShaKeyFor(Decoders.BASE64.decode(
                        "bXktc3VwZXItc2VjcmV0LXN1cGVyLXNlY3JldC1rZXktMTIzNDU2Nzg5MA==")))
                .compact();
        mvc.perform(get("/api/contacts").header("Authorization", "Bearer " + forged))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void weakJwtSecretStopsStartup() {
        assertThrows(IllegalStateException.class, () -> new JwtTokenProvider("short", 1000));
        assertThrows(IllegalStateException.class,
                () -> new JwtTokenProvider("change-me-change-me-change-me-change-me", 1000));
    }

    @Test
    void draftIsHiddenFromGuests() throws Exception {
        projects.save(Project.builder().title("Draft").slug("draft").isPublished(false).techStacks(new HashSet<>()).build());
        projects.save(Project.builder().title("Live").slug("live").isPublished(true).techStacks(new HashSet<>()).build());
        mvc.perform(get("/api/projects/live")).andExpect(status().isOk());
        mvc.perform(get("/api/projects/draft").header("Authorization", "Bearer " + adminToken()))
                .andExpect(status().isOk());
        Exception e = assertThrows(Exception.class, () -> mvc.perform(get("/api/projects/draft")));
        assertEquals("Không tìm thấy dự án", e.getCause().getMessage());
    }

    @Test
    void loginIsRateLimitedPerIp() throws Exception {
        for (int i = 0; i < 10; i++) {
            mvc.perform(post("/api/auth/login").header("X-Test-Client-IP", "1.1.1.1")
                            .contentType(MediaType.APPLICATION_JSON).content(LOGIN.formatted("wrong")))
                    .andExpect(status().isUnauthorized());
        }
        mvc.perform(post("/api/auth/login").header("X-Test-Client-IP", "1.1.1.1")
                        .contentType(MediaType.APPLICATION_JSON).content(LOGIN.formatted("test-password-123")))
                .andExpect(status().isTooManyRequests());
        adminToken();
    }

    @Test
    void contactIsValidated() throws Exception {
        mvc.perform(post("/api/contacts").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"A\",\"email\":\"not-an-email\",\"message\":\"hi\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/contacts").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"A\",\"email\":\"a@example.com\",\"message\":\"hi\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void uploadRejectsBadTypeAndFolder() throws Exception {
        String auth = "Bearer " + adminToken();
        mvc.perform(multipart("/api/media/upload")
                        .file(new MockMultipartFile("file", "x.html", "text/html", new byte[]{1}))
                        .header("Authorization", auth))
                .andExpect(status().isBadRequest());
        mvc.perform(multipart("/api/media/upload")
                        .file(new MockMultipartFile("file", "x.png", "image/png", new byte[]{1}))
                        .param("folder", "../other").header("Authorization", auth))
                .andExpect(status().isBadRequest());
    }
}
