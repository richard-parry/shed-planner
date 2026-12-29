package com.shedplanner.jsf.config;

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
   * Loads a typed lookup configuration object from a classpath YAML resource.
   *
   * <p>Used during static lookup initialization to materialize immutable option tables from bundled
   * resources. Internally wraps {@code path} in a Spring {@link ClassPathResource} and delegates to
   * {@link #load(Resource, Class)}.
   *
   * @param <T> the target lookup type to deserialize into
   * @param path classpath-relative path to the YAML file
   * @param targetType target class passed to Jackson conversion
   * @return the populated lookup object of type {@code targetType}
   * @throws IllegalStateException if the classpath resource does not exist or parses to an empty
   *     map
   */
  public static <T> T loadClasspath(String path, Class<T> targetType) {
    return load(new ClassPathResource(path), targetType);
  }

  /**
   * Loads and converts a Spring {@link Resource} containing YAML into an instance of the requested
   * type.
   *
   * <p>Used as the core YAML-to-POJO loader for JSF configuration lookups. Internally validates
   * that {@code resource} is non-null and exists, parses it into a {@link Map} via {@link
   * YamlMapFactoryBean} (preventing arbitrary YAML type instantiation), verifies the resulting map
   * is non-empty, and converts it with a shared Jackson {@link ObjectMapper}.
   *
   * @param <T> the target lookup type to deserialize into
   * @param resource Spring resource pointing to the YAML document
   * @param targetType target class to bind the parsed YAML map into
   * @return the converted lookup instance
   * @throws IllegalStateException if {@code resource} is null, missing, or produces an empty YAML
   *     map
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
