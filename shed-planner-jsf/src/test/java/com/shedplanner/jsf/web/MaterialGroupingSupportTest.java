package com.shedplanner.jsf.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.shedplanner.jsf.dto.MaterialItemDto;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import com.shedplanner.jsf.web.MaterialGroupingSupport.MaterialGroup;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class MaterialGroupingSupportTest {

  @Test
  void returnsEmptyForNullOrEmptyProjects() {
    assertThat(MaterialGroupingSupport.groupByCategory(null)).isEmpty();
    assertThat(MaterialGroupingSupport.groupBySupplier(null)).isEmpty();

    ProjectDetailDto empty = projectWith(List.of());
    assertThat(MaterialGroupingSupport.groupByCategory(empty)).isEmpty();
    assertThat(MaterialGroupingSupport.groupBySupplier(empty)).isEmpty();
  }

  @Test
  void groupsByCanonicalCategoryOrderAndComputesUnitPricesAndSubtotals() {
    ProjectDetailDto project =
        projectWith(
            List.of(
                new MaterialItemDto(
                    "Screws",
                    new BigDecimal("2"),
                    "boxes",
                    new BigDecimal("29.00"),
                    "Screwfix",
                    "Fixings & Hardware"),
                new MaterialItemDto(
                    "Timber",
                    new BigDecimal("10"),
                    "m",
                    new BigDecimal("36.00"),
                    "Travis Perkins",
                    "Wall Framing"),
                new MaterialItemDto(
                    "Slabs",
                    new BigDecimal("0"),
                    "slabs",
                    new BigDecimal("12.00"),
                    "Travis Perkins",
                    "Base & Floor"),
                new MaterialItemDto("Custom", BigDecimal.ONE, "kit", null, " ", " "),
                new MaterialItemDto(
                    "Custom",
                    BigDecimal.ONE,
                    "kit",
                    new BigDecimal("5.00"),
                    "Jewson",
                    "Custom Cat"),
                new MaterialItemDto(
                    "***", BigDecimal.ONE, "***", new BigDecimal("2.00"), "Jewson", "Cladding")));

    List<MaterialGroup> byCat = MaterialGroupingSupport.groupByCategory(project);
    assertThat(byCat)
        .extracting(MaterialGroup::title)
        .containsExactly(
            "Base & Floor",
            "Wall Framing",
            "Cladding",
            "Fixings & Hardware",
            "Custom Cat",
            "General Materials");
    assertThat(byCat.get(0).subtotal()).isEqualByComparingTo("12.00");
    assertThat(byCat.get(0).items().get(0).unitPrice()).isEqualByComparingTo("12.00");
    assertThat(byCat.get(1).items().get(0).unitPrice()).isEqualByComparingTo("3.60");
    assertThat(byCat.get(3).items().get(0).unitPrice()).isEqualByComparingTo("14.50");
    assertThat(byCat.get(5).items().get(0).itemKey()).isEqualTo("custom-kit");
    assertThat(byCat.get(4).items().get(0).itemKey()).isEqualTo("custom-kit-2");
    assertThat(byCat.get(5).items().get(0).suggestedSupplier()).isEqualTo("General Merchant");
    assertThat(byCat.get(5).items().get(0).estimatedCost()).isEqualByComparingTo("0.00");
  }

  @Test
  void groupsBySupplierAlphabeticallyWithSubtotals() {
    ProjectDetailDto project =
        projectWith(
            List.of(
                new MaterialItemDto(
                    "Felt", BigDecimal.ONE, "roll", new BigDecimal("34.00"), "Jewson", "Roofing"),
                new MaterialItemDto(
                    "Screws",
                    BigDecimal.ONE,
                    "box",
                    new BigDecimal("14.50"),
                    "Screwfix",
                    "Fixings & Hardware"),
                new MaterialItemDto(
                    "Nails",
                    BigDecimal.ONE,
                    "pack",
                    new BigDecimal("12.00"),
                    "Screwfix",
                    "Fixings & Hardware")));

    List<MaterialGroup> bySupplier = MaterialGroupingSupport.groupBySupplier(project);
    assertThat(bySupplier).extracting(MaterialGroup::title).containsExactly("Jewson", "Screwfix");
    assertThat(bySupplier.get(1).itemCount()).isEqualTo(2);
    assertThat(bySupplier.get(1).subtotal()).isEqualByComparingTo("26.50");
  }

  private static ProjectDetailDto projectWith(List<MaterialItemDto> materials) {
    return new ProjectDetailDto(
        UUID.randomUUID(),
        "u1",
        "Shed",
        "Desc",
        Instant.now(),
        "<svg/>",
        "<svg/>",
        List.of(),
        materials,
        List.of(),
        List.of(),
        null,
        null,
        List.of(),
        List.of());
  }
}
