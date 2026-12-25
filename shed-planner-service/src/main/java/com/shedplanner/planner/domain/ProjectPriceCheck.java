package com.shedplanner.planner.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "project_price_checks")
@Getter
@Setter
@NoArgsConstructor
public class ProjectPriceCheck {

  @Id
  @Column(name = "project_id", nullable = false)
  private UUID projectId;

  @Column(name = "owner_id", nullable = false, length = 64)
  private String ownerId;

  @Column(name = "region", nullable = false, length = 100)
  private String region;

  @Column(name = "model_name", nullable = false, length = 64)
  private String modelName;

  @Column(name = "summary", nullable = false, length = 2000)
  private String summary;

  @Column(name = "static_total_gbp", nullable = false, precision = 12, scale = 2)
  private BigDecimal staticTotalGbp;

  @Column(name = "live_total_gbp", nullable = false, precision = 12, scale = 2)
  private BigDecimal liveTotalGbp;

  @Column(name = "difference_gbp", nullable = false, precision = 12, scale = 2)
  private BigDecimal differenceGbp;

  @Lob
  @Column(name = "items_json", nullable = false)
  private String itemsJson;

  @Lob
  @Column(name = "sources_json", nullable = false)
  private String sourcesJson;

  @Lob
  @Column(name = "search_queries_json", nullable = false)
  private String searchQueriesJson;

  @Column(name = "checked_at", nullable = false)
  private Instant checkedAt;

  public ProjectPriceCheck(UUID projectId, String ownerId, String region) {
    this.projectId = projectId;
    this.ownerId = ownerId;
    this.region = region;
  }
}
