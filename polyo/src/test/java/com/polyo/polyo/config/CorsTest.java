package com.polyo.polyo.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.polyo.polyo.auth.AuthService;
import com.polyo.polyo.auth.UserRepository;

class CorsTest {
  private static final String NO_DATABASE =
      "spring.autoconfigure.exclude=org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration";

  @Nested
  @SpringBootTest(
      classes = SwaggerAccessTest.WebTestApplication.class,
      properties = {NO_DATABASE, "app.cors.allowed-origins=https://polyo.vercel.app,https://polyo-*.vercel.app"})
  @AutoConfigureMockMvc
  class WithAllowedOrigins {
    @MockitoBean UserRepository userRepository;
    @MockitoBean AuthService authService;
    @Autowired MockMvc mvc;

    @Test
    void preflightFromAllowedOriginNeedsNoLogin() throws Exception {
      mvc.perform(options("/api/v1/auth/me")
              .header("Origin", "https://polyo-git-develop.vercel.app")
              .header("Access-Control-Request-Method", "GET")
              .header("Access-Control-Request-Headers", "authorization"))
          .andExpect(status().isOk())
          .andExpect(header().string("Access-Control-Allow-Origin", "https://polyo-git-develop.vercel.app"))
          .andExpect(header().string("Access-Control-Allow-Headers", "authorization"));
    }

    @Test
    void unauthenticatedResponseIsReadableByAllowedOrigin() throws Exception {
      mvc.perform(get("/api/v1/auth/me").header("Origin", "https://polyo.vercel.app"))
          .andExpect(status().isUnauthorized())
          .andExpect(header().string("Access-Control-Allow-Origin", "https://polyo.vercel.app"));
    }

    @Test
    void otherOriginIsRejected() throws Exception {
      mvc.perform(get("/v3/api-docs/all").header("Origin", "https://evil.example"))
          .andExpect(status().isForbidden())
          .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }
  }

  @Nested
  @SpringBootTest(classes = SwaggerAccessTest.WebTestApplication.class, properties = NO_DATABASE)
  @AutoConfigureMockMvc
  class WithoutAllowedOrigins {
    @MockitoBean UserRepository userRepository;
    @MockitoBean AuthService authService;
    @Autowired MockMvc mvc;

    @Test
    void localProxyRequestWithForeignOriginStillWorks() throws Exception {
      mvc.perform(get("/v3/api-docs/all").header("Origin", "http://localhost:5173"))
          .andExpect(status().isOk());
    }
  }
}
