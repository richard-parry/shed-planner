package com.shedplanner.jsf.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.shedplanner.jsf.config.ServiceClientProperties;
import com.shedplanner.jsf.dto.AuthResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AdminDbBeanTest {

  private UserSessionBean session;
  private FacesNotifier notifier;
  private AdminDbBean bean;

  @BeforeEach
  void setUp() {
    session = new UserSessionBean("admin");
    notifier = mock(FacesNotifier.class);
    ServiceClientProperties properties =
        new ServiceClientProperties("http://localhost:8081/", "http://localhost:8082");
    bean = new AdminDbBean(session, properties, notifier);
  }

  @Test
  void initAllowsOnlyAdminUser() {
    assertThat(bean.init()).isEqualTo("/login.xhtml?faces-redirect=true");

    session.login(new AuthResponse("tok", "u1", "alice"));
    assertThat(bean.init()).isEqualTo("/projects.xhtml?faces-redirect=true");
    verify(notifier).addError("Administrator access required");

    session.login(new AuthResponse("admin-tok", "a1", "admin"));
    assertThat(bean.init()).isNull();
  }

  @Test
  void exposesConsoleAuthUrlsAndJdbcUrls() {
    assertThat(bean.getAuthH2AuthUrl()).isEqualTo("http://localhost:8081/h2-console-auth");
    assertThat(bean.getPlannerH2AuthUrl()).isEqualTo("http://localhost:8082/h2-console-auth");
    assertThat(bean.getAuthJdbcUrl())
        .isEqualTo("jdbc:h2:file:./data/shed-planner-auth-db;AUTO_SERVER=TRUE");
    assertThat(bean.getPlannerJdbcUrl())
        .isEqualTo("jdbc:h2:file:./data/shed-planner-service-db;AUTO_SERVER=TRUE");
  }
}
