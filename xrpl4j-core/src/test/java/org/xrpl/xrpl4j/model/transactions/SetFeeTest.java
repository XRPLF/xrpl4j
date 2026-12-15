package org.xrpl.xrpl4j.model.transactions;

/*-
 * ========================LICENSE_START=================================
 * xrpl4j :: core
 * %%
 * Copyright (C) 2020 - 2023 XRPL Foundation and its contributors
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
import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import com.google.common.primitives.UnsignedInteger;
import com.google.common.primitives.UnsignedLong;
import org.json.JSONException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.xrpl.xrpl4j.model.AbstractJsonTest;
import org.xrpl.xrpl4j.model.client.common.LedgerIndex;
import org.xrpl.xrpl4j.model.flags.TransactionFlags;

import java.util.Locale;
import java.util.Optional;

/**
 * Unit tests for {@link SetFee}.
 */
public class SetFeeTest extends AbstractJsonTest {

  @Test
  public void testConstructWithNoFeeUnits() {
    SetFee setFee = SetFee.builder()
      .account(Address.of("rrrrrrrrrrrrrrrrrrrrrhoLvTp"))
      .fee(XrpCurrencyAmount.ofDrops(12))
      .sequence(UnsignedInteger.valueOf(2470665))
      .baseFeeDrops(XrpCurrencyAmount.ofDrops(10))
      .reserveBaseDrops(XrpCurrencyAmount.ofDrops(20000000))
      .reserveIncrementDrops(XrpCurrencyAmount.ofDrops(5000000))
      .ledgerSequence(Optional.of(LedgerIndex.of(UnsignedInteger.valueOf(67850752))))
      .build();

    assertThat(setFee.transactionType()).isEqualTo(TransactionType.SET_FEE);
    assertThat(setFee.account()).isEqualTo(Address.of("rrrrrrrrrrrrrrrrrrrrrhoLvTp"));
    assertThat(setFee.fee().value()).isEqualTo(UnsignedLong.valueOf(12));
    assertThat(setFee.sequence()).isEqualTo(UnsignedInteger.valueOf(2470665));
    assertThat(setFee.ledgerSequence()).isNotEmpty().get().isEqualTo(LedgerIndex.of(UnsignedInteger.valueOf(67850752)));
    assertThat(setFee.baseFee()).isEqualTo("a");
    assertThat(setFee.baseFeeDrops()).isEqualTo(XrpCurrencyAmount.ofDrops(10));
    assertThat(setFee.referenceFeeUnits()).isEmpty();
    assertThat(setFee.reserveIncrement()).isEqualTo(UnsignedInteger.valueOf(5000000));
    assertThat(setFee.reserveIncrementDrops()).isEqualTo(XrpCurrencyAmount.ofDrops(5000000));
    assertThat(setFee.reserveBase()).isEqualTo(UnsignedInteger.valueOf(20000000));
    assertThat(setFee.reserveBaseDrops()).isEqualTo(XrpCurrencyAmount.ofDrops(20000000));
  }

  @Test
  public void testConstructWithFeeUnits() {
    SetFee setFee = SetFee.builder()
      .account(Address.of("rrrrrrrrrrrrrrrrrrrrrhoLvTp"))
      .fee(XrpCurrencyAmount.ofDrops(12))
      .sequence(UnsignedInteger.valueOf(2470665))
      .baseFeeDrops(XrpCurrencyAmount.ofDrops(10))
      .reserveBaseDrops(XrpCurrencyAmount.ofDrops(20000000))
      .reserveIncrementDrops(XrpCurrencyAmount.ofDrops(5000000))
      .referenceFeeUnits(UnsignedInteger.valueOf(10))
      .ledgerSequence(Optional.of(LedgerIndex.of(UnsignedInteger.valueOf(67850752))))
      .build();

    assertThat(setFee.transactionType()).isEqualTo(TransactionType.SET_FEE);
    assertThat(setFee.account()).isEqualTo(Address.of("rrrrrrrrrrrrrrrrrrrrrhoLvTp"));
    assertThat(setFee.fee().value()).isEqualTo(UnsignedLong.valueOf(12));
    assertThat(setFee.sequence()).isEqualTo(UnsignedInteger.valueOf(2470665));
    assertThat(setFee.ledgerSequence()).isNotEmpty().get().isEqualTo(LedgerIndex.of(UnsignedInteger.valueOf(67850752)));
    assertThat(setFee.baseFee()).isEqualTo("a");
    assertThat(setFee.baseFeeDrops()).isEqualTo(XrpCurrencyAmount.ofDrops(10));
    assertThat(setFee.referenceFeeUnits()).isNotEmpty().get().isEqualTo(UnsignedInteger.valueOf(10));
    assertThat(setFee.reserveIncrement()).isEqualTo(UnsignedInteger.valueOf(5000000));
    assertThat(setFee.reserveIncrementDrops()).isEqualTo(XrpCurrencyAmount.ofDrops(5000000));
    assertThat(setFee.reserveBase()).isEqualTo(UnsignedInteger.valueOf(20000000));
    assertThat(setFee.reserveBaseDrops()).isEqualTo(XrpCurrencyAmount.ofDrops(20000000));
  }

