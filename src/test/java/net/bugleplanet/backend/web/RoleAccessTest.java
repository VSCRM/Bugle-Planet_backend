package net.bugleplanet.backend.web;

import net.bugleplanet.backend.TestcontainersConfiguration;
import net.bugleplanet.backend.entity.Role;
import net.bugleplanet.backend.entity.User;
import net.bugleplanet.backend.repository.UserRepository;
import net.bugleplanet.backend.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import({TestcontainersConfiguration.class, RoleAccessTest.RolesController.class})
class RoleAccessTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository users;

    @Autowired
    private JwtService jwtService;

    @RestController
    @RequestMapping("/api/test-roles")
    public static class RolesController {
        @GetMapping("/signed-in")
        public String signedIn() {
            return "ok";
        }

        @GetMapping("/journalist")
        @PreAuthorize("hasRole('JOURNALIST')")
        public String journalist() {
            return "ok";
        }

        @GetMapping("/admin")
        @PreAuthorize("hasRole('ADMIN')")
        public String admin() {
            return "ok";
        }
    }

    private User saveUser(Role role) {
        User user = new User();
        user.setEmail(role.name().toLowerCase() + "@example.test");
        user.setNickname("nick");
        user.setRole(role);
        return users.saveAndFlush(user);
    }

    private ResultActions call(String path, User user) throws Exception {
        var request = get("/api/test-roles/" + path);
        if (user != null)
            request.header("Authorization", "Bearer " + jwtService.issue(user));
        return mockMvc.perform(request);
    }

    @Test
    void anonymousIsAskedToSignIn() throws Exception {
        for (String path : new String[]{"signed-in", "journalist", "admin"})
            call(path, null).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("unauthorized"));
    }

    @Test
    void aUserIsAllowedOnlyWhereAnySignedInUserIs() throws Exception {
        User user = saveUser(Role.USER);

        call("signed-in", user).andExpect(status().isOk());
        call("journalist", user).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("forbidden"));
        call("admin", user).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("forbidden"));
    }

    @Test
    void aJournalistWritesButDoesNotAdminister() throws Exception {
        User journalist = saveUser(Role.JOURNALIST);

        call("signed-in", journalist).andExpect(status().isOk());
        call("journalist", journalist).andExpect(status().isOk());
        call("admin", journalist).andExpect(status().isForbidden());
    }

    @Test
    void anAdministratorAdministersButDoesNotWriteNews() throws Exception {
        User admin = saveUser(Role.ADMIN);

        call("signed-in", admin).andExpect(status().isOk());
        call("admin", admin).andExpect(status().isOk());
        call("journalist", admin).andExpect(status().isForbidden());
    }

    @Test
    void aRoleGrantedLaterWorksWithTheTokenTheUserAlreadyHas() throws Exception {
        User user = saveUser(Role.USER);
        String token = "Bearer " + jwtService.issue(user);
        mockMvc.perform(get("/api/test-roles/journalist").header("Authorization", token))
                .andExpect(status().isForbidden());

        user.setRole(Role.JOURNALIST);
        users.saveAndFlush(user);

        mockMvc.perform(get("/api/test-roles/journalist").header("Authorization", token))
                .andExpect(status().isOk());
    }
}
