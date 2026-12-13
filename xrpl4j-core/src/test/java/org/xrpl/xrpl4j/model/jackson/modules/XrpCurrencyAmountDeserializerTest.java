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

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import com.google.common.base.Strings;
import com.google.common.primitives.UnsignedLong;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.xrpl.xrpl4j.model.AbstractJsonTest;
import org.xrpl.xrpl4j.model.transactions.Payment;
import org.xrpl.xrpl4j.model.transactions.PaymentChannelClaim;
import org.xrpl.xrpl4j.model.transactions.Transaction;
import org.xrpl.xrpl4j.model.transactions.XrpCurrencyAmount;

import java.util.Locale;

/**
 * Unit tests for {@link XrpCurrencyAmountDeserializer}.
 *
 * <p>These tests guard against non-standard XRP drops amounts (e.g. exponential notation like {@code "1e6"}) being
 * silently coerced by {@link com.fasterxml.jackson.core.JsonParser#getValueAsLong()} into a different drops value
 * than what an application may have already validated against the raw input.</p>
 */
class XrpCurrencyAmountDeserializerTest extends AbstractJsonTest {

  @Test
  void deserializesPlainIntegerDropsString() throws JsonProcessingException {
    XrpCurrencyAmount amount = objectMapper.readValue("\"1000000\"", XrpCurrencyAmount.class);
    assertThat(amount).isEqualTo(XrpCurrencyAmount.ofDrops(1000000));
  }

  @Test
  void deserializesNegativeIntegerDropsString() throws JsonProcessingException {
    XrpCurrencyAmount amount = objectMapper.readValue("\"-1000000\"", XrpCurrencyAmount.class);
    assertThat(amount).isEqualTo(XrpCurrencyAmount.ofDrops(UnsignedLong.valueOf(1000000), true));
  }

  @ParameterizedTest
  @ValueSource(strings = {"0001000000", "00", "01", "-00", "-01", "-0001000000", "-"})
  void rejectsLeadingZerosAndBareSign(String drops) {
    assertThatThrownBy(() -> objectMapper.readValue("\"" + drops + "\"", XrpCurrencyAmount.class))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("XRP drops amount must be a plain integer string");
  }

  @Test
  void normalizesNegativeZero() throws JsonProcessingException {
    XrpCurrencyAmount amount = objectMapper.readValue("\"-0\"", XrpCurrencyAmount.class);
    assertThat(amount).isEqualTo(XrpCurrencyAmount.ofDrops(0));
    assertThat(amount.isNegative()).isFalse();
    assertThat(objectMapper.writeValueAsString(amount)).isEqualTo("\"0\"");
  }

  @Test
  void rejectsExponentialNotation() {
    assertThatThrownBy(() -> objectMapper.readValue("\"1e6\"", XrpCurrencyAmount.class))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("XRP drops amount must be a plain integer string")
      .hasMessageContaining("1e6");
  }

  @Test
  void rejectsDecimalAmount() {
    assertThatThrownBy(() -> objectMapper.readValue("\"1.0\"", XrpCurrencyAmount.class))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("XRP drops amount must be a plain integer string");
  }

  @Test
  void rejectsHexAmount() {
    assertThatThrownBy(() -> objectMapper.readValue("\"0x1\"", XrpCurrencyAmount.class))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("XRP drops amount must be a plain integer string");
  }

  @Test
  void rejectsLeadingPlusSign() {
    assertThatThrownBy(() -> objectMapper.readValue("\"+1000000\"", XrpCurrencyAmount.class))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("XRP drops amount must be a plain integer string");
  }

  @Test
  void rejectsWhitespace() {
    assertThatThrownBy(() -> objectMapper.readValue("\" 1000000\"", XrpCurrencyAmount.class))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("XRP drops amount must be a plain integer string");
  }

  @Test
  void rejectsEmptyString() {
    assertThatThrownBy(() -> objectMapper.readValue("\"\"", XrpCurrencyAmount.class))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("XRP drops amount must be a plain integer string");
  }

  @Test
  void rejectsNonScalarAmount() {
    assertThatThrownBy(() -> objectMapper.readValue("{}", XrpCurrencyAmount.class))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("XRP drops amount must be a plain integer string");
  }

  @Test
  void rejectsOutOfRangeAmount() {
    assertThatThrownBy(() -> objectMapper.readValue("\"99999999999999999999\"", XrpCurrencyAmount.class))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("exceeds the maximum of 100,000,000,000,000,000 drops");
  }

