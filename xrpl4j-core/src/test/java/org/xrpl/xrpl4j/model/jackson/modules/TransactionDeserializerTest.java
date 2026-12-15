package org.xrpl.xrpl4j.model.jackson.modules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import org.junit.jupiter.api.Test;
import org.xrpl.xrpl4j.model.jackson.ObjectMapperFactory;
import org.xrpl.xrpl4j.model.transactions.Payment;
import org.xrpl.xrpl4j.model.transactions.Transaction;

/**
 * Unit tests for {@link TransactionDeserializer}.
 */
class TransactionDeserializerTest {

  private static final String PAYMENT_FIELDS =
    "\"Account\": \"rPT1Sjq2YGrBMTttX4GZHjKu9dyfzbpAYe\"," +
      "\"Amount\": \"1000000000\"," +
      "\"Destination\": \"r3ubyDp4gPGKH5bJx9KMmzpTSTW7EtRixS\"," +
      "\"Fee\": \"12\"," +
      "\"Sequence\": 2062126," +
      "\"SigningPubKey\": \"02356E89059A75438887F9FEE2056A2890DB82A68353BE9C0C0C8F89C0018B37FC\"";

  private final ObjectMapper objectMapper = ObjectMapperFactory.create();

  @Test
  void deserializeWithTransactionType() throws JsonProcessingException {
    Transaction transaction = objectMapper.readValue(
      "{" + PAYMENT_FIELDS + ", \"TransactionType\": \"Payment\"}", Transaction.class
    );

    assertThat(transaction).isInstanceOf(Payment.class);
  }

  @Test
  void deserializeWithMissingTransactionType() {
    assertThatThrownBy(() -> objectMapper.readValue("{" + PAYMENT_FIELDS + "}", Transaction.class))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("Missing required field 'TransactionType'.");
  }

  @Test
  void deserializeWithNullTransactionType() {
    assertThatThrownBy(() -> objectMapper.readValue(
      "{" + PAYMENT_FIELDS + ", \"TransactionType\": null}", Transaction.class
    ))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("Missing required field 'TransactionType'.");
  }
}
