package com.shedplanner.planner.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class UnitFormatSupportTest {

  @Test
  void formatsImperialAndDualMeasurementsAccurately() {
    assertThat(UnitFormatSupport.formatFeetInches(3.048)).isEqualTo("10ft");
    assertThat(UnitFormatSupport.formatFeetInches(2.4)).isEqualTo("7ft 10in");
    assertThat(UnitFormatSupport.formatFeetInches(3.0)).isEqualTo("9ft 10in");
    assertThat(UnitFormatSupport.formatFeetInches(4.5)).isEqualTo("14ft 9in");

    assertThat(UnitFormatSupport.formatSpacingInches(400)).isEqualTo("16in");
    assertThat(UnitFormatSupport.formatSpacingInches(600)).isEqualTo("24in");

    assertThat(UnitFormatSupport.formatTimberDual(UkSpanTables.STUD_2X4))
        .isEqualTo("47x100mm (2x4)");
    assertThat(UnitFormatSupport.formatTimberDual(UkSpanTables.STUD_2X3))
        .isEqualTo("47x75mm (2x3)");

    assertThat(UnitFormatSupport.formatThicknessDual(9)).isEqualTo("9mm (3/8in)");
    assertThat(UnitFormatSupport.formatThicknessDual(18)).isEqualTo("18mm (3/4in)");
    assertThat(UnitFormatSupport.formatThicknessDual(22)).isEqualTo("22mm (7/8in)");
    assertThat(UnitFormatSupport.formatThicknessDual(12)).isEqualTo("12mm (0.5in)");

    assertThat(UnitFormatSupport.formatDualMeters(2.4)).isEqualTo("2.4m (7ft 10in)");
    assertThat(UnitFormatSupport.escapeSvgText("A & B <C> \"D\" 'E'"))
        .isEqualTo("A &amp; B &lt;C&gt; &quot;D&quot; E");
    assertThat(UnitFormatSupport.toSqFt(39)).isEqualTo(420L);
  }
}
