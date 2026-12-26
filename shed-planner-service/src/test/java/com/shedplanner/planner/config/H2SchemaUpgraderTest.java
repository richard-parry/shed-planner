package com.shedplanner.planner.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.SQLException;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

class H2SchemaUpgraderTest {

  @Test
  void widensLegacyVarchar4000ColumnsIdempotentlyOnH2() {
    String dbUrl = "jdbc:h2:mem:upgrader_" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1";
    DriverManagerDataSource dataSource = new DriverManagerDataSource(dbUrl, "sa", "");
    JdbcTemplate jdbc = new JdbcTemplate(dataSource);

    jdbc.execute(
        "CREATE TABLE shed_projects (id UUID PRIMARY KEY, front_view_svg VARCHAR(4000),"
            + " side_view_svg VARCHAR(4000))");
    jdbc.execute(
        "CREATE TABLE build_stages (id UUID PRIMARY KEY, instructions VARCHAR(4000) NOT NULL)");
    jdbc.execute(
        "CREATE TABLE stage_diagrams (id UUID PRIMARY KEY, content_ref VARCHAR(4000) NOT NULL)");

    H2SchemaUpgrader upgrader = new H2SchemaUpgrader(jdbc);
    upgrader.run(null);

    assertThat(columnLength(jdbc, "BUILD_STAGES", "INSTRUCTIONS")).isEqualTo(32_000L);
    assertThat(columnLength(jdbc, "STAGE_DIAGRAMS", "CONTENT_REF")).isEqualTo(32_000L);
    assertThat(columnLength(jdbc, "SHED_PROJECTS", "FRONT_VIEW_SVG")).isEqualTo(32_000L);
    assertThat(columnLength(jdbc, "SHED_PROJECTS", "SIDE_VIEW_SVG")).isEqualTo(32_000L);

    String longValue = "x".repeat(10_000);
    jdbc.update(
        "INSERT INTO shed_projects (id, front_view_svg, side_view_svg) VALUES (?, ?, ?)",
        UUID.randomUUID(),
        longValue,
        longValue);
    jdbc.update(
        "INSERT INTO build_stages (id, instructions) VALUES (?, ?)", UUID.randomUUID(), longValue);
    jdbc.update(
        "INSERT INTO stage_diagrams (id, content_ref) VALUES (?, ?)", UUID.randomUUID(), longValue);

    // Running again is a safe no-op
    upgrader.run(null);
    assertThat(columnLength(jdbc, "BUILD_STAGES", "INSTRUCTIONS")).isEqualTo(32_000L);
  }

  @Test
  void skipsUpgradeWhenTablesMissingOrDatabaseIsNotH2OrUnavailable() throws Exception {
    String emptyDbUrl = "jdbc:h2:mem:empty_" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1";
    JdbcTemplate emptyJdbc = new JdbcTemplate(new DriverManagerDataSource(emptyDbUrl, "sa", ""));
    new H2SchemaUpgrader(emptyJdbc).upgradeIfNeeded();

    JdbcTemplate nullDsJdbc = new JdbcTemplate();
    new H2SchemaUpgrader(nullDsJdbc).upgradeIfNeeded();

    DataSource pgDs = mock(DataSource.class);
    Connection pgConn = mock(Connection.class);
    DatabaseMetaData pgMeta = mock(DatabaseMetaData.class);
    when(pgDs.getConnection()).thenReturn(pgConn);
    when(pgConn.getMetaData()).thenReturn(pgMeta);
    when(pgMeta.getDatabaseProductName()).thenReturn("PostgreSQL");
    JdbcTemplate pgJdbc = mock(JdbcTemplate.class);
    when(pgJdbc.getDataSource()).thenReturn(pgDs);
    new H2SchemaUpgrader(pgJdbc).upgradeIfNeeded();
    verify(pgMeta).getDatabaseProductName();
  }

  @Test
  void skipsUpgradeOnSqlExceptionAndRejectsUnexpectedColumnKey() throws Exception {
    DataSource failingDs = mock(DataSource.class);
    when(failingDs.getConnection()).thenThrow(new SQLException("boom"));
    JdbcTemplate failingJdbc = new JdbcTemplate(failingDs);
    new H2SchemaUpgrader(failingJdbc).upgradeIfNeeded();

    H2SchemaUpgrader upgrader = new H2SchemaUpgrader(failingJdbc);
    Method alter =
        H2SchemaUpgrader.class.getDeclaredMethod("executeAlterColumn", String.class, String.class);
    alter.setAccessible(true);
    assertThatThrownBy(() -> alter.invoke(upgrader, "OTHER", "COL"))
        .hasCauseInstanceOf(IllegalArgumentException.class);
  }

  private static Long columnLength(JdbcTemplate jdbc, String table, String column) {
    return jdbc.queryForObject(
        "SELECT CHARACTER_MAXIMUM_LENGTH FROM INFORMATION_SCHEMA.COLUMNS"
            + " WHERE TABLE_SCHEMA = SCHEMA() AND UPPER(TABLE_NAME) = ? AND UPPER(COLUMN_NAME) = ?",
        Long.class,
        table,
        column);
  }
}
