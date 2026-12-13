package net.bugleplanet.backend.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.*;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import net.bugleplanet.backend.error.ErrorCode;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.web.bind.annotation.AuthenticationPrincipal;

import java.util.Arrays;

// The description of the API at /v3/api-docs and in Swagger UI (/swagger-ui.html)
@Configuration
public class OpenApiConfig {
    static final String BEARER = "bearerAuth";

    static {
        // The signed-in user comes from the token, so it is not a parameter the client sends
        SpringDocUtils.getConfig()
                .addAnnotationsToIgnore(AuthenticationPrincipal.class)
                .addRequestWrapperToIgnore(Jwt.class);
    }

    @Bean
    OpenAPI bugleOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Bugle Planet API")
                        .version("1.0.0")
                        .description("""
                                Backend of the Bugle Planet news portal (Kalush).
                                
                                **Sign-in.** `POST /api/auth/login` returns a token. Press *Authorize* and paste it \
                                (without the word Bearer). Endpoints with no lock are public.
                                
                                **Roles.** `USER` reads and saves news, `JOURNALIST` also writes news, `ADMIN` manages \
                                users and moderates. A role change or a block works at once.
                                
                                **Language.** Send `Accept-Language: uk` or `en`; news text comes back in that language \
                                (Ukrainian when there is no translation).
                                
                                **Errors.** Every error is an RFC 9457 problem (`application/problem+json`) with a stable \
                                machine-readable `code`; the frontend translates errors by that code."""))
                .components(new Components().addSecuritySchemes(BEARER, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")))
                // Everything needs the token unless the method says otherwise (@SecurityRequirements)
                .addSecurityItem(new SecurityRequirement().addList(BEARER));
    }

    // One shared description of the error body, and it is the "default" answer of every operation
    @Bean
    OpenApiCustomizer problemResponses() {
        return openApi -> {
            StringSchema code = new StringSchema();
            code.setEnum(Arrays.stream(ErrorCode.values()).map(ErrorCode::value).toList());
            code.setDescription("Stable error code; the frontend translates errors by it");

            ObjectSchema problem = new ObjectSchema();
            problem.setDescription("RFC 9457 problem details");
            problem.addProperty("type", new StringSchema().example("about:blank"));
            problem.addProperty("title", new StringSchema().example("Not Found"));
            problem.addProperty("status", new IntegerSchema().example(404));
            problem.addProperty("detail", new StringSchema().example("Article not found"));
            problem.addProperty("instance", new StringSchema().example("/api/articles/999"));
            problem.addProperty("code", code);
            problem.addProperty("fieldErrors", new MapSchema().additionalProperties(new StringSchema())
                    .description("Only for invalid_input: the message of the first error of every field"));
            problem.addProperty("retryAfterMinutes", new IntegerSchema()
                    .description("Only for rate_limit: how long to wait"));
            openApi.getComponents().addSchemas("Problem", problem);

            ApiResponse error = new ApiResponse()
                    .description("Error")
                    .content(new Content().addMediaType("application/problem+json",
                            new MediaType().schema(new Schema<>().$ref("#/components/schemas/Problem"))));
            openApi.getPaths().values().forEach(path -> path.readOperations().forEach(operation -> {
                if (operation.getResponses() == null)
                    operation.setResponses(new ApiResponses());
                if (!operation.getResponses().containsKey("default"))
                    operation.getResponses().addApiResponse("default", error);
            }));
        };
    }
}
