package net.bugleplanet.backend.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.extern.log4j.Log4j2;
import net.bugleplanet.backend.entity.User;
import net.bugleplanet.backend.service.GoogleAccountService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;

// After Google has authenticated the user: find or create the account and send the browser back to the frontend
// with our own JWT in the URL fragment (a fragment is never sent to a server)
@Log4j2
@Component
public class GoogleLoginSuccessHandler implements AuthenticationSuccessHandler {
    private final GoogleAccountService accounts;
    private final JwtService jwtService;
    private final String frontendUrl;

    public GoogleLoginSuccessHandler(GoogleAccountService accounts, JwtService jwtService,
                                     @Value("${app.frontend-url}") String frontendUrl) {
        this.accounts = accounts;
        this.jwtService = jwtService;
        this.frontendUrl = frontendUrl.replaceAll("/+$", "");
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) throws IOException {
        String target;
        try {
            User user = accounts.findOrCreate((OAuth2User) authentication.getPrincipal());
            if (!user.isEnabled())
                throw new IllegalStateException("The account is blocked");
            target = UriComponentsBuilder.fromUriString(frontendUrl).path("/oauth-callback")
                    .fragment("token=" + jwtService.issue(user)).build().toUriString();
        } catch (RuntimeException e) {
            log.error("Google login failed after authentication", e);
            target = frontendUrl + "/login?error=google";
        } finally {
            // The handshake used a short-lived session; the API itself stays stateless
            SecurityContextHolder.clearContext();
            HttpSession session = request.getSession(false);
            if (session != null)
                session.invalidate();
        }
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        response.sendRedirect(target);
    }
}
