package com.shedplanner.jsf.web;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shedplanner.jsf.dto.Shed3dGeometryDto;

/** Serializes backend {@link Shed3dGeometryDto} payloads into compact JSON for Three.js. */
final class ShedGeometryJsonSupport {

  private static final ObjectMapper MAPPER = new ObjectMapper();

  private ShedGeometryJsonSupport() {}

  static String toJson(Shed3dGeometryDto geometry) {
    if (geometry == null) {
      return "";
    }
    try {
      return MAPPER.writeValueAsString(geometry);
    } catch (JsonProcessingException ex) {
      return "";
    }
  }
}
