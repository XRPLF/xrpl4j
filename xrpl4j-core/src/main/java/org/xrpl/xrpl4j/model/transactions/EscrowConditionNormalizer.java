package org.xrpl.xrpl4j.model.transactions;

/*-
 * ========================LICENSE_START=================================
 * xrpl4j :: model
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

import com.google.common.annotations.VisibleForTesting;
import com.google.common.base.Preconditions;
import com.google.common.io.BaseEncoding;
import com.ripple.cryptoconditions.Condition;
import com.ripple.cryptoconditions.CryptoConditionReader;
import com.ripple.cryptoconditions.CryptoConditionWriter;
import com.ripple.cryptoconditions.der.DerEncodingException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Arrays;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/**
 * Keeps the typed and raw forms of an escrow's {@code "Condition"} field consistent.
 *
 * <p>This class is only public because the escrow types that use it live in several packages. It is not intended to be
 * used outside of xrpl4j.</p>
 *
 * <p>The raw value is always the source of truth, because xrpld accepts conditions that cannot be represented by a
 * {@link Condition}. For example, xrpld accepts DER length fields that are padded with leading zeros. Such a condition
 * either fails to parse, or parses but is written back as different bytes, which would change the hash of the
 * transaction that contains it.</p>
 */
public final class EscrowConditionNormalizer {

  private static final Logger LOGGER = LoggerFactory.getLogger(EscrowConditionNormalizer.class);

  /**
   * No-args Constructor to prevent instantiation.
   */
  private EscrowConditionNormalizer() {
  }

  /**
   * Try to get {@code condition} and {@code conditionRawValue} to match, so that both are present where possible.
   *
   * <ul>
   *   <li>If neither is present, {@code escrow} is returned unchanged.</li>
   *   <li>If both are present, they are checked for equivalence and {@code escrow} is returned unchanged.</li>
   *   <li>If only {@code condition} is present, the raw value is populated from it.</li>
   *   <li>If only {@code conditionRawValue} is present, the condition is populated from it, unless a {@link Condition}
   *   cannot represent the raw value exactly. In that case {@code escrow} is returned unchanged, so that only the raw
   *   value is present.</li>
   * </ul>
   *
   * @param escrow                The object that contains the condition.
   * @param condition             The typed condition of {@code escrow}, if any.
   * @param conditionRawValue     The hex-encoded condition of {@code escrow}, if any.
   * @param withCondition         Creates a copy of {@code escrow} with the supplied typed condition.
   * @param withConditionRawValue Creates a copy of {@code escrow} with the supplied hex-encoded condition.
   * @param <T>                   The type of {@code escrow}.
   *
   * @return A normalized {@code escrow}.
   *
   * @throws IllegalStateException If both forms are present but are not equivalent.
   */
  public static <T> T normalize(
    final T escrow,
    final Optional<Condition> condition,
    final Optional<String> conditionRawValue,
    final Function<Condition, T> withCondition,
    final Function<String, T> withConditionRawValue
  ) {
    Objects.requireNonNull(escrow);
    Objects.requireNonNull(condition);
    Objects.requireNonNull(conditionRawValue);
    Objects.requireNonNull(withCondition);
    Objects.requireNonNull(withConditionRawValue);

    if (condition.isPresent() && conditionRawValue.isPresent()) {
      // Both will be present if a developer set them both manually, or if normalization has already happened.
      checkEquivalent(condition.get(), conditionRawValue.get());
      return escrow;
    } else if (condition.isPresent()) {
      // Only happens when a developer sets condition, because JSON deserialization only sets conditionRawValue.
      return withConditionRawValue.apply(BaseEncoding.base16().encode(write(condition.get())));
    } else if (conditionRawValue.isPresent()) {
      return parse(conditionRawValue.get()).map(withCondition).orElse(escrow);
    } else {
      return escrow;
    }
  }