  @Test
  void rejectsOneDropOverMax() {
    assertThatThrownBy(() -> objectMapper.readValue("\"100000000000000001\"", XrpCurrencyAmount.class))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("exceeds the maximum of 100,000,000,000,000,000 drops");
  }

  @Test
  void acceptsMaxAmount() throws JsonProcessingException {
    assertThat(objectMapper.readValue("\"100000000000000000\"", XrpCurrencyAmount.class))
      .isEqualTo(XrpCurrencyAmount.ofDrops(UnsignedLong.valueOf("100000000000000000")));
  }

  @Test
  void acceptsNegativeMaxAmount() throws JsonProcessingException {
    assertThat(objectMapper.readValue("\"-100000000000000000\"", XrpCurrencyAmount.class))
      .isEqualTo(XrpCurrencyAmount.ofDrops(UnsignedLong.valueOf("100000000000000000"), true));
  }

  @Test
  void rejectsTrailingNewline() {
    assertThatThrownBy(() -> objectMapper.readValue("\"1000000\\n\"", XrpCurrencyAmount.class))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("XRP drops amount must be a plain integer string");
  }

  @Test
  void rejectsUnquotedIntegerAboveLongRangeInPayment() {
    assertThatThrownBy(() -> objectMapper.readValue(paymentJson("99999999999999999999"), Payment.class))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("exceeds the maximum of 100,000,000,000,000,000 drops");
  }

  @Test
  void acceptsNegativeUnquotedIntegerInPayment() throws JsonProcessingException {
    Payment payment = objectMapper.readValue(paymentJson("-5"), Payment.class);
    assertThat(payment.amount()).isEqualTo(XrpCurrencyAmount.ofDrops(UnsignedLong.valueOf(5), true));
  }

  @Test
  void normalizesNegativeZeroInPayment() throws JsonProcessingException {
    Payment payment = objectMapper.readValue(paymentJson("\"-0\""), Payment.class);
    assertThat(payment.amount()).isEqualTo(XrpCurrencyAmount.ofDrops(0));
  }

  @Test
  void rejectsBooleanAmountInPayment() {
    assertThatThrownBy(() -> objectMapper.readValue(paymentJson("true"), Payment.class))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("XRP drops amount must be a plain integer string");
  }

  @Test
  void reportsBooleanTokenByTypeNotValue() {
    assertThatThrownBy(() -> objectMapper.readValue("true", XrpCurrencyAmount.class))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("but was VALUE_TRUE token");
  }

  @Test
  void truncatesLongInputInErrorMessage() {
    String longValue = Strings.repeat("1", 1000) + "x";
    assertThatThrownBy(() -> objectMapper.readValue("\"" + longValue + "\"", XrpCurrencyAmount.class))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("\"" + Strings.repeat("1", 64) + "...\" (1001 chars)")
      .satisfies(e -> assertThat(e.getMessage()).doesNotContain(Strings.repeat("1", 65)));
  }

  @Test
  void truncatesLongOverMaxInputInErrorMessage() {
    String longValue = Strings.repeat("9", 1000);
    assertThatThrownBy(() -> objectMapper.readValue("\"" + longValue + "\"", XrpCurrencyAmount.class))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("exceeds the maximum")
      .hasMessageContaining("(1000 chars)")
      .satisfies(e -> assertThat(e.getMessage()).doesNotContain(Strings.repeat("9", 65)));
  }

  @Test
  void doesNotTruncateShortInputInErrorMessage() {
    assertThatThrownBy(() -> objectMapper.readValue("\"" + Strings.repeat("1", 63) + "x\"", XrpCurrencyAmount.class))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("\"" + Strings.repeat("1", 63) + "x\"")
      .satisfies(e -> assertThat(e.getMessage()).doesNotContain("chars)"));
  }

  @Test
  void rejectsArrayAmountInPayment() {
    assertThatThrownBy(() -> objectMapper.readValue(paymentJson("[]"), Payment.class))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("but was a JSON ARRAY value");
  }

  @Test
  void rejectsEmptyObjectAmountInPayment() {
    assertThatThrownBy(() -> objectMapper.readValue(paymentJson("{}"), Payment.class))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("missing required field \"currency\"");
  }

  @Test
  void rejectsIssuedCurrencyAmountMissingIssuer() {
    String amount = "{\"currency\":\"USD\",\"value\":\"1\"}";
    assertThatThrownBy(() -> objectMapper.readValue(paymentJson(amount), Payment.class))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("missing required field \"issuer\"");
  }