  @Test
  public void testDeserializePreXrpFeesTransaction() throws JsonProcessingException {
    SetFee expected = SetFee.builder()
      .account(Address.of("rrrrrrrrrrrrrrrrrrrrrhoLvTp"))
      .fee(XrpCurrencyAmount.ofDrops(12))
      .sequence(UnsignedInteger.valueOf(2470665))
      .baseFeeDrops(XrpCurrencyAmount.ofDrops(10))
      .referenceFeeUnits(UnsignedInteger.valueOf(10))
      .reserveBaseDrops(XrpCurrencyAmount.ofDrops(20000000))
      .reserveIncrementDrops(XrpCurrencyAmount.ofDrops(5000000))
      .ledgerSequence(Optional.of(LedgerIndex.of(UnsignedInteger.valueOf(67850752))))
      .build();

    String json = "{" +
      "\"Account\":\"rrrrrrrrrrrrrrrrrrrrrhoLvTp\"," +
      "\"Fee\":\"12\"," +
      "\"LedgerSequence\":67850752," +
      "\"Sequence\":2470665," +
      "\"SigningPubKey\":\"\"," +
      "\"TransactionType\":\"SetFee\"," +
      "\"ReserveIncrement\":5000000," +
      "\"ReserveBase\":20000000," +
      "\"ReferenceFeeUnits\":10," +
      "\"BaseFee\":\"a\"}";

    Transaction actual = objectMapper.readValue(json, Transaction.class);
    assertThat(actual).isEqualTo(expected);

    String reserialized = objectMapper.writeValueAsString(actual);
    Transaction redeserialized = objectMapper.readValue(reserialized, Transaction.class);

    assertThat(redeserialized).isEqualTo(expected);
  }

  @Test
  public void testDeserializePostXrpFeesTransaction() throws JsonProcessingException {
    SetFee expected = SetFee.builder()
      .account(Address.of("rrrrrrrrrrrrrrrrrrrrrhoLvTp"))
      .fee(XrpCurrencyAmount.ofDrops(0))
      .sequence(UnsignedInteger.valueOf(0))
      .baseFeeDrops(XrpCurrencyAmount.ofDrops(10))
      .reserveBaseDrops(XrpCurrencyAmount.ofDrops(10000000))
      .reserveIncrementDrops(XrpCurrencyAmount.ofDrops(2000000))
      .ledgerSequence(Optional.of(LedgerIndex.of(UnsignedInteger.valueOf(66462465))))
      .build();

    String json = "{\n" +
      "    \"Account\": \"rrrrrrrrrrrrrrrrrrrrrhoLvTp\",\n" +
      "    \"BaseFeeDrops\": \"10\",\n" +
      "    \"Fee\": \"0\",\n" +
      "    \"LedgerSequence\": 66462465,\n" +
      "    \"ReserveBaseDrops\": \"10000000\",\n" +
      "    \"ReserveIncrementDrops\": \"2000000\",\n" +
      "    \"Sequence\": 0,\n" +
      "    \"SigningPubKey\": \"\",\n" +
      "    \"TransactionType\": \"SetFee\"}";

    Transaction actual = objectMapper.readValue(json, Transaction.class);
    assertThat(actual).isEqualTo(expected);

    String reserialized = objectMapper.writeValueAsString(actual);
    Transaction redeserialized = objectMapper.readValue(reserialized, Transaction.class);

    assertThat(redeserialized).isEqualTo(expected);
  }