  /**
   * Ensure that at most one of {@code condition} and {@code conditionRawValue} is present.
   *
   * <ul>
   *   <li>If {@code conditionRawValue} is empty, {@code escrow} is returned unchanged.</li>
   *   <li>If both are present, they are checked for equivalence and only the condition is kept.</li>
   *   <li>If only {@code conditionRawValue} is present, it is replaced by the condition that it encodes, unless a
   *   {@link Condition} cannot represent the raw value exactly. In that case {@code escrow} is returned unchanged.</li>
   * </ul>
   *
   * @param escrow            The object that contains the condition.
   * @param condition         The typed condition of {@code escrow}, if any.
   * @param conditionRawValue The hex-encoded condition of {@code escrow}, if any.
   * @param withOnlyCondition Creates a copy of {@code escrow} with the supplied typed condition and no raw value.
   * @param <T>               The type of {@code escrow}.
   *
   * @return A normalized {@code escrow}.
   *
   * @throws IllegalStateException If both forms are present but are not equivalent.
   */
  public static <T> T normalizeToOne(
    final T escrow,
    final Optional<Condition> condition,
    final Optional<String> conditionRawValue,
    final Function<Condition, T> withOnlyCondition
  ) {
    Objects.requireNonNull(escrow);
    Objects.requireNonNull(condition);
    Objects.requireNonNull(conditionRawValue);
    Objects.requireNonNull(withOnlyCondition);

    if (!conditionRawValue.isPresent()) {
      return escrow;
    } else if (condition.isPresent()) {
      checkEquivalent(condition.get(), conditionRawValue.get());
      return withOnlyCondition.apply(condition.get());
    } else {
      return parse(conditionRawValue.get()).map(withOnlyCondition).orElse(escrow);
    }
  }

  /**
   * Get the hex-encoded value of a condition from whichever of its two forms is present.
   *
   * @param condition         The typed condition, if any.
   * @param conditionRawValue The hex-encoded condition, if any. Takes precedence over {@code condition}.
   *
   * @return The hex-encoded condition, or {@link Optional#empty()} if neither form is present.
   */
  public static Optional<String> toHex(
    final Optional<Condition> condition,
    final Optional<String> conditionRawValue
  ) {
    Objects.requireNonNull(condition);
    Objects.requireNonNull(conditionRawValue);

    return conditionRawValue.isPresent() ?
      conditionRawValue :
      condition.map(value -> BaseEncoding.base16().encode(write(value)));
  }

  /**
   * Parse a hex-encoded condition.
   *
   * @param conditionRawValue A hex-encoded condition.
   *
   * @return The {@link Condition}, or {@link Optional#empty()} if {@code conditionRawValue} cannot be parsed, or if the
   *   parsed {@link Condition} would not be written back as the same bytes.
   */
  @VisibleForTesting
  static Optional<Condition> parse(final String conditionRawValue) {
    try {
      byte[] rawBytes = decodeHex(conditionRawValue);
      Condition condition = CryptoConditionReader.readCondition(rawBytes);

      // Parsing can succeed even if the raw value has trailing bytes or a DER length that is not minimally encoded.
      if (!Arrays.equals(write(condition), rawBytes)) {
        LOGGER.warn("Escrow Condition is not canonically encoded: the parsed condition does not match the raw value. " +
          "conditionRawValue() will contain the condition value, but condition() will be empty.");
        return Optional.empty();
      }
      return Optional.of(condition);
    } catch (DerEncodingException | RuntimeException e) {
      // The parser can throw various unchecked exceptions (e.g., NegativeArraySizeException) on unexpected input. None
      // of them should prevent the enclosing transaction or ledger from being read.
      LOGGER.warn(
        "Escrow Condition could not be parsed. conditionRawValue() will contain the condition value, but condition() " +
          "will be empty: {}",
        e.toString()
      );
      return Optional.empty();
    }
  }

  private static void checkEquivalent(final Condition condition, final String conditionRawValue) {
    Preconditions.checkState(
      Arrays.equals(write(condition), decodeHex(conditionRawValue)),
      "condition and conditionRawValue should be equivalent if both are present."
    );
  }

  private static byte[] decodeHex(final String hex) {
    return BaseEncoding.base16().decode(hex.toUpperCase(Locale.US));
  }

  private static byte[] write(final Condition condition) {
    try {
      return CryptoConditionWriter.writeCondition(condition);
    } catch (DerEncodingException e) {
      // This should never happen. CryptoConditionWriter.writeCondition errantly declares that it can throw a
      // DerEncodingException, but nowhere in its implementation does it throw.
      throw new RuntimeException(e);
    }
  }
}
