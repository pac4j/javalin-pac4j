package org.pac4j.javalin;

import org.eclipse.jetty.http.HttpTester;
import org.junit.jupiter.api.Test;
import org.pac4j.core.client.Client;
import org.pac4j.core.config.Config;
import org.pac4j.core.context.CallContext;
import org.pac4j.core.credentials.authenticator.Authenticator;
import org.pac4j.core.engine.DefaultSecurityLogic;
import org.pac4j.core.exception.CredentialsException;
import org.pac4j.core.exception.http.HttpAction;
import org.pac4j.core.exception.http.UnauthorizedAction;
import org.pac4j.http.client.direct.DirectBearerAuthClient;
import org.pac4j.http.client.direct.HeaderClient;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class SecurityHandlerIntegrationTest {
    private static final Authenticator REJECT_ALL = (ctx, credentials) -> {
        throw new CredentialsException("rejected");
    };

    @Test
    void unauthorizedResponseIncludesChallengeWithoutCredentials() throws Exception {
        var response = request(new DirectBearerAuthClient(REJECT_ALL), Map.of());

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.get("WWW-Authenticate")).startsWith("Bearer realm=");
    }

    @Test
    void unauthorizedResponseIncludesChallengeWithRejectedCredentials() throws Exception {
        var response = request(new DirectBearerAuthClient(REJECT_ALL), Map.of("Authorization", "Bearer invalid"));

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.get("WWW-Authenticate")).startsWith("Bearer realm=");
    }

    @Test
    void unauthorizedResponseOmitsBlankChallenge() throws Exception {
        var response = request(new HeaderClient("X-Token", REJECT_ALL), Map.of("X-Token", "invalid"));

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.contains("WWW-Authenticate")).isFalse();
    }

    @Test
    void unauthorizedResponseIncludesCustomContent() throws Exception {
        var client = new DirectBearerAuthClient(REJECT_ALL);
        var config = new Config(client);
        config.setSecurityLogic(new DefaultSecurityLogic() {
            @Override
            protected HttpAction unauthorized(CallContext ctx, List<Client> currentClients) {
                var action = new UnauthorizedAction();
                action.setContent("custom content");
                return action;
            }
        });

        var response = request(config, client, Map.of());

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContent()).isEqualTo("custom content");
    }

    private HttpTester.Response request(Client client, Map<String, String> headers) throws Exception {
        return request(new Config(client), client, headers);
    }

    private HttpTester.Response request(Config config, Client client, Map<String, String> headers) throws Exception {
        var handler = new SecurityHandler(config, client.getName());
        try (var server = new LocalJavalinTestServer(cfg -> cfg.routes
                .before("/protected", handler)
                .get("/protected", ctx -> ctx.result("ok")))) {
            return server.request("GET", "/protected", "", headers);
        }
    }
}
