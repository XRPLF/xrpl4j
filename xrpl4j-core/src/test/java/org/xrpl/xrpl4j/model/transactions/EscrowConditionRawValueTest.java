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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.google.common.hash.Hashing;
import com.google.common.io.BaseEncoding;
import com.google.common.io.Resources;
import com.google.common.primitives.UnsignedInteger;
import com.ripple.cryptoconditions.Condition;
import com.ripple.cryptoconditions.CryptoConditionReader;
import com.ripple.cryptoconditions.CryptoConditionWriter;
import com.ripple.cryptoconditions.PreimageSha256Fulfillment;
import com.ripple.cryptoconditions.der.DerEncodingException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.xrpl.xrpl4j.codec.binary.XrplBinaryCodec;
import org.xrpl.xrpl4j.model.AbstractJsonTest;
import org.xrpl.xrpl4j.model.client.transactions.TransactionResult;
import org.xrpl.xrpl4j.model.ledger.EscrowObject;
import org.xrpl.xrpl4j.model.transactions.metadata.CreatedNode;
import org.xrpl.xrpl4j.model.transactions.metadata.ImmutableMetaEscrowObject;
import org.xrpl.xrpl4j.model.transactions.metadata.MetaEscrowObject;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;

/**
 * Unit tests for {@code conditionRawValue()} on {@link EscrowCreate}, {@link EscrowObject} and
 * {@link MetaEscrowObject}, and for {@link EscrowConditionNormalizer}.
 */
class EscrowConditionRawValueTest extends AbstractJsonTest {

  /**
   * Everything in a condition that follows its outer length field.
   */
  private static final String CONDITION_BODY =
    "802066687AADF862BD776C8FC18B8E9F8E20089714856EE233B3902A591D0D5F2925810120";
  private static final String CANONICAL_CONDITION = "A025" + CONDITION_BODY;
  private static final String PADDED_CONDITION = "A0850000000025" + CONDITION_BODY;

  /**
   * A validated Testnet transaction whose Condition encodes its length in five bytes.
   */
  @Test
  void validatedTransactionWithPaddedConditionKeepsItsHash() throws IOException {
    JsonNode fixture = objectMapper.readTree(
      Resources.getResource("escrow-transactions/escrow-create-padded-condition.json")
    );

    TransactionResult<EscrowCreate> result = objectMapper.convertValue(
      fixture,
      objectMapper.getTypeFactory().constructParametricType(TransactionResult.class, EscrowCreate.class)
    );

    EscrowCreate escrowCreate = result.transaction();
    assertThat(escrowCreate.condition()).isEmpty();
    assertThat(escrowCreate.conditionRawValue()).contains(PADDED_CONDITION);

    MetaEscrowObject createdEscrow = result.metadata().get().affectedNodes().stream()
      .filter(CreatedNode.class::isInstance)
      .map(node -> ((CreatedNode<?>) node).newFields())
      .filter(MetaEscrowObject.class::isInstance)
      .map(MetaEscrowObject.class::cast)
      .findFirst()
      .get();
    assertThat(createdEscrow.condition()).isEmpty();
    assertThat(createdEscrow.conditionRawValue()).contains(PADDED_CONDITION);

    // The hash of a transaction is the SHA-512Half of the "TXN" prefix and its signed bytes.
    String signedBytes = XrplBinaryCodec.getInstance().encode(objectMapper.writeValueAsString(escrowCreate));
    String hash = Hashing.sha512().hashBytes(BaseEncoding.base16().decode("54584E00" + signedBytes))
      .toString().substring(0, 64).toUpperCase(Locale.US);
    assertThat(hash).isEqualTo(fixture.get("hash").asText());
  }

