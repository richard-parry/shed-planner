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

  /**
   * Loads and converts a classpath YAML resource into an immutable target object.
   *
   * <p>Wraps {@code path} in a {@code ClassPathResource} and delegates to {@link #load(Resource,
   * Class)}.
   *
   * @param <T> target type to deserialize the YAML content into
   * @param path classpath-relative path to the YAML resource
   * @param targetType target class to bind the parsed YAML map into
   * @return an instance of {@code targetType} populated from the YAML file
   * @throws IllegalStateException if the resource does not exist or parses to an empty map
   */
  public static <T> T loadClasspath(String path, Class<T> targetType) {
    return load(new ClassPathResource(path), targetType);
  }

  /**
   * Parses a Spring {@code Resource} containing YAML and converts it into {@code targetType}.
   *
   * <p>Verifies that {@code resource} is non-null and exists, loads it through Spring's {@code
   * YamlMapFactoryBean}, rejects null or empty maps, and converts the resulting {@code Map} into
   * {@code targetType} using Jackson's {@code ObjectMapper.convertValue}.
   *
   * @param <T> target type to deserialize the YAML content into
   * @param resource Spring {@code Resource} pointing to the YAML document
   * @param targetType target class to bind the parsed YAML map into
   * @return an instance of {@code targetType} populated from the YAML resource
   * @throws IllegalStateException if {@code resource} is {@code null}, missing, or empty
   */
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
