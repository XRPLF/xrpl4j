package org.xrpl.xrpl4j.model.jackson;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.consumer.ConsumerDateType;
import com.fasterxml.jackson.core.JsonParseException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.guava.GuavaModule;
import com.fasterxml.jackson.datatype.jdk8.Jdk8Module;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.xrpl.xrpl4j.model.jackson.modules.Xrpl4jModule;
import org.xrpl.xrpl4j.model.transactions.Address;
import org.xrpl.xrpl4j.model.transactions.Payment;
import org.xrpl.xrpl4j.model.transactions.Transaction;
import org.xrpl.xrpl4j.model.transactions.XrpCurrencyAmount;

/**
 * Unit tests that verify the mapper returned by {@link ObjectMapperFactory#create()} never lets a second JSON key
 * replace the value of a typed transaction field. A document that names a field twice (exactly, or in a different
 * letter case) must fail, so that the transaction that gets signed, and the JSON it is written back out as, is the
 * one a caller saw under the canonical keys.
 */
class TransactionJsonKeyStrictnessTest {

  private static final String CANONICAL_DESTINATION = "rN7n7otQDd6FczFgLdSqtcsAUxDkw6fzRH";
  private static final String OTHER_DESTINATION = "rPT1Sjq2YGrBMTttX4GZHjKu9dyfzbpAYe";

  private static final String CANONICAL_FIELDS =
    "\"TransactionType\":\"Payment\"," +
      "\"Account\":\"rHb9CJAWyB4rj91VRWn96DkukG4bwdtyTh\"," +
      "\"Destination\":\"" + CANONICAL_DESTINATION + "\"," +
      "\"Amount\":\"1000\"," +
      "\"Fee\":\"10\"," +
      "\"Sequence\":2," +
      "\"SigningPubKey\":\"\"";

  private static final String CANONICAL_JSON = "{" + CANONICAL_FIELDS + "}";

  private static final String CASE_VARIANT_JSON = "{" + CANONICAL_FIELDS +
    ",\"destination\":\"" + OTHER_DESTINATION + "\"}";

  private final ObjectMapper objectMapper = ObjectMapperFactory.create();

  @ParameterizedTest
  @ValueSource(classes = {Payment.class, Transaction.class})
  void caseVariantKeysNextToCanonicalKeysAreRejected(Class<? extends Transaction> type) {
    assertThatThrownBy(() -> objectMapper.readValue(CASE_VARIANT_JSON, type))
      .isInstanceOf(JsonMappingException.class)
      .hasMessageContaining("\"destination\"")
      .hasMessageContaining("\"Destination\"");
  }

  /**
   * The key is rejected even when the canonical one is absent. Otherwise an optional field supplied under the wrong
   * letter case would be dropped from the typed transaction yet written back out by {@code unknownFields()}.
   */
  @ParameterizedTest
  @ValueSource(classes = {Payment.class, Transaction.class})
  void caseVariantKeyOfAbsentOptionalFieldIsRejected(Class<? extends Transaction> type) {
    String json = "{" + CANONICAL_FIELDS + ",\"destinationTag\":7}";

    assertThatThrownBy(() -> objectMapper.readValue(json, type))
      .isInstanceOf(JsonMappingException.class)
      .hasMessageContaining("\"destinationTag\"")
      .hasMessageContaining("\"DestinationTag\"");
  }

  @ParameterizedTest
  @ValueSource(strings = {"account", "ACCOUNT", "fee", "FEE", "sequence", "transactionType", "signingPubKey", "flags"})
  void caseVariantKeyOfCommonFieldIsRejected(String caseVariantKey) {
    String json = "{" + CANONICAL_FIELDS + ",\"" + caseVariantKey + "\":\"1\"}";

    assertThatThrownBy(() -> objectMapper.readValue(json, Payment.class))
      .isInstanceOf(JsonMappingException.class)
      .hasMessageContaining("\"" + caseVariantKey + "\"");
  }

