package lab.springsecurity.csrf;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

@SpringJUnitConfig(
        classes = {
            SafeSessionSecurityConfig.class,
            SpaCsrfFilterChainTest.MvcConfig.class,
            SpaCsrfFilterChainTest.CsrfEndpoint.class
        })
@WebAppConfiguration
class SpaCsrfFilterChainTest {

    private MockMvc mvc;

    @BeforeEach
    void setUp(@Autowired WebApplicationContext context) {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void post_cookieWithoutHeader_isForbidden() throws Exception {
        Cookie token = fetchToken();

        var response =
                mvc.perform(post("/api/csrf-probe").with(user("alice")).cookie(token))
                        .andReturn()
                        .getResponse();

        assertThat(response.getStatus()).isEqualTo(403);
    }

    @Test
    void post_cookieValueEchoedInHeader_reachesController() throws Exception {
        Cookie token = fetchToken();

        var response =
                mvc.perform(
                                post("/api/csrf-probe")
                                        .with(user("alice"))
                                        .cookie(token)
                                        .header("X-XSRF-TOKEN", token.getValue()))
                        .andReturn()
                        .getResponse();

        assertThat(response.getStatus()).isEqualTo(204);
    }

    private Cookie fetchToken() throws Exception {
        Cookie token =
                mvc.perform(get("/api/csrf-probe").with(user("alice")))
                        .andReturn()
                        .getResponse()
                        .getCookie("XSRF-TOKEN");
        assertThat(token).isNotNull();
        return token;
    }

    @Configuration
    @EnableWebMvc
    static class MvcConfig {}

    @RestController
    static class CsrfEndpoint {

        @GetMapping("/api/csrf-probe")
        @ResponseStatus(HttpStatus.NO_CONTENT)
        void getProbe() {}

        @PostMapping("/api/csrf-probe")
        @ResponseStatus(HttpStatus.NO_CONTENT)
        void postProbe() {}
    }
}
