package com.shedplanner.planner.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.shedplanner.planner.domain.ProjectParameter;
import com.shedplanner.planner.domain.ShedProject;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class UkPlanningInputsTest {

  @Test
  void parsesDefaultsWhenNullOrUnset() {
    UkPlanningInputs fromNull = UkPlanningInputs.fromProject(null);
    assertThat(fromNull.enabled()).isFalse();
    assertThat(fromNull.within2mOfBoundary()).isFalse();
    assertThat(fromNull.landDesignation()).isEqualTo(UkPlanningInputs.LAND_NONE);
    assertThat(fromNull.gardenAreaM2()).isNull();
    assertThat(fromNull.frontOfHouse()).isFalse();
    assertThat(fromNull.raisedPlatform()).isFalse();
    assertThat(fromNull.over20mFromHouse()).isFalse();

    ShedProject empty = new ShedProject("u1", "Shed", "Desc", Instant.now(), Instant.now());
    UkPlanningInputs fromEmpty = UkPlanningInputs.fromProject(empty);
    assertThat(fromEmpty.enabled()).isFalse();
    assertThat(fromEmpty.landDesignation()).isEqualTo(UkPlanningInputs.LAND_NONE);
    assertThat(fromEmpty.gardenAreaM2()).isNull();
  }

  @Test
  void parsesAllFlagsBoundaryLandDesignationAndGardenArea() {
    ShedProject project = new ShedProject("u1", "Shed", "Desc", Instant.now(), Instant.now());
    project.addParameter(new ProjectParameter(" UK_PLANNING_CHECK ", "TRUE", ""));
    project.addParameter(new ProjectParameter("uk_planning_boundary", "WITHIN_2M", ""));
    project.addParameter(
        new ProjectParameter("uk_planning_land_designation", "DESIGNATED_LAND", ""));
    project.addParameter(new ProjectParameter("uk_planning_garden_area", " 120.5 ", "m2"));
    project.addParameter(new ProjectParameter("uk_planning_front_of_house", "true", ""));
    project.addParameter(new ProjectParameter("uk_planning_raised_platform", "true", ""));
    project.addParameter(new ProjectParameter("uk_planning_over_20m_from_house", "true", ""));

    UkPlanningInputs inputs = UkPlanningInputs.fromProject(project);
    assertThat(inputs.enabled()).isTrue();
    assertThat(inputs.within2mOfBoundary()).isTrue();
    assertThat(inputs.landDesignation()).isEqualTo(UkPlanningInputs.LAND_DESIGNATED);
    assertThat(inputs.gardenAreaM2()).isEqualTo(120.5);
    assertThat(inputs.frontOfHouse()).isTrue();
    assertThat(inputs.raisedPlatform()).isTrue();
    assertThat(inputs.over20mFromHouse()).isTrue();
  }

  @Test
  void handlesListedBuildingInvalidLandAndInvalidGardenAreas() {
    ShedProject listed = new ShedProject("u1", "Shed", "Desc", Instant.now(), Instant.now());
    listed.addParameter(
        new ProjectParameter("uk_planning_land_designation", "listed_building", ""));
    listed.addParameter(new ProjectParameter("uk_planning_garden_area", "0", "m2"));
    listed.addParameter(new ProjectParameter("uk_planning_front_of_house", "false", ""));
    listed.addParameter(new ProjectParameter("uk_planning_raised_platform", null, ""));

    UkPlanningInputs inputs = UkPlanningInputs.fromProject(listed);
    assertThat(inputs.landDesignation()).isEqualTo(UkPlanningInputs.LAND_LISTED_BUILDING);
    assertThat(inputs.gardenAreaM2()).isNull();
    assertThat(inputs.frontOfHouse()).isFalse();
    assertThat(inputs.raisedPlatform()).isFalse();

    ShedProject badValues = new ShedProject("u1", "Shed", "Desc", Instant.now(), Instant.now());
    badValues.addParameter(new ProjectParameter("uk_planning_land_designation", "unknown", ""));
    badValues.addParameter(new ProjectParameter("uk_planning_garden_area", "-10", "m2"));
    assertThat(UkPlanningInputs.fromProject(badValues).landDesignation())
        .isEqualTo(UkPlanningInputs.LAND_NONE);
    assertThat(UkPlanningInputs.fromProject(badValues).gardenAreaM2()).isNull();

    ShedProject nonNumeric = new ShedProject("u1", "Shed", "Desc", Instant.now(), Instant.now());
    nonNumeric.addParameter(new ProjectParameter("uk_planning_garden_area", "abc", "m2"));
    nonNumeric.addParameter(new ProjectParameter("uk_planning_land_designation", "  ", ""));
    assertThat(UkPlanningInputs.fromProject(nonNumeric).gardenAreaM2()).isNull();
    assertThat(UkPlanningInputs.fromProject(nonNumeric).landDesignation())
        .isEqualTo(UkPlanningInputs.LAND_NONE);

    ShedProject nanArea = new ShedProject("u1", "Shed", "Desc", Instant.now(), Instant.now());
    nanArea.addParameter(new ProjectParameter("uk_planning_garden_area", "NaN", "m2"));
    assertThat(UkPlanningInputs.fromProject(nanArea).gardenAreaM2()).isNull();
  }
}