  @Test
  void caseVariantKeysAreRejectedByConsumerMapperThatRegistersXrpl4jModule() {
    ObjectMapper consumerMapper = JsonMapper.builder()
      .addModule(new Jdk8Module())
      .addModule(new GuavaModule())
      .addModule(new Xrpl4jModule())
      .build();

    assertThatThrownBy(() -> consumerMapper.readValue(CASE_VARIANT_JSON, Payment.class))
      .isInstanceOf(JsonMappingException.class)
      .hasMessageContaining("\"destination\"");
  }

  /**
   * A key xrpl4j does not model, and that is not a case variant of one it does, is still kept: this is how fields
   * added by future amendments survive a round trip.
   */
  @ParameterizedTest
  @ValueSource(classes = {Payment.class, Transaction.class})
  void unknownKeysThatAreNotCaseVariantsAreKept(Class<? extends Transaction> type) throws JsonProcessingException {
    String json = "{" + CANONICAL_FIELDS + ",\"SomeFutureField\":\"ABCD\",\"destination_note\":\"x\"}";

    Transaction transaction = objectMapper.readValue(json, type);

    assertThat(transaction.unknownFields())
      .containsOnlyKeys("SomeFutureField", "destination_note")
      .containsEntry("SomeFutureField", "ABCD");
    assertThat(objectMapper.readTree(objectMapper.writeValueAsString(transaction)).get("SomeFutureField").asText())
      .isEqualTo("ABCD");
  }

  @Test
  void caseVariantKeyAloneDoesNotSatisfyRequiredField() {
    String json = CANONICAL_JSON.replace("\"Destination\"", "\"destination\"");

    assertThatThrownBy(() -> objectMapper.readValue(json, Payment.class))
      .isInstanceOf(JsonProcessingException.class)
      .hasMessageContaining("destination");
  }

  @ParameterizedTest
  @ValueSource(classes = {Payment.class, Transaction.class})
  void duplicateKeysAreRejected(Class<? extends Transaction> type) {
    String json = "{" + CANONICAL_FIELDS + ",\"Destination\":\"" + OTHER_DESTINATION + "\"}";

    assertThatThrownBy(() -> objectMapper.readValue(json, type))
      .isInstanceOf(JsonParseException.class)
      .hasMessageContaining("Duplicate field 'Destination'");
  }

  @ParameterizedTest
  @ValueSource(classes = {Payment.class, Transaction.class})
  void duplicateKeysInNestedObjectsAreRejected(Class<? extends Transaction> type) {
    String json = "{" + CANONICAL_FIELDS + ",\"Memos\":[{\"Memo\":{\"MemoData\":\"AA\",\"MemoData\":\"BB\"}}]}";

    // Jackson reports a duplicate found while binding a nested property as a JsonMappingException that carries
    // the property path, rather than as the parser's own JsonParseException.
    assertThatThrownBy(() -> objectMapper.readValue(json, type))
      .isInstanceOf(JsonProcessingException.class)
      .hasMessageContaining("Duplicate field 'MemoData'");
  }

  @Test
  void duplicateKeysAreRejectedWhenReadingTree() {
    String json = "{" + CANONICAL_FIELDS + ",\"Amount\":\"100000000\"}";

    assertThatThrownBy(() -> objectMapper.readTree(json))
      .isInstanceOf(JsonParseException.class)
      .hasMessageContaining("Duplicate field 'Amount'");
  }

  /**
   * Duplicate detection is a property of the JSON parser, so it cannot be scoped to xrpl4j types the way the
   * mapper's other behaviors are. A consumer-owned type read with this mapper rejects duplicate keys as well.
   */
  @Test
  void duplicateKeysAreRejectedForConsumerTypes() {
    assertThatThrownBy(() -> objectMapper.readValue("{\"when\":null,\"when\":null}", ConsumerDateType.class))
      .isInstanceOf(JsonParseException.class)
      .hasMessageContaining("Duplicate field 'when'");
  }

  @Test
  void canonicalJsonStillDeserializes() throws JsonProcessingException {
    Payment payment = objectMapper.readValue(CANONICAL_JSON, Payment.class);

    assertThat(payment.destination()).isEqualTo(Address.of(CANONICAL_DESTINATION));
    assertThat(payment.amount()).isEqualTo(XrpCurrencyAmount.ofDrops(1000));
    assertThat(payment.unknownFields()).isEmpty();
  }
}
