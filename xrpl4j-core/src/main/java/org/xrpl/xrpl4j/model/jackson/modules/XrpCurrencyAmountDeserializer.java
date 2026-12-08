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
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.deser.std.StdDeserializer;
import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import com.google.common.primitives.UnsignedLong;
import org.xrpl.xrpl4j.model.transactions.CurrencyAmount;
import org.xrpl.xrpl4j.model.transactions.XrpCurrencyAmount;

import java.io.IOException;
import java.math.BigInteger;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Custom Jackson deserializer for {@link XrpCurrencyAmount}s.
 */
public class XrpCurrencyAmountDeserializer extends StdDeserializer<XrpCurrencyAmount> {

  /**
   * XRP drops amounts must be a plain, base-10 integer string (e.g. {@code "1000000"}), optionally prefixed with
   * {@code -}, with no leading zeros (other than the literal {@code "0"} or {@code "-0"}). Anything else (e.g.
   * {@code "1e6"}, {@code "1.0"}, {@code "0x1"}, {@code "0001000000"}, or a value with leading/trailing whitespace)
   * is rejected here rather than silently coerced, because {@link JsonParser#getValueAsLong()} will otherwise parse
   * non-standard formats into a different drops value than what a caller may have already validated against the raw
   * input.
   *
   * <p>This deserializer exists to read JSON produced by xrpld, and xrpld writes XRP amounts as a plain integer
   * string such as {@code "1000000"}. xrpld is more forgiving about what it accepts as input (for example, it
   * reads {@code "1e6"} as 1,000,000 drops), but this class does not need to be, so any other string is treated
   * as an error. {@code "-0"} is the one exception: it is accepted and read as zero, as xrpld does.
   *
   * <p>A bare JSON integer (e.g. {@code "Amount": 10}) is accepted too, and is read the same way as the string
   * {@code "10"}. Old (pre-XRPFees) {@code SetFee} transactions depend on that, because their
   * {@code ReserveBase} and {@code ReserveIncrement} fields are JSON numbers rather than strings. A JSON number
   * with a fraction or an exponent (e.g. {@code 1.0} or {@code 1e6}) is rejected, like its string equivalent.
   */
  private static final Pattern DROPS_PATTERN = Pattern.compile("-?(0|[1-9]\\d*)");

  /**
   * No-args constructor.
   */
  public XrpCurrencyAmountDeserializer() {
    super(XrpCurrencyAmount.class);
  }

  @Override
  public XrpCurrencyAmount deserialize(JsonParser jsonParser, DeserializationContext ctxt) throws IOException {
    return parseCurrentToken(jsonParser);
  }

  /**
   * Parses the parser's current token as a drops amount. Only strings and integer numbers can hold a drops amount.
   * For anything else (floats, booleans, objects, arrays), {@link JsonParser#getValueAsString()} would stringify the
   * token (e.g. {@code "true"}), so the token type is reported instead. Floats in particular are rejected by token
   * type because a float held as a {@link java.math.BigDecimal} can stringify to a plain integer (e.g.
   * {@code 1.234567e6} becomes {@code "1234567"}).
   *
   * @param jsonParser The parser, positioned on the value to read.
   *
   * @return An {@link XrpCurrencyAmount} parsed from the current token.
   *
   * @throws IOException If the current token is not a valid XRP drops amount.
   */
  static XrpCurrencyAmount parseCurrentToken(JsonParser jsonParser) throws IOException {
    JsonToken token = jsonParser.currentToken();
    boolean isScalarAmount = token == JsonToken.VALUE_STRING || token == JsonToken.VALUE_NUMBER_INT;
    return parse(jsonParser, isScalarAmount ? jsonParser.getValueAsString() : null);
  }

  /**
   * Parses a raw drops string into an {@link XrpCurrencyAmount}, enforcing the same strict format and range checks
   * as {@link #deserialize(JsonParser, DeserializationContext)}. Also used by {@link CurrencyAmountDeserializer} so
   * scalar {@link CurrencyAmount} values get the same validation.
   *
   * @param jsonParser Used only to attach a location to any thrown exception.
   * @param rawValue   The raw string value to parse.
   *
   * @return An {@link XrpCurrencyAmount} parsed from {@code rawValue}.
   *
   * @throws IOException If {@code rawValue} is not a valid XRP drops string.
   */
  static XrpCurrencyAmount parse(JsonParser jsonParser, String rawValue) throws IOException {
    if (rawValue == null || !DROPS_PATTERN.matcher(rawValue).matches()) {
      throw invalidFormat(jsonParser, rawValue);
    }

    boolean isNegative = rawValue.charAt(0) == '-';
    String digits = isNegative ? rawValue.substring(1) : rawValue;
    // "-0" parses like xrpld's own amount parser, which then canonicalizes it to plain zero rather than rejecting it.
    isNegative = isNegative && !"0".equals(digits);

    // MAX_XRP_IN_DROPS has 18 digits; check length before constructing a BigInteger, which is quadratic in length.
    if (digits.length() > 18 ||
      new BigInteger(digits).compareTo(BigInteger.valueOf(CurrencyAmount.MAX_XRP_IN_DROPS)) > 0) {
      throw MismatchedInputException.from(
        jsonParser,
        XrpCurrencyAmount.class,
        String.format(
          Locale.ROOT,
          "XRP drops amount %s exceeds the maximum of %,d drops.", quote(rawValue), CurrencyAmount.MAX_XRP_IN_DROPS
        )
      );
    }

    return XrpCurrencyAmount.ofDrops(UnsignedLong.valueOf(digits), isNegative);
  }

  static MismatchedInputException invalidFormat(final JsonParser jsonParser, final String rawValue) {
    return MismatchedInputException.from(
      jsonParser,
      XrpCurrencyAmount.class,
      String.format(
        "XRP drops amount must be a plain integer string (e.g. \"1000000\"), but was %s.",
        rawValue != null ? quote(rawValue) : jsonParser.currentToken() + " token"
      )
    );
  }

  /**
   * Longest slice of an offending input echoed back in an error message. A valid drops amount is at most 19 characters
   * and a valid hex {@code BaseFee} at most 16, so this leaves room to show real typos while keeping a pathologically
   * long input (Jackson allows strings of up to 20,000,000 characters by default) out of exception messages and logs.
   */
  private static final int MAX_ECHOED_LENGTH = 64;

  /**
   * Wraps {@code value} in double quotes for use in an error message, truncating it to {@value #MAX_ECHOED_LENGTH}
   * characters and noting its full length if it is longer.
   *
   * @param value The raw input value.
   *
   * @return The quoted (and, if necessary, truncated) value.
   */
  static String quote(final String value) {
    if (value.length() <= MAX_ECHOED_LENGTH) {
      return "\"" + value + "\"";
    }
    return "\"" + value.substring(0, MAX_ECHOED_LENGTH) + "...\" (" + value.length() + " chars)";
  }
}
