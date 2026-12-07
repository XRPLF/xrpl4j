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
import org.xrpl.xrpl4j.model.transactions.SetFee;
import org.xrpl.xrpl4j.model.transactions.XrpCurrencyAmount;

import java.io.IOException;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Custom Jackson deserializer for {@link XrpCurrencyAmount} instances found in {@link SetFee}.
 *
 * <p>Before the <a href="https://xrpl.org/resources/known-amendments/#xrpfees">XRPFees amendment</a>, a {@link SetFee}
 * transaction serializes its `BaseFee` to a hex string. After the
 * <a href="https://xrpl.org/resources/known-amendments/#xrpfees">XRPFees amendment</a>, a {@link SetFee} transaction
 * serializes its `BaseFee` to a decimal string.
 *
 * @see "https://xrpl.org/resources/known-amendments/#xrpfees"
 */
public class BaseFeeDropsDeserializer extends StdDeserializer<XrpCurrencyAmount> {

  private static final Pattern HEX_PATTERN = Pattern.compile("[0-9A-Fa-f]{1,16}");

  /**
   * No-args constructor.
   */
  public BaseFeeDropsDeserializer() {
    super(XrpCurrencyAmount.class);
  }

  @Override
  public XrpCurrencyAmount deserialize(JsonParser jsonParser, DeserializationContext ctxt) throws IOException {
    // Pre-XRPFees, SetFee transactions serialize `BaseFee` to a hex string. Post XRPFees SetFee transactions
    // have a `BaseFeeDrops` field which is a decimal string.
    if (jsonParser.currentName().equals("BaseFee")) {
      if (jsonParser.currentToken() != JsonToken.VALUE_STRING) {
        return ctxt.reportInputMismatch(
          XrpCurrencyAmount.class,
          "SetFee BaseFee must be a hex string (e.g. \"000000000000000A\"), but was %s token.",
          jsonParser.currentToken()
        );
      }
      String hex = jsonParser.getText();
      // Guava's UnsignedLong.valueOf(String, 16) uses Character.digit, which also accepts non-ASCII digits (e.g.
      // fullwidth "１０"), so check the format explicitly. xrpld emits unpadded lowercase hex, so accept 1-16 digits.
      if (!HEX_PATTERN.matcher(hex).matches()) {
        return ctxt.reportInputMismatch(
          XrpCurrencyAmount.class,
          "SetFee BaseFee must be a hex string (e.g. \"000000000000000A\"), but was %s.",
          XrpCurrencyAmountDeserializer.quote(hex)
        );
      }
      try {
        return XrpCurrencyAmount.of(UnsignedLong.valueOf(hex, 16));
      } catch (IllegalStateException e) {
        // Valid hex, but larger than the maximum number of drops.
        // Format with a fixed locale: Jackson's reportInputMismatch uses the default locale, which would change the
        // digit grouping (e.g. "100.000.000.000.000.000" under de_DE).
        throw MismatchedInputException.from(
          jsonParser,
          XrpCurrencyAmount.class,
          String.format(
            Locale.ROOT,
            "SetFee BaseFee %s exceeds the maximum of %,d drops.",
            XrpCurrencyAmountDeserializer.quote(hex), CurrencyAmount.MAX_XRP_IN_DROPS
          )
        );
      }
    } else {
      return XrpCurrencyAmountDeserializer.parse(jsonParser, jsonParser.getValueAsString());
    }
  }
}