  @ParameterizedTest
  @ValueSource(strings = {
    "A08125" + CONDITION_BODY,
    "A08400000025" + CONDITION_BODY,
    PADDED_CONDITION,
    CANONICAL_CONDITION + "00",
    "1234",
    "123",
    "not hex",
    ""
  })
  void nonCanonicalConditionsKeepOnlyTheRawValue(String rawValue) throws JsonProcessingException {
    EscrowCreate escrowCreate = objectMapper.readValue(escrowCreateJson(rawValue), EscrowCreate.class);
    assertThat(escrowCreate.condition()).isEmpty();
    assertThat(escrowCreate.conditionRawValue()).contains(rawValue);
    assertThat(escrowCreate.conditionHex()).contains(rawValue);
    assertThat(escrowCreate.unknownFields()).isEmpty();
    assertThat(conditionInJson(escrowCreate)).isEqualTo(rawValue);

    EscrowObject escrowObject = objectMapper.readValue(escrowObjectJson(rawValue), EscrowObject.class);
    assertThat(escrowObject.condition()).isEmpty();
    assertThat(escrowObject.conditionRawValue()).contains(rawValue);
    assertThat(conditionInJson(escrowObject)).isEqualTo(rawValue);

    MetaEscrowObject metaEscrowObject = objectMapper.readValue(conditionJson(rawValue), MetaEscrowObject.class);
    assertThat(metaEscrowObject.condition()).isEmpty();
    assertThat(metaEscrowObject.conditionRawValue()).contains(rawValue);
    assertThat(conditionInJson(metaEscrowObject)).isEqualTo(rawValue);
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  void canonicalConditionsKeepOnlyTheCondition(boolean upperCase)
    throws JsonProcessingException, DerEncodingException {
    Condition expected = canonicalCondition();
    String rawValue = upperCase ? CANONICAL_CONDITION : CANONICAL_CONDITION.toLowerCase(Locale.US);

    EscrowCreate escrowCreate = objectMapper.readValue(escrowCreateJson(rawValue), EscrowCreate.class);
    assertThat(escrowCreate.condition()).contains(expected);
    assertThat(escrowCreate.conditionRawValue()).isEmpty();
    assertThat(escrowCreate.conditionHex()).contains(CANONICAL_CONDITION);
    assertThat(escrowCreate.unknownFields()).isEmpty();
    assertThat(conditionInJson(escrowCreate)).isEqualTo(CANONICAL_CONDITION);

    EscrowObject escrowObject = objectMapper.readValue(escrowObjectJson(rawValue), EscrowObject.class);
    assertThat(escrowObject.condition()).contains(expected);
    assertThat(escrowObject.conditionRawValue()).isEmpty();
    assertThat(escrowObject.conditionHex()).contains(CANONICAL_CONDITION);
    assertThat(conditionInJson(escrowObject)).isEqualTo(CANONICAL_CONDITION);

    MetaEscrowObject metaEscrowObject = objectMapper.readValue(conditionJson(rawValue), MetaEscrowObject.class);
    assertThat(metaEscrowObject.condition()).contains(expected);
    assertThat(metaEscrowObject.conditionRawValue()).isEmpty();
    assertThat(metaEscrowObject.conditionHex()).contains(CANONICAL_CONDITION);
    assertThat(conditionInJson(metaEscrowObject)).isEqualTo(CANONICAL_CONDITION);
  }

  @Test
  void clearingTheConditionOfACopyRemovesIt() throws JsonProcessingException {
    EscrowCreate escrowCreate = EscrowCreate.builder()
      .from(objectMapper.readValue(escrowCreateJson(CANONICAL_CONDITION), EscrowCreate.class))
      .condition(Optional.empty())
      .build();
    assertThat(escrowCreate.conditionHex()).isEmpty();
    assertThat(objectMapper.valueToTree(escrowCreate).has("Condition")).isFalse();

    EscrowObject escrowObject = EscrowObject.builder()
      .from(objectMapper.readValue(escrowObjectJson(CANONICAL_CONDITION), EscrowObject.class))
      .condition(Optional.empty())
      .build();
    assertThat(escrowObject.conditionHex()).isEmpty();
    assertThat(objectMapper.valueToTree(escrowObject).has("Condition")).isFalse();

    MetaEscrowObject metaEscrowObject = ImmutableMetaEscrowObject.builder()
      .from(objectMapper.readValue(conditionJson(CANONICAL_CONDITION), MetaEscrowObject.class))
      .condition(Optional.empty())
      .build();
    assertThat(metaEscrowObject.conditionHex()).isEmpty();
    assertThat(objectMapper.valueToTree(metaEscrowObject).has("Condition")).isFalse();
  }

  @Test
  void replacingTheConditionOfACopyReplacesIt() throws JsonProcessingException, DerEncodingException {
    Condition replacement = PreimageSha256Fulfillment.from("replacement".getBytes(StandardCharsets.UTF_8))
      .getDerivedCondition();
    String replacementHex = BaseEncoding.base16().encode(CryptoConditionWriter.writeCondition(replacement));

    EscrowCreate escrowCreate = EscrowCreate.builder()
      .from(objectMapper.readValue(escrowCreateJson(CANONICAL_CONDITION), EscrowCreate.class))
      .condition(replacement)
      .build();
    assertThat(escrowCreate.condition()).contains(replacement);
    assertThat(conditionInJson(escrowCreate)).isEqualTo(replacementHex);

    EscrowObject escrowObject = EscrowObject.builder()
      .from(objectMapper.readValue(escrowObjectJson(CANONICAL_CONDITION), EscrowObject.class))
      .condition(replacement)
      .build();
    assertThat(escrowObject.condition()).contains(replacement);
    assertThat(conditionInJson(escrowObject)).isEqualTo(replacementHex);

    MetaEscrowObject metaEscrowObject = ImmutableMetaEscrowObject.builder()
      .from(objectMapper.readValue(conditionJson(CANONICAL_CONDITION), MetaEscrowObject.class))
      .condition(replacement)
      .build();
    assertThat(metaEscrowObject.condition()).contains(replacement);
    assertThat(conditionInJson(metaEscrowObject)).isEqualTo(replacementHex);
  }

  @Test
  void settingEquivalentConditionAndRawValueKeepsOnlyTheCondition() throws DerEncodingException {
    EscrowCreate escrowCreate = escrowCreateBuilder()
      .condition(canonicalCondition())
      .conditionRawValue(CANONICAL_CONDITION)
      .build();

    assertThat(escrowCreate).isEqualTo(escrowCreateBuilder().condition(canonicalCondition()).build());
    assertThat(escrowCreate.conditionRawValue()).isEmpty();
  }

  @Test
  void noConditionLeavesAllFieldsEmpty() {
    EscrowCreate escrowCreate = escrowCreateBuilder().build();

    assertThat(escrowCreate.condition()).isEmpty();
    assertThat(escrowCreate.conditionRawValue()).isEmpty();
    assertThat(escrowCreate.conditionHex()).isEmpty();
    assertThat(objectMapper.valueToTree(escrowCreate).has("Condition")).isFalse();
  }

  @Test
  void mismatchedConditionAndRawValueAreRejected() throws DerEncodingException {
    ImmutableEscrowCreate.Builder builder = escrowCreateBuilder()
      .condition(canonicalCondition())
      .conditionRawValue(PADDED_CONDITION);

    assertThatThrownBy(builder::build)
      .isInstanceOf(IllegalStateException.class)
      .hasMessage("condition and conditionRawValue should be equivalent if both are present.");
  }

  @Test
  void conditionKeyWithWrongLetterCaseIsRejected() {
    String json = escrowCreateJson(CANONICAL_CONDITION).replace("\"Condition\"", "\"condition\"");

    assertThatThrownBy(() -> objectMapper.readValue(json, EscrowCreate.class))
      .isInstanceOf(JsonProcessingException.class)
      .hasMessageContaining("it differs from the transaction field \"Condition\" only by letter case");
  }

  private static Condition canonicalCondition() throws DerEncodingException {
    return CryptoConditionReader.readCondition(BaseEncoding.base16().decode(CANONICAL_CONDITION));
  }

  private static ImmutableEscrowCreate.Builder escrowCreateBuilder() {
    return EscrowCreate.builder()
      .account(Address.of("rG84o2j8bfXr8xeMdAa968eNjspL7ty2in"))
      .fee(XrpCurrencyAmount.ofDrops(10))
      .sequence(UnsignedInteger.ONE)
      .amount(XrpCurrencyAmount.ofDrops(1000000))
      .destination(Address.of("rB8Lhm99xP8Ci9ZsAn8x8kmYJtBBJEgKFa"));
  }

  private String conditionInJson(Object object) {
    JsonNode json = objectMapper.valueToTree(object);
    assertThat(json.has("conditionRawValue")).isFalse();
    return json.get("Condition").asText();
  }

  private static String conditionJson(String condition) {
    return "{\"Condition\": \"" + condition + "\"}";
  }

  private static String escrowCreateJson(String condition) {
    return "{" +
      "  \"TransactionType\": \"EscrowCreate\"," +
      "  \"Account\": \"rG84o2j8bfXr8xeMdAa968eNjspL7ty2in\"," +
      "  \"Fee\": \"10\"," +
      "  \"Sequence\": 1," +
      "  \"SigningPubKey\": \"\"," +
      "  \"Amount\": \"1000000\"," +
      "  \"Destination\": \"rB8Lhm99xP8Ci9ZsAn8x8kmYJtBBJEgKFa\"," +
      "  \"Condition\": \"" + condition + "\"" +
      "}";
  }

  private static String escrowObjectJson(String condition) {
    return "{" +
      "  \"LedgerEntryType\": \"Escrow\"," +
      "  \"Account\": \"rG84o2j8bfXr8xeMdAa968eNjspL7ty2in\"," +
      "  \"Amount\": \"1000000\"," +
      "  \"Destination\": \"rB8Lhm99xP8Ci9ZsAn8x8kmYJtBBJEgKFa\"," +
      "  \"Flags\": 0," +
      "  \"OwnerNode\": \"0\"," +
      "  \"PreviousTxnID\": \"6CAB841B03E6095D334BDD32C112478E6B31B8A3607462F6070EFFBF754C7063\"," +
      "  \"PreviousTxnLgrSeq\": 731654," +
      "  \"index\": \"A9900512CE5A89979B82C247BEAF968CE65F870353AF3631F458EF1983CC725E\"," +
      "  \"Condition\": \"" + condition + "\"" +
      "}";
  }
}
