package org.xrpl.xrpl4j.model.client.accounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import com.google.common.primitives.UnsignedInteger;
import com.google.common.primitives.UnsignedLong;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.xrpl.xrpl4j.model.client.common.LedgerIndex;
import org.xrpl.xrpl4j.model.jackson.ObjectMapperFactory;
import org.xrpl.xrpl4j.model.transactions.Hash256;
import org.xrpl.xrpl4j.model.transactions.Payment;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;

/**
 * Unit tests for {@link AccountTransactionsTransaction}.
 */
class AccountTransactionsTransactionTest {

  private static final String HASH = "E939C30F233E3E6B0A9F829BDDA258CB9DA38D11C0F66C7D60E38B9D9FA987B8";

  private final ObjectMapper objectMapper = ObjectMapperFactory.create();

  @Test
  void testCloseTimeHuman() {
    AccountTransactionsTransaction<Payment> payment = AccountTransactionsTransaction.<Payment>builder()
      .transaction(mock(Payment.class))
      .hash(Hash256.of("E939C30F233E3E6B0A9F829BDDA258CB9DA38D11C0F66C7D60E38B9D9FA987B8"))
      .closeDate(UnsignedLong.valueOf(666212460))
      .ledgerIndex(LedgerIndex.of(UnsignedInteger.ONE))
      .build();

    assertThat(payment.closeDateHuman()).hasValue(
      ZonedDateTime.of(LocalDateTime.of(2021, 2, 9, 19, 1, 0), ZoneOffset.UTC)
    );
  }

  @Test
  void deserializeJson() throws JsonProcessingException {
    AccountTransactionsTransaction<?> transaction = objectMapper.readValue(
      paymentJson("\"hash\": \"" + HASH + "\",", "\"ledger_index\": 57112015,"),
      AccountTransactionsTransaction.class
    );

    assertThat(transaction.hash()).isEqualTo(Hash256.of(HASH));
    assertThat(transaction.ledgerIndex()).isEqualTo(LedgerIndex.of(UnsignedInteger.valueOf(57112015)));
    assertThat(transaction.closeDate()).isEmpty();
    assertThat(transaction.transaction()).isInstanceOf(Payment.class);
    assertThat(transaction.transaction().unknownFields()).isEmpty();
  }

  @Test
  void deserializeJsonWithMissingHash() {
    assertThatThrownBy(() -> objectMapper.readValue(
      paymentJson("", "\"ledger_index\": 57112015,"), AccountTransactionsTransaction.class
    ))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("Missing required field 'hash'.");
  }

  @Test
  void deserializeJsonWithNullHash() {
    assertThatThrownBy(() -> objectMapper.readValue(
      paymentJson("\"hash\": null,", "\"ledger_index\": 57112015,"), AccountTransactionsTransaction.class
    ))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("Missing required field 'hash'.");
  }

  @Test
  void deserializeJsonWithMissingLedgerIndex() {
    assertThatThrownBy(() -> objectMapper.readValue(
      paymentJson("\"hash\": \"" + HASH + "\",", ""), AccountTransactionsTransaction.class
    ))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("Missing required field 'ledger_index'.");
  }

  @Test
  void deserializeJsonWithNumericStringLedgerIndex() throws JsonProcessingException {
    AccountTransactionsTransaction<?> transaction = objectMapper.readValue(
      paymentJson("\"hash\": \"" + HASH + "\",", "\"ledger_index\": \"57112015\","),
      AccountTransactionsTransaction.class
    );

    assertThat(transaction.ledgerIndex()).isEqualTo(LedgerIndex.of(UnsignedInteger.valueOf(57112015)));
  }

  @ParameterizedTest
  @ValueSource(strings = {"\"validated\"", "-1", "4294967296", "1.5", "true", "{}", "\"\""})
  void deserializeJsonWithInvalidLedgerIndex(final String ledgerIndex) {
    assertThatThrownBy(() -> objectMapper.readValue(
      paymentJson("\"hash\": \"" + HASH + "\",", "\"ledger_index\": " + ledgerIndex + ","),
      AccountTransactionsTransaction.class
    ))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("Field 'ledger_index' must be an unsigned 32-bit integer");
  }

  @Test
  void deserializeJsonWithMissingTransactionType() {
    String json = "{\"hash\": \"" + HASH + "\", \"ledger_index\": 57112015, " +
      "\"Account\": \"rPT1Sjq2YGrBMTttX4GZHjKu9dyfzbpAYe\"}";

    assertThatThrownBy(() -> objectMapper.readValue(json, AccountTransactionsTransaction.class))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("Missing required field 'TransactionType'.");
  }

  /**
   * Builds the JSON for an otherwise valid Payment {@link AccountTransactionsTransaction}.
   *
   * @param hashField        The JSON for the {@code hash} field including a trailing comma, or an empty string to omit
   *                         it.
   * @param ledgerIndexField The JSON for the {@code ledger_index} field including a trailing comma, or an empty string
   *                         to omit it.
   *
   * @return A JSON {@link String}.
   */
  private static String paymentJson(final String hashField, final String ledgerIndexField) {
    return "{" +
      "\"Account\": \"rPT1Sjq2YGrBMTttX4GZHjKu9dyfzbpAYe\"," +
      "\"Amount\": \"1000000000\"," +
      "\"Destination\": \"r3ubyDp4gPGKH5bJx9KMmzpTSTW7EtRixS\"," +
      "\"Fee\": \"12\"," +
      "\"Flags\": 2147483648," +
      "\"Sequence\": 2062126," +
      "\"SigningPubKey\": \"02356E89059A75438887F9FEE2056A2890DB82A68353BE9C0C0C8F89C0018B37FC\"," +
      hashField +
      ledgerIndexField +
      "\"TransactionType\": \"Payment\"" +
      "}";
  }
}
