package org.xrpl.xrpl4j.model.jackson.modules;

/*-
 * ========================LICENSE_START=================================
 * xrpl4j :: core
 * %%
 * Copyright (C) 2020 - 2026 XRPL Foundation and its contributors
 * %%
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 * =========================LICENSE_END==================================
 */

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import com.google.common.primitives.UnsignedInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.xrpl.xrpl4j.model.jackson.ObjectMapperFactory;

import java.io.IOException;

/**
 * Unit tests for {@link RequiredFields}.
 */
class RequiredFieldsTest {

  private static final String FIELD = "field";

  private final ObjectMapper objectMapper = ObjectMapperFactory.create();

  //////////////////
  // require
  //////////////////

  @Test
  void requireReturnsPresentField() throws IOException {
    final String json = "{\"field\": \"value\"}";
    try (JsonParser jsonParser = parser(json)) {
      final JsonNode field = RequiredFields.require(jsonParser, objectMapper.readTree(json), FIELD, Object.class);

      assertThat(field.asText()).isEqualTo("value");
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {"\"\"", "0", "false", "{}", "[]"})
  void requireReturnsPresentFieldWithEmptyLikeValue(final String value) throws IOException {
    final String json = "{\"field\": " + value + "}";
    try (JsonParser jsonParser = parser(json)) {
      final JsonNode node = objectMapper.readTree(json);

      assertThat(RequiredFields.require(jsonParser, node, FIELD, Object.class)).isSameAs(node.get(FIELD));
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {"{}", "{\"field\": null}", "{\"other\": \"value\"}", "{\"FIELD\": \"value\"}"})
  void requireThrowsWhenFieldIsMissingOrNull(final String json) throws IOException {
    try (JsonParser jsonParser = parser(json)) {
      final JsonNode node = objectMapper.readTree(json);

      assertThatThrownBy(() -> RequiredFields.require(jsonParser, node, FIELD, String.class))
        .isInstanceOfSatisfying(MismatchedInputException.class, exception -> {
          assertThat(exception.getOriginalMessage()).isEqualTo("Missing required field 'field'.");
          assertThat(exception.getTargetType()).isEqualTo(String.class);
          assertThat(exception.getProcessor()).isSameAs(jsonParser);
        });
    }
  }

  //////////////////
  // requireUnsignedInteger
  //////////////////

  @ParameterizedTest
  @CsvSource({
    "0,0",
    "57112015,57112015",
    "4294967295,4294967295",
    "'\"0\"',0",
    "'\"57112015\"',57112015",
    "'\"4294967295\"',4294967295"
  })
  void requireUnsignedIntegerReturnsValue(final String value, final long expected) throws IOException {
    final String json = "{\"field\": " + value + "}";
    try (JsonParser jsonParser = parser(json)) {
      final UnsignedInteger actual = RequiredFields.requireUnsignedInteger(
        jsonParser, objectMapper.readTree(json), FIELD, Object.class
      );

      assertThat(actual).isEqualTo(UnsignedInteger.valueOf(expected));
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {"{}", "{\"field\": null}"})
  void requireUnsignedIntegerThrowsWhenFieldIsMissingOrNull(final String json) throws IOException {
    try (JsonParser jsonParser = parser(json)) {
      final JsonNode node = objectMapper.readTree(json);

      assertThatThrownBy(() -> RequiredFields.requireUnsignedInteger(jsonParser, node, FIELD, String.class))
        .isInstanceOfSatisfying(MismatchedInputException.class, exception -> {
          assertThat(exception.getOriginalMessage()).isEqualTo("Missing required field 'field'.");
          assertThat(exception.getTargetType()).isEqualTo(String.class);
        });
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {
    "-1", // negative number
    "4294967296", // one more than the unsigned 32-bit maximum
    "99999999999999999999", // larger than a long
    "1.5", // fractional number
    "1.0", // floating-point number with an integral value
    "true",
    "{}",
    "[]",
    "[1]",
    "\"\"",
    "\"validated\"",
    "\"-1\"",
    "\"4294967296\"",
    "\"1.5\"",
    "\" 1\"",
    "\"0x10\""
  })
  void requireUnsignedIntegerThrowsWhenFieldIsInvalid(final String value) throws IOException {
    final String json = "{\"field\": " + value + "}";
    try (JsonParser jsonParser = parser(json)) {
      final JsonNode node = objectMapper.readTree(json);

      assertThatThrownBy(() -> RequiredFields.requireUnsignedInteger(jsonParser, node, FIELD, String.class))
        .isInstanceOfSatisfying(MismatchedInputException.class, exception -> {
          assertThat(exception.getOriginalMessage()).isEqualTo(
            "Field 'field' must be an unsigned 32-bit integer, but was " + node.get(FIELD) + "."
          );
          assertThat(exception.getTargetType()).isEqualTo(String.class);
          assertThat(exception.getProcessor()).isSameAs(jsonParser);
        });
    }
  }

  private JsonParser parser(final String json) throws IOException {
    return objectMapper.getFactory().createParser(json);
  }
}
