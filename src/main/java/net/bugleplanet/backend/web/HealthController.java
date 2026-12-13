package net.bugleplanet.backend.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.log4j.Log4j2;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;

@Log4j2
@Tag(name = "Health", description = "Liveness check for the hosting platform")
@SecurityRequirements
@RestController
@RequestMapping("/api")
public class HealthController {
    @Operation(summary = "Is the server alive")
    @GetMapping("/health")
    public Map<String, Object> health() {
        log.debug("Health check requested");
        return Map.of("status", "UP", "timestamp", Instant.now().toString());
    }
}