  @Test
  public void rejectsNonStandardBaseFeeDrops() {
    String json = "{\n" +
      "    \"Account\": \"rrrrrrrrrrrrrrrrrrrrrhoLvTp\",\n" +
      "    \"BaseFeeDrops\": \"1e3\",\n" +
      "    \"Fee\": \"0\",\n" +
      "    \"LedgerSequence\": 66462465,\n" +
      "    \"ReserveBaseDrops\": \"10000000\",\n" +
      "    \"ReserveIncrementDrops\": \"2000000\",\n" +
      "    \"Sequence\": 0,\n" +
      "    \"SigningPubKey\": \"\",\n" +
      "    \"TransactionType\": \"SetFee\"}";

    assertThatThrownBy(() -> objectMapper.readValue(json, Transaction.class))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("XRP drops amount must be a plain integer string");
  }

  @Test
  public void reportsBooleanBaseFeeDropsByTokenType() {
    String json = "{\n" +
      "    \"Account\": \"rrrrrrrrrrrrrrrrrrrrrhoLvTp\",\n" +
      "    \"BaseFeeDrops\": true,\n" +
      "    \"Fee\": \"0\",\n" +
      "    \"LedgerSequence\": 66462465,\n" +
      "    \"ReserveBaseDrops\": \"10000000\",\n" +
      "    \"ReserveIncrementDrops\": \"2000000\",\n" +
      "    \"Sequence\": 0,\n" +
      "    \"SigningPubKey\": \"\",\n" +
      "    \"TransactionType\": \"SetFee\"}";

    assertThatThrownBy(() -> objectMapper.readValue(json, Transaction.class))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("but was VALUE_TRUE token");
  }

  @Test
  public void acceptsUnquotedNumberBaseFeeDrops() throws JsonProcessingException {
    SetFee expected = SetFee.builder()
      .account(Address.of("rrrrrrrrrrrrrrrrrrrrrhoLvTp"))
      .fee(XrpCurrencyAmount.ofDrops(0))
      .sequence(UnsignedInteger.valueOf(0))
      .baseFeeDrops(XrpCurrencyAmount.ofDrops(10))
      .reserveBaseDrops(XrpCurrencyAmount.ofDrops(10000000))
      .reserveIncrementDrops(XrpCurrencyAmount.ofDrops(2000000))
      .ledgerSequence(Optional.of(LedgerIndex.of(UnsignedInteger.valueOf(66462465))))
      .build();

    String json = "{\n" +
      "    \"Account\": \"rrrrrrrrrrrrrrrrrrrrrhoLvTp\",\n" +
      "    \"BaseFeeDrops\": 10,\n" +
      "    \"Fee\": \"0\",\n" +
      "    \"LedgerSequence\": 66462465,\n" +
      "    \"ReserveBaseDrops\": \"10000000\",\n" +
      "    \"ReserveIncrementDrops\": \"2000000\",\n" +
      "    \"Sequence\": 0,\n" +
      "    \"SigningPubKey\": \"\",\n" +
      "    \"TransactionType\": \"SetFee\"}";

    Transaction actual = objectMapper.readValue(json, Transaction.class);
    assertThat(actual).isEqualTo(expected);
  }

  @Test
  public void rejectsUnquotedFloatBaseFeeDrops() {
    String json = "{\n" +
      "    \"Account\": \"rrrrrrrrrrrrrrrrrrrrrhoLvTp\",\n" +
      "    \"BaseFeeDrops\": 1.5,\n" +
      "    \"Fee\": \"0\",\n" +
      "    \"LedgerSequence\": 66462465,\n" +
      "    \"ReserveBaseDrops\": \"10000000\",\n" +
      "    \"ReserveIncrementDrops\": \"2000000\",\n" +
      "    \"Sequence\": 0,\n" +
      "    \"SigningPubKey\": \"\",\n" +
      "    \"TransactionType\": \"SetFee\"}";

    assertThatThrownBy(() -> objectMapper.readValue(json, Transaction.class))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("XRP drops amount must be a plain integer string");
  }

