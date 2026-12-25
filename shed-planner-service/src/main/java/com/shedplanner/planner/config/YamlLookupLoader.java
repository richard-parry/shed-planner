package com.shedplanner.planner.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.springframework.beans.factory.config.YamlMapFactoryBean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;

/** Loads immutable typed lookup objects from YAML resources using Spring's safe YAML parser. */
public final class YamlLookupLoader {

  private static final ObjectMapper MAPPER = new ObjectMapper();

  private YamlLookupLoader() {}

  public static <T> T loadClasspath(String path, Class<T> targetType) {
    return load(new ClassPathResource(path), targetType);
  }

  public static <T> T load(Resource resource, Class<T> targetType) {
    if (resource == null || !resource.exists()) {
      throw new IllegalStateException("YAML lookup resource does not exist: " + resource);
    }
    YamlMapFactoryBean factory = new YamlMapFactoryBean();
    factory.setResources(resource);
    Map<String, Object> raw = factory.getObject();
    if (raw == null || raw.isEmpty()) {
      throw new IllegalStateException("YAML lookup resource is empty: " + resource);
    }
    return MAPPER.convertValue(raw, targetType);
  }
}
