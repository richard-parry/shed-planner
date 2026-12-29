package com.shedplanner.planner.config;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Locale;
import javax.sql.DataSource;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Automatically widens legacy H2 {@code VARCHAR(4000)} instruction and SVG columns to {@code
 * VARCHAR(32000)} on startup because Hibernate {@code ddl-auto: update} does not expand existing
 * column lengths.
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class H2SchemaUpgrader implements ApplicationRunner {

  static final long TARGET_VARCHAR_LENGTH = 32_000L;
  private static final String COLUMN_LENGTH_SQL =
      "SELECT CHARACTER_MAXIMUM_LENGTH FROM INFORMATION_SCHEMA.COLUMNS"
          + " WHERE TABLE_SCHEMA = SCHEMA() AND UPPER(TABLE_NAME) = ? AND UPPER(COLUMN_NAME) = ?";

  private final JdbcTemplate jdbcTemplate;

  /**
   * Entry point invoked by Spring Boot after the application context starts.
   *
   * <p>Delegates immediately to {@link #upgradeIfNeeded()} to widen legacy H2 text columns if the
   * active datasource is H2.
   *
   * @param args startup application arguments provided by Spring Boot (unused)
   */
  @Override
  public void run(ApplicationArguments args) {
    upgradeIfNeeded();
  }

  /**
   * Checks whether the application is connected to an H2 database and widens legacy columns.
   *
   * <p>Exits early when {@link #isH2Database()} returns {@code false}; otherwise invokes {@link
   * #widenColumn(String, String)} on {@code BUILD_STAGES.INSTRUCTIONS}, {@code
   * STAGE_DIAGRAMS.CONTENT_REF}, {@code SHED_PROJECTS.FRONT_VIEW_SVG}, and {@code
   * SHED_PROJECTS.SIDE_VIEW_SVG}.
   */
  void upgradeIfNeeded() {
    if (!isH2Database()) {
      return;
    }
    widenColumn("BUILD_STAGES", "INSTRUCTIONS");
    widenColumn("STAGE_DIAGRAMS", "CONTENT_REF");
    widenColumn("SHED_PROJECTS", "FRONT_VIEW_SVG");
    widenColumn("SHED_PROJECTS", "SIDE_VIEW_SVG");
  }

  /**
   * Determines whether the configured {@code JdbcTemplate} datasource is an H2 database.
   *
   * <p>Opens a connection from the {@code JdbcTemplate}'s {@code DataSource}, reads {@code
   * DatabaseMetaData.getDatabaseProductName()}, and checks case-insensitively for {@code "H2"}.
   * Returns {@code false} if the datasource is {@code null} or if metadata inspection throws a
   * {@code SQLException} (logging a warning).
   *
   * @return {@code true} if the active datasource reports an H2 product name, {@code false}
   *     otherwise
   */
  private boolean isH2Database() {
    DataSource dataSource = jdbcTemplate.getDataSource();
    if (dataSource == null) {
      return false;
    }
    try (Connection connection = dataSource.getConnection()) {
      String productName = connection.getMetaData().getDatabaseProductName();
      return productName != null && productName.toUpperCase(Locale.ROOT).contains("H2");
    } catch (SQLException ex) {
      log.warn("Skipping H2 schema upgrade check due to connection metadata error", ex);
      return false;
    }
  }

  /**
   * Widens the given H2 column to {@code TARGET_VARCHAR_LENGTH} if it is currently narrower.
   *
   * <p>Queries {@code INFORMATION_SCHEMA.COLUMNS} in the current schema for {@code
   * CHARACTER_MAXIMUM_LENGTH}. If the column exists and its length is strictly less than {@code
   * TARGET_VARCHAR_LENGTH} (32,000), delegates to {@link #executeAlterColumn(String, String)}.
   *
   * @param tableName uppercase table name to inspect in {@code INFORMATION_SCHEMA.COLUMNS}
   * @param columnName uppercase column name to inspect in {@code INFORMATION_SCHEMA.COLUMNS}
   */
  private void widenColumn(String tableName, String columnName) {
    List<Long> lengths =
        jdbcTemplate.query(COLUMN_LENGTH_SQL, (rs, rowNum) -> rs.getLong(1), tableName, columnName);
    if (lengths.isEmpty() || lengths.get(0) >= TARGET_VARCHAR_LENGTH) {
      return;
    }
    executeAlterColumn(tableName, columnName);
  }

  /**
   * Executes the fixed {@code ALTER TABLE ... SET DATA TYPE VARCHAR(32000)} statement for a known
   * column.
   *
   * <p>Dispatches on {@code tableName + "." + columnName} across a whitelisted {@code switch} of
   * the four supported legacy columns so no dynamic SQL identifier interpolation occurs, logging an
   * informational message after each alteration.
   *
   * @param tableName uppercase table name identifying the target table
   * @param columnName uppercase column name identifying the target column
   * @throws IllegalArgumentException if the {@code tableName.columnName} pair is not in the
   *     supported whitelist
   */
  private void executeAlterColumn(String tableName, String columnName) {
    String key = tableName + "." + columnName;
    switch (key) {
      case "BUILD_STAGES.INSTRUCTIONS" -> {
        jdbcTemplate.execute(
            "ALTER TABLE build_stages ALTER COLUMN instructions SET DATA TYPE VARCHAR(32000)");
        log.info("Widened H2 column build_stages.instructions to VARCHAR(32000)");
      }
      case "STAGE_DIAGRAMS.CONTENT_REF" -> {
        jdbcTemplate.execute(
            "ALTER TABLE stage_diagrams ALTER COLUMN content_ref SET DATA TYPE VARCHAR(32000)");
        log.info("Widened H2 column stage_diagrams.content_ref to VARCHAR(32000)");
      }
      case "SHED_PROJECTS.FRONT_VIEW_SVG" -> {
        jdbcTemplate.execute(
            "ALTER TABLE shed_projects ALTER COLUMN front_view_svg SET DATA TYPE VARCHAR(32000)");
        log.info("Widened H2 column shed_projects.front_view_svg to VARCHAR(32000)");
      }
      case "SHED_PROJECTS.SIDE_VIEW_SVG" -> {
        jdbcTemplate.execute(
            "ALTER TABLE shed_projects ALTER COLUMN side_view_svg SET DATA TYPE VARCHAR(32000)");
        log.info("Widened H2 column shed_projects.side_view_svg to VARCHAR(32000)");
      }
      default -> throw new IllegalArgumentException("Unexpected H2 schema column: " + key);
    }
  }
}