  @Test
  void rejectsMptAmountMissingValue() {
    String amount = "{\"mpt_issuance_id\":\"000004C463C52827307480341125DA0577DEFC38405B0E3E\"}";
    assertThatThrownBy(() -> objectMapper.readValue(paymentJson(amount), Payment.class))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("missing required field \"value\"");
  }

  private static String paymentJson(String amountLiteral) {
    return "{" +
      "  \"Account\": \"rsA2LpzuawewSBQXkiju3YQTMzW13pAAdW\"," +
      "  \"Fee\": \"10\"," +
      "  \"Sequence\": 1," +
      "  \"TransactionType\": \"Payment\"," +
      "  \"Destination\": \"rsA2LpzuawewSBQXkiju3YQTMzW13pAAdW\"," +
      "  \"Amount\": " + amountLiteral + "," +
      "  \"SigningPubKey\": \"02356E89059A75438887F9FEE2056A2890DB82A68353BE9C0C0C8F89C0018B37FC\"" +
      "}";
  }

  @Test
  void rejectsOverMaxWithStableGroupingUnderGermanLocale() {
    Locale original = Locale.getDefault();
    Locale.setDefault(Locale.GERMANY);
    try {
      assertThatThrownBy(() -> objectMapper.readValue("\"100000000000000001\"", XrpCurrencyAmount.class))
        .isInstanceOf(MismatchedInputException.class)
        .hasMessageContaining("exceeds the maximum of 100,000,000,000,000,000 drops");
    } finally {
      Locale.setDefault(original);
    }
  }

  @Test
  void rejectsLongMinValue() {
    assertThatThrownBy(() -> objectMapper.readValue("\"-9223372036854775808\"", XrpCurrencyAmount.class))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("exceeds the maximum of 100,000,000,000,000,000 drops");
  }

  @Test
  void rejectsNonStandardAmountInPaymentChannelClaim() {
    String json = "{" +
      "  \"Account\": \"rsA2LpzuawewSBQXkiju3YQTMzW13pAAdW\"," +
      "  \"Fee\": \"10\"," +
      "  \"Sequence\": 1," +
      "  \"TransactionType\": \"PaymentChannelClaim\"," +
      "  \"Channel\": \"C1AE6DDDEEC05CF2978C0BAD6FE302948E9533691DC749DCDD3B9E5992CA6198\"," +
      "  \"Balance\": \"1000000\"," +
      "  \"Amount\": \"1e6\"," +
      "  \"SigningPubKey\": \"02356E89059A75438887F9FEE2056A2890DB82A68353BE9C0C0C8F89C0018B37FC\"" +
      "}";

    assertThatThrownBy(() -> objectMapper.readValue(json, PaymentChannelClaim.class))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("XRP drops amount must be a plain integer string");
  }

  @Test
  void rejectsNonStandardAmountInPayment() {
    String json = "{" +
      "  \"Account\": \"rsA2LpzuawewSBQXkiju3YQTMzW13pAAdW\"," +
      "  \"Fee\": \"10\"," +
      "  \"Sequence\": 1," +
      "  \"TransactionType\": \"Payment\"," +
      "  \"Destination\": \"rsA2LpzuawewSBQXkiju3YQTMzW13pAAdW\"," +
      "  \"Amount\": \"1e6\"," +
      "  \"SigningPubKey\": \"02356E89059A75438887F9FEE2056A2890DB82A68353BE9C0C0C8F89C0018B37FC\"" +
      "}";

    assertThatThrownBy(() -> objectMapper.readValue(json, Payment.class))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("XRP drops amount must be a plain integer string");
  }

  @Test
  void acceptsUnquotedNumberAmountInPayment() throws JsonProcessingException {
    String json = "{" +
      "  \"Account\": \"rsA2LpzuawewSBQXkiju3YQTMzW13pAAdW\"," +
      "  \"Fee\": \"10\"," +
      "  \"Sequence\": 1," +
      "  \"TransactionType\": \"Payment\"," +
      "  \"Destination\": \"rsA2LpzuawewSBQXkiju3YQTMzW13pAAdW\"," +
      "  \"Amount\": 1000000," +
      "  \"SigningPubKey\": \"02356E89059A75438887F9FEE2056A2890DB82A68353BE9C0C0C8F89C0018B37FC\"" +
      "}";

    Payment payment = objectMapper.readValue(json, Payment.class);
    assertThat(payment.amount()).isEqualTo(XrpCurrencyAmount.ofDrops(1000000));
  }

