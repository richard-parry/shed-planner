package com.shedplanner.jsf.web;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shedplanner.jsf.dto.Shed3dGeometryDto;

/** Serializes backend {@link Shed3dGeometryDto} payloads into compact JSON for Three.js. */
final class ShedGeometryJsonSupport {

  private static final ObjectMapper MAPPER = new ObjectMapper();

  private ShedGeometryJsonSupport() {}

  /**
   * Serializes a 3D shed geometry payload into a JSON string for the frontend Three.js viewer.
   *
   * <p>Returns an empty string when {@code geometry} is {@code null}. Otherwise serializes the DTO
   * using the shared Jackson {@link ObjectMapper}, returning an empty string if serialization fails
   * with a {@link JsonProcessingException}.
   *
   * @param geometry the backend 3D geometry DTO to serialize, may be {@code null}
   * @return compact JSON representation of {@code geometry}, or {@code ""} if {@code null} or
   *     unserializable
   */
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
