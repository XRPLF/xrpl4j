package org.xrpl.xrpl4j.model.jackson.modules;

/*-
 * ========================LICENSE_START=================================
 * xrpl4j :: model
 * %%
 * Copyright (C) 2020 - 2022 XRPL Foundation and its contributors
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

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import com.google.common.primitives.UnsignedInteger;

/**
 * Helpers for custom deserializers that read required fields out of a {@link JsonNode} tree.
 */
final class RequiredFields {

  /**
   * No-args constructor, to prevent instantiation.
   */
  private RequiredFields() {
  }

  /**
   * Gets a required field from {@code node}, failing with a descriptive {@link MismatchedInputException} rather than
   * a {@link NullPointerException} when the field is absent or is a JSON {@code null}.
   *
   * @param jsonParser The {@link JsonParser} being read, used for location information.
   * @param node       The {@link JsonNode} to read the field from.
   * @param fieldName  The name of the required field.
   * @param targetType The type being deserialized.
   *
   * @return The non-null {@link JsonNode} for {@code fieldName}.
   *
   * @throws MismatchedInputException If {@code node} has no value for {@code fieldName}.
   */
  static JsonNode require(
    final JsonParser jsonParser,
    final JsonNode node,
    final String fieldName,
    final Class<?> targetType
  ) throws MismatchedInputException {
    final JsonNode field = node.get(fieldName);
    if (field == null || field.isNull()) {
      throw MismatchedInputException.from(
        jsonParser, targetType, String.format("Missing required field '%s'.", fieldName)
      );
    }
    return field;
  }

  /**
   * Gets a required field from {@code node} as an {@link UnsignedInteger}, failing with a descriptive
   * {@link MismatchedInputException} when the field is absent, is a JSON {@code null}, or is not an integer in the
   * unsigned 32-bit range. Both JSON numbers and numeric JSON strings are accepted.
   *
   * @param jsonParser The {@link JsonParser} being read, used for location information.
   * @param node       The {@link JsonNode} to read the field from.
   * @param fieldName  The name of the required field.
   * @param targetType The type being deserialized.
   *
   * @return The {@link UnsignedInteger} value of {@code fieldName}.
   *
   * @throws MismatchedInputException If {@code node} has no valid unsigned 32-bit integer for {@code fieldName}.
   */
  static UnsignedInteger requireUnsignedInteger(
    final JsonParser jsonParser,
    final JsonNode node,
    final String fieldName,
    final Class<?> targetType
  ) throws MismatchedInputException {
    final JsonNode field = require(jsonParser, node, fieldName, targetType);
    if (field.isIntegralNumber() || field.isTextual()) {
      try {
        return UnsignedInteger.valueOf(field.asText());
      } catch (NumberFormatException e) {
        // Fall through to the mismatch below.
      }
    }
    throw MismatchedInputException.from(
      jsonParser,
      targetType,
      String.format("Field '%s' must be an unsigned 32-bit integer, but was %s.", fieldName, field)
    );
  }
}
