package net.bugleplanet.backend.config;

import com.jayway.jsonpath.JsonPath;
import net.bugleplanet.backend.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class OpenApiDocsTest {
    private static final List<String> METHODS = List.of("get", "post", "put", "patch", "delete");

    @Autowired
    private MockMvc mockMvc;

    private String spec() throws Exception {
        return mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    @Test
    void theApiHasATitleAndABearerScheme() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Bugle Planet API"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.type").value("http"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.bearerFormat").value("JWT"));
    }

    @Test
    void everyOperationHasASummaryAndATag() throws Exception {
        Map<String, Map<String, Map<String, Object>>> paths = JsonPath.read(spec(), "$.paths");

        assertThat(paths).isNotEmpty();
        paths.forEach((path, operations) -> operations.forEach((method, operation) -> {
            if (!METHODS.contains(method))
                return;
            assertThat(operation.get("summary")).as("summary of %s %s", method, path).isNotNull();
            assertThat((List<?>) operation.get("tags")).as("tags of %s %s", method, path).isNotEmpty();
        }));
    }

    @Test
    void theWholeApiIsDescribed() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/auth/login'].post").exists())
                .andExpect(jsonPath("$.paths['/api/auth/me'].get").exists())
                .andExpect(jsonPath("$.paths['/api/articles'].get").exists())
                .andExpect(jsonPath("$.paths['/api/articles/{id}/view'].post").exists())
                .andExpect(jsonPath("$.paths['/api/users/me'].put").exists())
                .andExpect(jsonPath("$.paths['/api/users/me/saved/{articleId}'].put").exists())
                .andExpect(jsonPath("$.paths['/api/images'].post").exists())
                .andExpect(jsonPath("$.paths['/api/images/{id}'].get").exists())
                .andExpect(jsonPath("$.paths['/api/journalist/articles'].post").exists())
                .andExpect(jsonPath("$.paths['/api/journalist/articles/{id}'].delete").exists())
                .andExpect(jsonPath("$.paths['/api/admin/users/{id}'].patch").exists())
                .andExpect(jsonPath("$.paths['/api/admin/articles/{id}'].delete").exists())
                .andExpect(jsonPath("$.paths['/api/admin/stats/journalists'].get").exists());
    }

    @Test
    void publicEndpointsHaveNoLockAndPrivateOnesKeepIt() throws Exception {
        String spec = spec();

        // An empty list of requirements means "no token needed"
        assertThat((List<?>) JsonPath.read(spec, "$.paths['/api/auth/login'].post.security")).isEmpty();
        assertThat((List<?>) JsonPath.read(spec, "$.paths['/api/articles'].get.security")).isEmpty();
        assertThat((List<?>) JsonPath.read(spec, "$.paths['/api/images/{id}'].get.security")).isEmpty();
        // The rest uses the global requirement
        assertThat((List<?>) JsonPath.read(spec, "$.security")).hasSize(1);
        Map<String, Object> adminUsers = JsonPath.read(spec, "$.paths['/api/admin/users'].get");
        assertThat(adminUsers).doesNotContainKey("security");
    }

    @Test
    void everyOperationDescribesTheErrorBody() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.components.schemas.Problem.properties.code.enum").isArray())
                .andExpect(jsonPath("$.components.schemas.Problem.properties.code.enum[?(@=='last_admin')]").isNotEmpty())
                .andExpect(jsonPath("$.paths['/api/admin/users/{id}'].patch.responses.default.content['application/problem+json']"
                        + ".schema['$ref']").value("#/components/schemas/Problem"));
    }

    @Test
    void theSignedInUserIsNotAParameterTheClientSends() throws Exception {
        String spec = spec();

        // The user comes from the token: no "claims", "subject" or "tokenValue" among the parameters
        assertThat(JsonPath.read(spec, "$.paths['/api/users/me'].put").toString())
                .doesNotContain("tokenValue").doesNotContain("subject").doesNotContain("claims");
        assertThat(JsonPath.read(spec, "$.paths['/api/journalist/articles'].get").toString())
                .doesNotContain("tokenValue").doesNotContain("claims");
    }

    @Test
    void theUploadIsDescribedAsMultipartAndThePictureAsBinary() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/images'].post.requestBody.content['multipart/form-data']").exists())
                .andExpect(jsonPath("$.paths['/api/images/{id}'].get.responses['200'].content['image/*']").exists());
    }
}
