package org.xrpl.xrpl4j.codec.binary.types;

/*-
 * ========================LICENSE_START=================================
 * xrpl4j :: binary-codec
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.node.TextNode;
import com.google.common.base.Strings;
import com.google.common.io.BaseEncoding;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

class CurrencyTypeTest {

  public static final char DOUBLE_QUOTE = '"';

  /**
   * The symbols that xrpld allows in a 3-character currency code, in addition to letters and digits.
   */
  private static final String ISO_SYMBOLS = "<>(){}[]|?!@#$%^&*";

  /**
   * Codes of 3 characters (or 3 UTF-8 bytes) containing a character that xrpld does not allow in a currency code.
   */
  private static final String[] DISALLOWED_ISO_CODES = {
    "U D", "   ", "U.D", "U-D", "U~D", "U_D", "U+D", "U=D", "U/D", "U\\D", "U,D", "U:D", "U;D", "U'D", "U\"D", "U`D",
    "U\tD", "U\nD", "U\u0000D", "U\u007FD", "éSD", "U£D", "€UR", "ééé", "éA"
  };

  private final CurrencyType codec = new CurrencyType();

  @Test
  void decodeIso3() {
    assertThat(codec.fromHex("0000000000000000000000000000000000000000").toJson().asText()).isEqualTo("XRP");
    assertThat(codec.fromHex("0000000000000000000000005553440000000000").toJson().asText()).isEqualTo("USD");
    assertThat(codec.fromHex("0000000000000000000000007853440000000000").toJson().asText()).isEqualTo("xSD");
  }

  @Test
  void encodeIso3() {
    assertThat(codec.fromJson(DOUBLE_QUOTE + "XRP" + DOUBLE_QUOTE).toHex())
      .isEqualTo("0000000000000000000000000000000000000000");
    assertThat(codec.fromJson(DOUBLE_QUOTE + "USD" + DOUBLE_QUOTE).toHex())
      .isEqualTo("0000000000000000000000005553440000000000");
    assertThat(codec.fromJson(DOUBLE_QUOTE + "xSD" + DOUBLE_QUOTE).toHex())
      .isEqualTo("0000000000000000000000007853440000000000");
  }

  @Test
  void decodeIso3WithNonAsciiBytes() {
    // Bytes above 0x7F are never part of a 3-character currency code, whatever the JVM's default charset is. For
    // example, 0xC9 is "\u00C9" in ISO-8859-1, and 0xC3A9 followed by an ASCII byte is a 2-character UTF-8 String.
    String latin1Code = "000000000000000000000000C9C9C90000000000";
    assertThat(codec.fromHex(latin1Code).toJson().asText()).isEqualTo(latin1Code);
    String utf8Code = "000000000000000000000000C3A9410000000000";
    assertThat(codec.fromHex(utf8Code).toJson().asText()).isEqualTo(utf8Code);
  }

  @Test
  void encodeIso3WithEverySymbolAllowedByXrpld() {
    for (char symbol : ISO_SYMBOLS.toCharArray()) {
      String allSymbol = Strings.repeat(String.valueOf(symbol), 3);
      assertThat(codec.fromJson(DOUBLE_QUOTE + allSymbol + DOUBLE_QUOTE).toHex())
        .as("encoding %s", allSymbol)
        .isEqualTo(isoHex(allSymbol));

      String mixed = "a" + symbol + "9";
      assertThat(codec.fromJson(DOUBLE_QUOTE + mixed + DOUBLE_QUOTE).toHex())
        .as("encoding %s", mixed)
        .isEqualTo(isoHex(mixed));
    }
    assertThat(codec.fromJson(DOUBLE_QUOTE + "$$$" + DOUBLE_QUOTE).toHex())
      .isEqualTo("0000000000000000000000002424240000000000");
  }

  @Test
  void decodeIso3WithEverySymbolAllowedByXrpld() {
    for (char symbol : ISO_SYMBOLS.toCharArray()) {
      String allSymbol = Strings.repeat(String.valueOf(symbol), 3);
      assertThat(codec.fromHex(isoHex(allSymbol)).toJson().asText())
        .as("decoding %s", allSymbol)
        .isEqualTo(allSymbol);

      String mixed = "a" + symbol + "9";
      assertThat(codec.fromHex(isoHex(mixed)).toJson().asText())
        .as("decoding %s", mixed)
        .isEqualTo(mixed);
    }
    assertThat(codec.fromHex("0000000000000000000000002424240000000000").toJson().asText()).isEqualTo("$$$");
  }

  @Test
  void roundTripIso3WithEverySymbolAllowedByXrpld() {
    for (char symbol : ISO_SYMBOLS.toCharArray()) {
      for (String code : new String[] {
        Strings.repeat(String.valueOf(symbol), 3), symbol + "Ab", "0" + symbol + "z", "Us" + symbol
      }) {
        String hex = codec.fromJson(DOUBLE_QUOTE + code + DOUBLE_QUOTE).toHex();
        assertThat(codec.fromHex(hex).toJson().asText()).as("round trip of %s", code).isEqualTo(code);
        assertThat(codec.fromJson(codec.fromHex(hex).toJson()).toHex()).as("round trip of %s", hex).isEqualTo(hex);
      }
    }
  }

  @Test
  void encodeIso3WithDisallowedCharactersThrows() {
    for (String code : DISALLOWED_ISO_CODES) {
      assertThatThrownBy(() -> codec.fromJson(new TextNode(code)))
        .as("encoding '%s'", code)
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("Unsupported Currency representation: " + code);
    }
  }

  @Test
  void encodeWithWrongNumberOfAllowedCharactersThrows() {
    for (String code : new String[] {"", "$", "$$", "$$$$", "USDT"}) {
      assertThatThrownBy(() -> codec.fromJson(new TextNode(code)))
        .as("encoding '%s'", code)
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("Unsupported Currency representation: " + code);
    }
  }

  @Test
  void decodeIso3WithDisallowedCharactersYieldsHex() {
    for (String code : DISALLOWED_ISO_CODES) {
      byte[] codeBytes = code.getBytes(StandardCharsets.UTF_8);
      if (codeBytes.length != 3) {
        continue; // Only 3 bytes fit in the ISO position of a currency.
      }
      String hex = isoHex(codeBytes);
      assertThat(codec.fromHex(hex).toJson().asText()).as("decoding '%s'", code).isEqualTo(hex);
    }
    // Bytes that are not valid ASCII.
    assertThat(codec.fromHex("000000000000000000000000C3A9410000000000").toJson().asText())
      .isEqualTo("000000000000000000000000C3A9410000000000");
    assertThat(codec.fromHex("000000000000000000000000FFFFFF0000000000").toJson().asText())
      .isEqualTo("000000000000000000000000FFFFFF0000000000");
    assertThat(codec.fromHex("0000000000000000000000002400240000000000").toJson().asText())
      .isEqualTo("0000000000000000000000002400240000000000");
  }

  @Test
  void decodeSymbolsOutsideIsoPositionYieldsHex() {
    String hex = "2400000000000000000000002424240000000000";
    assertThat(codec.fromHex(hex).toJson().asText()).isEqualTo(hex);
  }

  @Test
  void xrpIsNotAnIssuedIsoCode() {
    // The JSON currency code `XRP` always encodes to the all-zero native currency, never to the ASCII bytes of `XRP`.
    assertThat(codec.fromJson(DOUBLE_QUOTE + "XRP" + DOUBLE_QUOTE).toHex())
      .isEqualTo("0000000000000000000000000000000000000000");

    // A non-native currency whose ISO bytes spell `XRP` decodes to hex, as it does in xrpld, and round trips.
    String xrpLookalike = isoHex("XRP");
    assertThat(xrpLookalike).isEqualTo("0000000000000000000000005852500000000000");
    assertThat(codec.fromHex(xrpLookalike).toJson().asText()).isEqualTo(xrpLookalike);
    assertThat(codec.fromJson(codec.fromHex(xrpLookalike).toJson()).toHex()).isEqualTo(xrpLookalike);

    // Other casings of `XRP` are ordinary issued currency codes.
    assertThat(codec.fromJson(DOUBLE_QUOTE + "xrp" + DOUBLE_QUOTE).toHex())
      .isEqualTo("0000000000000000000000007872700000000000");
    assertThat(codec.fromHex("0000000000000000000000007872700000000000").toJson().asText()).isEqualTo("xrp");
  }

  @Test
  void decodeCustom() {
    String customCode = Strings.repeat("11", 20);
    assertThat(codec.fromHex(customCode).toJson().asText()).isEqualTo(customCode);
  }

  @Test
  void encodeCustom() {
    String customCode = Strings.repeat("11", 20);
    assertThat(codec.fromJson(DOUBLE_QUOTE + customCode + DOUBLE_QUOTE).toHex())
      .isEqualTo(customCode);
  }

  private static String isoHex(String iso) {
    return isoHex(iso.getBytes(StandardCharsets.US_ASCII));
  }

  private static String isoHex(byte[] isoBytes) {
    return Strings.repeat("00", 12) + BaseEncoding.base16().encode(isoBytes) + Strings.repeat("00", 5);
  }

}