  @Test
  void acceptsUnquotedIntegerFee() throws JsonProcessingException {
    String json = "{" +
      "  \"Account\": \"rsA2LpzuawewSBQXkiju3YQTMzW13pAAdW\"," +
      "  \"Fee\": 10," +
      "  \"Sequence\": 1," +
      "  \"TransactionType\": \"Payment\"," +
      "  \"Destination\": \"rsA2LpzuawewSBQXkiju3YQTMzW13pAAdW\"," +
      "  \"Amount\": \"1000000\"," +
      "  \"SigningPubKey\": \"02356E89059A75438887F9FEE2056A2890DB82A68353BE9C0C0C8F89C0018B37FC\"" +
      "}";

    Payment payment = objectMapper.readValue(json, Payment.class);
    assertThat(payment.fee()).isEqualTo(XrpCurrencyAmount.ofDrops(10));
  }

  @Test
  void rejectsUnquotedFloatAmountInPayment() {
    String json = "{" +
      "  \"Account\": \"rsA2LpzuawewSBQXkiju3YQTMzW13pAAdW\"," +
      "  \"Fee\": \"10\"," +
      "  \"Sequence\": 1," +
      "  \"TransactionType\": \"Payment\"," +
      "  \"Destination\": \"rsA2LpzuawewSBQXkiju3YQTMzW13pAAdW\"," +
      "  \"Amount\": 1.5," +
      "  \"SigningPubKey\": \"02356E89059A75438887F9FEE2056A2890DB82A68353BE9C0C0C8F89C0018B37FC\"" +
      "}";

    assertThatThrownBy(() -> objectMapper.readValue(json, Payment.class))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("XRP drops amount must be a plain integer string");
  }

  /**
   * With {@link DeserializationFeature#USE_BIG_DECIMAL_FOR_FLOATS} enabled, a float replayed from a JSON tree (as
   * {@link Transaction} deserialization does) is a {@link java.math.BigDecimal}, whose string form can be a plain
   * integer (e.g. {@code 1.234567e6} becomes {@code "1234567"}). Float tokens must be rejected by type, not by how
   * their string form happens to look.
   */
  @ParameterizedTest
  @ValueSource(strings = {"1.234567e6", "1.0", "1.5e1", "0.1e1", "1E0", "1e6", "1.5"})
  void rejectsUnquotedFloatFeeWhenUsingBigDecimalForFloats(String fee) {
    ObjectMapper bigDecimalMapper = objectMapper.copy().enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS);
    String json = "{" +
      "  \"Account\": \"rsA2LpzuawewSBQXkiju3YQTMzW13pAAdW\"," +
      "  \"Fee\": " + fee + "," +
      "  \"Sequence\": 1," +
      "  \"TransactionType\": \"Payment\"," +
      "  \"Destination\": \"rsA2LpzuawewSBQXkiju3YQTMzW13pAAdW\"," +
      "  \"Amount\": \"1000000\"," +
      "  \"SigningPubKey\": \"02356E89059A75438887F9FEE2056A2890DB82A68353BE9C0C0C8F89C0018B37FC\"" +
      "}";

    assertThatThrownBy(() -> bigDecimalMapper.readValue(json, Transaction.class))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("XRP drops amount must be a plain integer string")
      .hasMessageContaining("but was VALUE_NUMBER_FLOAT token");
  }

  @ParameterizedTest
  @ValueSource(strings = {"1.234567e6", "1.0", "1e6", "1.5"})
  void rejectsUnquotedFloat(String drops) {
    assertThatThrownBy(() -> objectMapper.readValue(drops, XrpCurrencyAmount.class))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("but was VALUE_NUMBER_FLOAT token");
  }

  @Test
  void rejectsUnavailableSendMax() {
    String json = "{" +
      "  \"Account\": \"rsA2LpzuawewSBQXkiju3YQTMzW13pAAdW\"," +
      "  \"Fee\": \"10\"," +
      "  \"Sequence\": 1," +
      "  \"TransactionType\": \"Payment\"," +
      "  \"Destination\": \"rsA2LpzuawewSBQXkiju3YQTMzW13pAAdW\"," +
      "  \"Amount\": \"1000000\"," +
      "  \"SendMax\": \"unavailable\"," +
      "  \"SigningPubKey\": \"02356E89059A75438887F9FEE2056A2890DB82A68353BE9C0C0C8F89C0018B37FC\"" +
      "}";

    assertThatThrownBy(() -> objectMapper.readValue(json, Payment.class))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("XRP drops amount must be a plain integer string");
  }
}
