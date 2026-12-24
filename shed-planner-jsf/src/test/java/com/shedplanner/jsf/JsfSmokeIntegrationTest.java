package com.shedplanner.jsf;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class JsfSmokeIntegrationTest {

  @Autowired private TestRestTemplate restTemplate;

  @Test
  void rendersLoginAndRegisterPages() {
    ResponseEntity<String> loginPage = restTemplate.getForEntity("/login.xhtml", String.class);
    assertThat(loginPage.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(loginPage.getBody()).contains("Sign In");
    assertThat(loginPage.getBody()).contains("loginForm");
    assertThat(loginPage.getBody()).contains("brand-link");
    assertThat(loginPage.getBody()).contains("/projects.xhtml");

    ResponseEntity<String> registerPage =
        restTemplate.getForEntity("/register.xhtml", String.class);
    assertThat(registerPage.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(registerPage.getBody()).contains("Create Account");
    assertThat(registerPage.getBody()).contains("registerForm");
  }

  @Test
  void redirectsUnauthenticatedUserFromNewProjectAndProjectsPages() {
    ResponseEntity<String> newProjectPage =
        restTemplate.getForEntity("/new-project.xhtml", String.class);
    assertThat(newProjectPage.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(newProjectPage.getBody()).contains("Sign In");

    ResponseEntity<String> projectsPage =
        restTemplate.getForEntity("/projects.xhtml", String.class);
    assertThat(projectsPage.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(projectsPage.getBody()).contains("Sign In");

    ResponseEntity<String> adminDbPage = restTemplate.getForEntity("/admin-db.xhtml", String.class);
    assertThat(adminDbPage.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(adminDbPage.getBody()).contains("Sign In");

    ResponseEntity<String> adminSuppliersPage =
        restTemplate.getForEntity("/admin-suppliers.xhtml", String.class);
    assertThat(adminSuppliersPage.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(adminSuppliersPage.getBody()).contains("Sign In");

    ResponseEntity<String> projectPlanPage =
        restTemplate.getForEntity("/project-plan.xhtml", String.class);
    assertThat(projectPlanPage.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(projectPlanPage.getBody()).contains("Sign In");

    ResponseEntity<String> geminiSettingsPage =
        restTemplate.getForEntity("/gemini-settings.xhtml", String.class);
    assertThat(geminiSettingsPage.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(geminiSettingsPage.getBody()).contains("Sign In");
  }
}
