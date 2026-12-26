package com.shedplanner.jsf.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.shedplanner.jsf.dto.Shed3dGeometryDto;
import com.shedplanner.jsf.dto.ShedOpeningDto;
import java.util.List;
import org.junit.jupiter.api.Test;

class ShedGeometryJsonSupportTest {

  @Test
  void serializesGeometryPayloadAndHandlesNull() {
    assertThat(ShedGeometryJsonSupport.toJson(null)).isEmpty();
    Shed3dGeometryDto geom =
        new Shed3dGeometryDto(
            new Shed3dGeometryDto.Dimensions3d(2.4, 3.0, 2.2, 2.69, false),
            new Shed3dGeometryDto.Roof3d("Apex Roof", 22.5, 0.497, 0.3, false, false, false, false),
            new Shed3dGeometryDto.Base3d("Paving Slabs", true, false, false, 0, 0),
            new Shed3dGeometryDto.Framing3d(400, 47, 75, 100, 75, false, "None"),
            new Shed3dGeometryDto.Appearance3d(
                "Tongue and Groove", "Felt", "Shed Paint", "Sage", "#7d947b", "#3f4a56", "#5c6f5a"),
            List.of(new ShedOpeningDto("D1", "DOOR", "FRONT", 775, 850, 1900, 0, "Single Door")));
    String json = ShedGeometryJsonSupport.toJson(geom);
    assertThat(json).contains("\"claddingHex\":\"#7d947b\"", "\"id\":\"D1\"");
  }
}
