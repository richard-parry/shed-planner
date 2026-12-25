package com.shedplanner.jsf.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.shedplanner.jsf.config.H2ConsoleProperties;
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
    H2ConsoleProperties h2Properties = new H2ConsoleProperties("", "   ", "./data");
    bean = new AdminDbBean(session, properties, h2Properties, notifier);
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
  void exposesConsoleAuthUrlsAndJdbcUrlsFromServiceDefaultsWhenOverridesBlank() {
    assertThat(bean.getAuthH2AuthUrl()).isEqualTo("http://localhost:8081/h2-console-auth");
    assertThat(bean.getPlannerH2AuthUrl()).isEqualTo("http://localhost:8082/h2-console-auth");
    assertThat(bean.getAuthJdbcUrl())
        .isEqualTo("jdbc:h2:file:./data/shed-planner-auth-db;AUTO_SERVER=TRUE");
    assertThat(bean.getPlannerJdbcUrl())
        .isEqualTo("jdbc:h2:file:./data/shed-planner-service-db;AUTO_SERVER=TRUE");
  }

  @Test
  void usesExplicitBrowserConsoleUrlsAndContainerDataDir() {
    ServiceClientProperties serviceProperties =
        new ServiceClientProperties(
            "http://shed-planner-auth:8081", "http://shed-planner-service:8082");
    H2ConsoleProperties h2Properties =
        new H2ConsoleProperties(
            " http://localhost:8081/ ", "http://localhost:8082/", " /app/data/ ");
    AdminDbBean dockerBean = new AdminDbBean(session, serviceProperties, h2Properties, notifier);

    assertThat(dockerBean.getAuthH2AuthUrl()).isEqualTo("http://localhost:8081/h2-console-auth");
    assertThat(dockerBean.getPlannerH2AuthUrl()).isEqualTo("http://localhost:8082/h2-console-auth");
    assertThat(dockerBean.getAuthJdbcUrl())
        .isEqualTo("jdbc:h2:file:/app/data/shed-planner-auth-db;AUTO_SERVER=TRUE");
    assertThat(dockerBean.getPlannerJdbcUrl())
        .isEqualTo("jdbc:h2:file:/app/data/shed-planner-service-db;AUTO_SERVER=TRUE");
  }

  @Test
  void fallsBackWhenOverridesAndDataDirAreNullOrRoot() {
    ServiceClientProperties serviceProperties =
        new ServiceClientProperties("http://localhost:8081", "http://localhost:8082/");
    AdminDbBean nullBean =
        new AdminDbBean(
            session, serviceProperties, new H2ConsoleProperties(null, null, null), notifier);

    assertThat(nullBean.getAuthH2AuthUrl()).isEqualTo("http://localhost:8081/h2-console-auth");
    assertThat(nullBean.getPlannerH2AuthUrl()).isEqualTo("http://localhost:8082/h2-console-auth");
    assertThat(nullBean.getAuthJdbcUrl())
        .isEqualTo("jdbc:h2:file:./data/shed-planner-auth-db;AUTO_SERVER=TRUE");

    H2ConsoleProperties blankDataDir = new H2ConsoleProperties(null, null, "   ");
    assertThat(blankDataDir.effectiveDataDir()).isEqualTo("./data");

    H2ConsoleProperties rootDataDir = new H2ConsoleProperties(null, null, "/");
    assertThat(rootDataDir.effectiveDataDir()).isEqualTo("/");
  }
}
