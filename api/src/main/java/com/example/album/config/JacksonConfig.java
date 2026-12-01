package com.example.album.config;

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.MapperFeature;
import tools.jackson.databind.cfg.CoercionAction;
import tools.jackson.databind.cfg.CoercionInputShape;
import tools.jackson.databind.cfg.MutableCoercionConfig;
import tools.jackson.databind.type.LogicalType;

/**
 * Strict JSON input: a value must already have the JSON type of its field. Jackson's defaults
 * silently coerce {@code "1999"} or {@code 1999.9} to the integer {@code 1999}, {@code 123} to the
 * string {@code "123"}, and so on; here every such coercion fails, which surfaces as {@code 400
 * MALFORMED_BODY}. Applies to the Spring MVC mapper (Boot's auto-configured {@code JsonMapper}).
 */
@Configuration(proxyBeanMethods = false)
public class JacksonConfig {

  @Bean
  JsonMapperBuilderCustomizer strictScalarCoercion() {
    return builder ->
        builder
            .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS)
            .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
            .withCoercionConfig(
                LogicalType.Integer,
                c ->
                    fail(
                        c,
                        CoercionInputShape.String,
                        CoercionInputShape.EmptyString,
                        CoercionInputShape.Float,
                        CoercionInputShape.Boolean))
            .withCoercionConfig(
                LogicalType.Float,
                c ->
                    fail(
                        c,
                        CoercionInputShape.String,
                        CoercionInputShape.EmptyString,
                        CoercionInputShape.Boolean))
            .withCoercionConfig(
                LogicalType.Boolean,
                c ->
                    fail(
                        c,
                        CoercionInputShape.String,
                        CoercionInputShape.EmptyString,
                        CoercionInputShape.Integer,
                        CoercionInputShape.Float))
            .withCoercionConfig(
                LogicalType.Textual,
                c ->
                    fail(
                        c,
                        CoercionInputShape.Integer,
                        CoercionInputShape.Float,
                        CoercionInputShape.Boolean));
  }

  private static void fail(MutableCoercionConfig config, CoercionInputShape... shapes) {
    for (CoercionInputShape shape : shapes) {
      config.setCoercion(shape, CoercionAction.Fail);
    }
  }
}