  @ParameterizedTest
  @ValueSource(strings = {"1.234567e6", "1.0", "1.5e1", "0.1e1", "1E0", "1e6", "1.5"})
  public void rejectsUnquotedFloatBaseFeeDropsWhenUsingBigDecimalForFloats(String baseFeeDrops) {
    // A BigDecimal's string form can be a plain integer (e.g. 1.234567e6 becomes "1234567"), so float tokens must be
    // rejected by type.
    ObjectMapper bigDecimalMapper = objectMapper.copy().enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS);
    String json = "{\n" +
      "    \"Account\": \"rrrrrrrrrrrrrrrrrrrrrhoLvTp\",\n" +
      "    \"BaseFeeDrops\": " + baseFeeDrops + ",\n" +
      "    \"Fee\": \"0\",\n" +
      "    \"LedgerSequence\": 66462465,\n" +
      "    \"ReserveBaseDrops\": \"10000000\",\n" +
      "    \"ReserveIncrementDrops\": \"2000000\",\n" +
      "    \"Sequence\": 0,\n" +
      "    \"SigningPubKey\": \"\",\n" +
      "    \"TransactionType\": \"SetFee\"}";

    assertThatThrownBy(() -> bigDecimalMapper.readValue(json, Transaction.class))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("XRP drops amount must be a plain integer string")
      .hasMessageContaining("but was VALUE_NUMBER_FLOAT token");
  }

  @Test
  public void rejectsNonStandardBaseFeeHex() {
    String json = "{" +
      "\"Account\":\"rrrrrrrrrrrrrrrrrrrrrhoLvTp\"," +
      "\"Fee\":\"12\"," +
      "\"LedgerSequence\":67850752," +
      "\"Sequence\":2470665," +
      "\"SigningPubKey\":\"\"," +
      "\"TransactionType\":\"SetFee\"," +
      "\"ReserveIncrement\":5000000," +
      "\"ReserveBase\":20000000," +
      "\"ReferenceFeeUnits\":10," +
      "\"BaseFee\":\"zz\"}";

    assertThatThrownBy(() -> objectMapper.readValue(json, Transaction.class))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("SetFee BaseFee must be a hex string");
  }

  @Test
  public void rejectsBaseFeeHexAboveMaxDrops() {
    String json = "{" +
      "\"Account\":\"rrrrrrrrrrrrrrrrrrrrrhoLvTp\"," +
      "\"Fee\":\"12\"," +
      "\"LedgerSequence\":67850752," +
      "\"Sequence\":2470665," +
      "\"SigningPubKey\":\"\"," +
      "\"TransactionType\":\"SetFee\"," +
      "\"ReserveIncrement\":5000000," +
      "\"ReserveBase\":20000000," +
      "\"ReferenceFeeUnits\":10," +
      "\"BaseFee\":\"FFFFFFFFFFFFFFFF\"}";

    assertThatThrownBy(() -> objectMapper.readValue(json, Transaction.class))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("SetFee BaseFee \"FFFFFFFFFFFFFFFF\" exceeds the maximum of 100,000,000,000,000,000 drops");
  }

  @Test
  public void rejectsNonAsciiDigitBaseFeeHex() {
    String json = "{" +
      "\"Account\":\"rrrrrrrrrrrrrrrrrrrrrhoLvTp\"," +
      "\"Fee\":\"12\"," +
      "\"LedgerSequence\":67850752," +
      "\"Sequence\":2470665," +
      "\"SigningPubKey\":\"\"," +
      "\"TransactionType\":\"SetFee\"," +
      "\"ReserveIncrement\":5000000," +
      "\"ReserveBase\":20000000," +
      "\"ReferenceFeeUnits\":10," +
      "\"BaseFee\":\"" + (char) 0xFF11 + (char) 0xFF10 + "\"}";  // fullwidth "10"

    assertThatThrownBy(() -> objectMapper.readValue(json, Transaction.class))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("SetFee BaseFee must be a hex string");
  }

  @Test
  public void rejectsEmptyBaseFeeHex() {
    String json = "{" +
      "\"Account\":\"rrrrrrrrrrrrrrrrrrrrrhoLvTp\"," +
      "\"Fee\":\"12\"," +
      "\"LedgerSequence\":67850752," +
      "\"Sequence\":2470665," +
      "\"SigningPubKey\":\"\"," +
      "\"TransactionType\":\"SetFee\"," +
      "\"ReserveIncrement\":5000000," +
      "\"ReserveBase\":20000000," +
      "\"ReferenceFeeUnits\":10," +
      "\"BaseFee\":\"\"}";

    assertThatThrownBy(() -> objectMapper.readValue(json, Transaction.class))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("SetFee BaseFee must be a hex string");
  }

  @Test
  public void rejectsOverlongBaseFeeHex() {
    String json = "{" +
      "\"Account\":\"rrrrrrrrrrrrrrrrrrrrrhoLvTp\"," +
      "\"Fee\":\"12\"," +
      "\"LedgerSequence\":67850752," +
      "\"Sequence\":2470665," +
      "\"SigningPubKey\":\"\"," +
      "\"TransactionType\":\"SetFee\"," +
      "\"ReserveIncrement\":5000000," +
      "\"ReserveBase\":20000000," +
      "\"ReferenceFeeUnits\":10," +
      "\"BaseFee\":\"00000000000000000A\"}";

    assertThatThrownBy(() -> objectMapper.readValue(json, Transaction.class))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("SetFee BaseFee must be a hex string");
  }

  @Test
  public void acceptsUnpaddedLowercaseBaseFeeHex() throws JsonProcessingException {
    String json = "{" +
      "\"Account\":\"rrrrrrrrrrrrrrrrrrrrrhoLvTp\"," +
      "\"Fee\":\"12\"," +
      "\"LedgerSequence\":67850752," +
      "\"Sequence\":2470665," +
      "\"SigningPubKey\":\"\"," +
      "\"TransactionType\":\"SetFee\"," +
      "\"ReserveIncrement\":5000000," +
      "\"ReserveBase\":20000000," +
      "\"ReferenceFeeUnits\":10," +
      "\"BaseFee\":\"a\"}";

    SetFee setFee = (SetFee) objectMapper.readValue(json, Transaction.class);
    assertThat(setFee.baseFeeDrops()).isEqualTo(XrpCurrencyAmount.ofDrops(10));
  }

  @Test
  public void acceptsMaxBaseFeeHex() throws JsonProcessingException {
    String json = "{" +
      "\"Account\":\"rrrrrrrrrrrrrrrrrrrrrhoLvTp\"," +
      "\"Fee\":\"12\"," +
      "\"LedgerSequence\":67850752," +
      "\"Sequence\":2470665," +
      "\"SigningPubKey\":\"\"," +
      "\"TransactionType\":\"SetFee\"," +
      "\"ReserveIncrement\":5000000," +
      "\"ReserveBase\":20000000," +
      "\"ReferenceFeeUnits\":10," +
      "\"BaseFee\":\"16345785D8A0000\"}";

    SetFee setFee = (SetFee) objectMapper.readValue(json, Transaction.class);
    assertThat(setFee.baseFeeDrops()).isEqualTo(XrpCurrencyAmount.ofDrops(UnsignedLong.valueOf("100000000000000000")));
  }

  @Test
  public void rejectsBaseFeeHexAboveMaxDropsWithStableGroupingUnderGermanLocale() {
    String json = "{" +
      "\"Account\":\"rrrrrrrrrrrrrrrrrrrrrhoLvTp\"," +
      "\"Fee\":\"12\"," +
      "\"LedgerSequence\":67850752," +
      "\"Sequence\":2470665," +
      "\"SigningPubKey\":\"\"," +
      "\"TransactionType\":\"SetFee\"," +
      "\"ReserveIncrement\":5000000," +
      "\"ReserveBase\":20000000," +
      "\"ReferenceFeeUnits\":10," +
      "\"BaseFee\":\"16345785D8A0001\"}";

    Locale original = Locale.getDefault();
    Locale.setDefault(Locale.GERMANY);
    try {
      assertThatThrownBy(() -> objectMapper.readValue(json, Transaction.class))
        .isInstanceOf(MismatchedInputException.class)
        .hasMessageContaining("exceeds the maximum of 100,000,000,000,000,000 drops");
    } finally {
      Locale.setDefault(original);
    }
  }

  @Test
  public void rejectsBaseFeeHexOneAboveMaxDrops() {
    String json = "{" +
      "\"Account\":\"rrrrrrrrrrrrrrrrrrrrrhoLvTp\"," +
      "\"Fee\":\"12\"," +
      "\"LedgerSequence\":67850752," +
      "\"Sequence\":2470665," +
      "\"SigningPubKey\":\"\"," +
      "\"TransactionType\":\"SetFee\"," +
      "\"ReserveIncrement\":5000000," +
      "\"ReserveBase\":20000000," +
      "\"ReferenceFeeUnits\":10," +
      "\"BaseFee\":\"16345785D8A0001\"}";

    assertThatThrownBy(() -> objectMapper.readValue(json, Transaction.class))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("SetFee BaseFee \"16345785D8A0001\" exceeds the maximum of 100,000,000,000,000,000 drops");
  }

  @Test
  public void rejectsUnquotedNumberBaseFee() {
    String json = "{" +
      "\"Account\":\"rrrrrrrrrrrrrrrrrrrrrhoLvTp\"," +
      "\"Fee\":\"12\"," +
      "\"LedgerSequence\":67850752," +
      "\"Sequence\":2470665," +
      "\"SigningPubKey\":\"\"," +
      "\"TransactionType\":\"SetFee\"," +
      "\"ReserveIncrement\":5000000," +
      "\"ReserveBase\":20000000," +
      "\"ReferenceFeeUnits\":10," +
      "\"BaseFee\":10}";

    assertThatThrownBy(() -> objectMapper.readValue(json, Transaction.class))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("SetFee BaseFee must be a hex string");
  }

  @Test
  public void testJsonWithUnknownFields() throws JsonProcessingException {
    SetFee expected = SetFee.builder()
      .account(Address.of("rrrrrrrrrrrrrrrrrrrrrhoLvTp"))
      .fee(XrpCurrencyAmount.ofDrops(0))
      .sequence(UnsignedInteger.valueOf(0))
      .baseFeeDrops(XrpCurrencyAmount.ofDrops(10))
      .reserveBaseDrops(XrpCurrencyAmount.ofDrops(10000000))
      .reserveIncrementDrops(XrpCurrencyAmount.ofDrops(2000000))
      .ledgerSequence(Optional.of(LedgerIndex.of(UnsignedInteger.valueOf(66462465))))
      .putUnknownFields("Foo", "Bar")
      .build();

    String json = "{\n" +
      "    \"Foo\" : \"Bar\",\n" +
      "    \"Account\": \"rrrrrrrrrrrrrrrrrrrrrhoLvTp\",\n" +
      "    \"BaseFeeDrops\": \"10\",\n" +
      "    \"Fee\": \"0\",\n" +
      "    \"LedgerSequence\": 66462465,\n" +
      "    \"ReserveBaseDrops\": \"10000000\",\n" +
      "    \"ReserveIncrementDrops\": \"2000000\",\n" +
      "    \"Sequence\": 0,\n" +
      "    \"SigningPubKey\": \"\",\n" +
      "    \"TransactionType\": \"SetFee\"}";

    Transaction actual = objectMapper.readValue(json, Transaction.class);
    assertThat(actual).isEqualTo(expected);

    String reserialized = objectMapper.writeValueAsString(actual);
    Transaction redeserialized = objectMapper.readValue(reserialized, Transaction.class);

    assertThat(redeserialized).isEqualTo(expected);
  }

  @Test
  public void flagsAreEmptyAndFlagsFieldIsNotUnknown() throws Exception {
    String json = "{" +
      "\"Account\":\"rrrrrrrrrrrrrrrrrrrrrhoLvTp\"," +
      "\"Fee\":\"12\"," +
      "\"Flags\":0," +
      "\"LedgerSequence\":67850752," +
      "\"Sequence\":2470665," +
      "\"SigningPubKey\":\"\"," +
      "\"TransactionType\":\"SetFee\"," +
      "\"BaseFeeDrops\":\"10\"," +
      "\"ReserveBaseDrops\":\"20000000\"," +
      "\"ReserveIncrementDrops\":\"5000000\"}";

    SetFee setFee = (SetFee) objectMapper.readValue(json, Transaction.class);

    assertThat(setFee.flags()).isEqualTo(TransactionFlags.EMPTY);
    assertThat(setFee.transactionFlags()).isEqualTo(TransactionFlags.EMPTY);
    assertThat(setFee.getClass().getMethod("flags").invoke(setFee)).isEqualTo(TransactionFlags.EMPTY);
    assertThat(setFee.unknownFields()).doesNotContainKey("Flags");
    assertThat(objectMapper.readTree(objectMapper.writeValueAsString(setFee)).get("Flags").asInt()).isZero();
  }

  /**
   * Builds a {@link SetFee} JSON document from the supplied fee fields, which are written in the order given.
   *
   * @param feeFields Comma-separated JSON members for the fee fields.
   *
   * @return A JSON {@link String}.
   */
  private static String setFeeJson(String feeFields) {
    return "{" +
      "\"Account\":\"rrrrrrrrrrrrrrrrrrrrrhoLvTp\"," +
      "\"Fee\":\"0\"," +
      "\"LedgerSequence\":66462465," +
      "\"Sequence\":0," +
      "\"SigningPubKey\":\"\"," +
      "\"TransactionType\":\"SetFee\"," +
      feeFields + "}";
  }

  // The following tests pin the behavior documented on SetFee: each *Drops field has a pre-XRPFees @JsonAlias, and if
  // a document carries both spellings (which xrpld never emits), the later key wins and the duplication itself raises
  // no error.

  @Test
  public void baseFeeDropsWinsWhenItFollowsBaseFee() throws JsonProcessingException {
    // BaseFee is hex ("ff" is 255 drops), BaseFeeDrops is decimal drops.
    String json = setFeeJson(
      "\"BaseFee\":\"ff\",\"BaseFeeDrops\":\"10\"," +
        "\"ReserveBaseDrops\":\"10000000\",\"ReserveIncrementDrops\":\"2000000\""
    );

    SetFee setFee = (SetFee) objectMapper.readValue(json, Transaction.class);
    assertThat(setFee.baseFeeDrops()).isEqualTo(XrpCurrencyAmount.ofDrops(10));
  }

  @Test
  public void baseFeeWinsWhenItFollowsBaseFeeDrops() throws JsonProcessingException {
    // BaseFee is hex ("ff" is 255 drops), BaseFeeDrops is decimal drops.
    String json = setFeeJson(
      "\"BaseFeeDrops\":\"10\",\"BaseFee\":\"ff\"," +
        "\"ReserveBaseDrops\":\"10000000\",\"ReserveIncrementDrops\":\"2000000\""
    );

    SetFee setFee = (SetFee) objectMapper.readValue(json, Transaction.class);
    assertThat(setFee.baseFeeDrops()).isEqualTo(XrpCurrencyAmount.ofDrops(255));
  }

  @ParameterizedTest
  @ValueSource(strings = {
    // A malformed BaseFee (not hex), in the losing and then the winning position.
    "\"BaseFee\":\"zz\",\"BaseFeeDrops\":\"10\",\"ReserveBaseDrops\":\"10000000\"," +
      "\"ReserveIncrementDrops\":\"2000000\"",
    "\"BaseFeeDrops\":\"10\",\"BaseFee\":\"zz\",\"ReserveBaseDrops\":\"10000000\"," +
      "\"ReserveIncrementDrops\":\"2000000\"",
    // A malformed BaseFeeDrops (not decimal drops) that a later BaseFee would otherwise replace.
    "\"BaseFeeDrops\":\"zz\",\"BaseFee\":\"ff\",\"ReserveBaseDrops\":\"10000000\"," +
      "\"ReserveIncrementDrops\":\"2000000\"",
    // A malformed ReserveBase that a later ReserveBaseDrops would otherwise replace.
    "\"BaseFeeDrops\":\"10\",\"ReserveBase\":\"zz\",\"ReserveBaseDrops\":\"10000000\"," +
      "\"ReserveIncrementDrops\":\"2000000\"",
    // A malformed ReserveIncrement that a later ReserveIncrementDrops would otherwise replace.
    "\"BaseFeeDrops\":\"10\",\"ReserveBaseDrops\":\"10000000\",\"ReserveIncrement\":\"zz\"," +
      "\"ReserveIncrementDrops\":\"2000000\""
  })
  public void malformedValueIsRejectedEvenWhenTheOtherSpellingWouldWin(String feeFields) {
    // Each value is parsed as it is read, so a malformed value fails the parse whichever key would have won.
    assertThatThrownBy(() -> objectMapper.readValue(setFeeJson(feeFields), Transaction.class))
      .isInstanceOf(MismatchedInputException.class);
  }

  @Test
  public void reserveBaseDropsWinsWhenItFollowsReserveBase() throws JsonProcessingException {
    String json = setFeeJson(
      "\"BaseFeeDrops\":\"10\"," +
        "\"ReserveBase\":20000000,\"ReserveBaseDrops\":\"10000000\"," +
        "\"ReserveIncrementDrops\":\"2000000\""
    );

    SetFee setFee = (SetFee) objectMapper.readValue(json, Transaction.class);
    assertThat(setFee.reserveBaseDrops()).isEqualTo(XrpCurrencyAmount.ofDrops(10000000));
  }

  @Test
  public void reserveBaseWinsWhenItFollowsReserveBaseDrops() throws JsonProcessingException {
    String json = setFeeJson(
      "\"BaseFeeDrops\":\"10\"," +
        "\"ReserveBaseDrops\":\"10000000\",\"ReserveBase\":20000000," +
        "\"ReserveIncrementDrops\":\"2000000\""
    );

    SetFee setFee = (SetFee) objectMapper.readValue(json, Transaction.class);
    assertThat(setFee.reserveBaseDrops()).isEqualTo(XrpCurrencyAmount.ofDrops(20000000));
  }

  @Test
  public void reserveIncrementDropsWinsWhenItFollowsReserveIncrement() throws JsonProcessingException {
    String json = setFeeJson(
      "\"BaseFeeDrops\":\"10\",\"ReserveBaseDrops\":\"10000000\"," +
        "\"ReserveIncrement\":5000000,\"ReserveIncrementDrops\":\"2000000\""
    );

    SetFee setFee = (SetFee) objectMapper.readValue(json, Transaction.class);
    assertThat(setFee.reserveIncrementDrops()).isEqualTo(XrpCurrencyAmount.ofDrops(2000000));
  }

  @Test
  public void reserveIncrementWinsWhenItFollowsReserveIncrementDrops() throws JsonProcessingException {
    String json = setFeeJson(
      "\"BaseFeeDrops\":\"10\",\"ReserveBaseDrops\":\"10000000\"," +
        "\"ReserveIncrementDrops\":\"2000000\",\"ReserveIncrement\":5000000"
    );

    SetFee setFee = (SetFee) objectMapper.readValue(json, Transaction.class);
    assertThat(setFee.reserveIncrementDrops()).isEqualTo(XrpCurrencyAmount.ofDrops(5000000));
  }

  @Test
  public void preXrpFeesTransactionSerializesWithDropsNames() throws JsonProcessingException {
    String json = setFeeJson(
      "\"ReserveIncrement\":5000000,\"ReserveBase\":20000000,\"ReferenceFeeUnits\":10,\"BaseFee\":\"a\""
    );

    Transaction setFee = objectMapper.readValue(json, Transaction.class);
    JsonNode reserialized = objectMapper.readTree(objectMapper.writeValueAsString(setFee));

    // Serialization always writes the *Drops names (as decimal drops strings), never the pre-XRPFees names, so a
    // historical SetFee does not serialize back to its original JSON.
    assertThat(reserialized.get("BaseFeeDrops").asText()).isEqualTo("10");
    assertThat(reserialized.get("ReserveBaseDrops").asText()).isEqualTo("20000000");
    assertThat(reserialized.get("ReserveIncrementDrops").asText()).isEqualTo("5000000");
    assertThat(reserialized.get("ReferenceFeeUnits").asInt()).isEqualTo(10);
    assertThat(reserialized.has("BaseFee")).isFalse();
    assertThat(reserialized.has("ReserveBase")).isFalse();
    assertThat(reserialized.has("ReserveIncrement")).isFalse();
  }
}
