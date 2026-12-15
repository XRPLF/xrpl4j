package org.xrpl.xrpl4j.model.client.transactions;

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

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.AssertionsForClassTypes.assertThat;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import com.google.common.primitives.UnsignedInteger;
import com.google.common.primitives.UnsignedLong;
import org.json.JSONException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.xrpl.xrpl4j.crypto.keys.PublicKey;
import org.xrpl.xrpl4j.crypto.signing.Signature;
import org.xrpl.xrpl4j.model.AbstractJsonTest;
import org.xrpl.xrpl4j.model.client.common.LedgerIndex;
import org.xrpl.xrpl4j.model.flags.PaymentFlags;
import org.xrpl.xrpl4j.model.flags.TransactionFlags;
import org.xrpl.xrpl4j.model.transactions.Address;
import org.xrpl.xrpl4j.model.transactions.Hash256;
import org.xrpl.xrpl4j.model.transactions.Payment;
import org.xrpl.xrpl4j.model.transactions.TransactionMetadata;
import org.xrpl.xrpl4j.model.transactions.TransactionResultCodes;
import org.xrpl.xrpl4j.model.transactions.XrpCurrencyAmount;
import org.xrpl.xrpl4j.model.transactions.metadata.ImmutableMetaAccountRootObject;
import org.xrpl.xrpl4j.model.transactions.metadata.ImmutableModifiedNode;
import org.xrpl.xrpl4j.model.transactions.metadata.MetaAccountRootObject;
import org.xrpl.xrpl4j.model.transactions.metadata.MetaLedgerEntryType;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;

public class TransactionResultJsonTests extends AbstractJsonTest {

  private static final String HASH_FIELD =
    "\"hash\": \"E939C30F233E3E6B0A9F829BDDA258CB9DA38D11C0F66C7D60E38B9D9FA987B8\",";

  @Test
  public void testPaymentTransactionResultJson() throws JsonProcessingException, JSONException {
    XrpCurrencyAmount amount = XrpCurrencyAmount.of(UnsignedLong.valueOf(1000000000));
    TransactionResult<Payment> paymentResult = TransactionResult.<Payment>builder()
      .transaction(Payment.builder()
        .account(Address.of("rPT1Sjq2YGrBMTttX4GZHjKu9dyfzbpAYe"))
        .amount(amount)
        .destination(Address.of("r3ubyDp4gPGKH5bJx9KMmzpTSTW7EtRixS"))
        .fee(XrpCurrencyAmount.of(UnsignedLong.valueOf(12)))
        .flags(PaymentFlags.of(TransactionFlags.FULLY_CANONICAL_SIG.getValue()))
        .lastLedgerSequence(UnsignedInteger.valueOf(13010048))
        .sequence(UnsignedInteger.valueOf(2062126))
        .signingPublicKey(
          PublicKey.fromBase16EncodedPublicKey("02356E89059A75438887F9FEE2056A2890DB82A68353BE9C0C0C8F89C0018B37FC")
        )
        .transactionSignature(Signature.fromBase16(
          "3045022100AA15E1F82455712B7D3CE138F6B913238CFBFF56DCB3E2DE39624EE4C6" +
            "39F190022003A04CE739D93DF23BB7F646E274191F550AC73975737FA5436BCF8FEF29E4DD"
        ))
        .build())
      .hash(Hash256.of("E939C30F233E3E6B0A9F829BDDA258CB9DA38D11C0F66C7D60E38B9D9FA987B8"))
      .closeDate(UnsignedLong.valueOf(666212460))
      .metadata(TransactionMetadata.builder()
        .transactionResult(TransactionResultCodes.TES_SUCCESS)
        .transactionIndex(UnsignedInteger.MAX_VALUE)
        .deliveredAmount(amount)
        .build()
      )
      .build();

    assertThat(paymentResult.closeDateHuman()).hasValue(
      ZonedDateTime.of(LocalDateTime.of(2021, 2, 9, 19, 1, 0), ZoneOffset.UTC)
    );

    String json = "{\n" +
      "                    \"Account\": \"rPT1Sjq2YGrBMTttX4GZHjKu9dyfzbpAYe\",\n" +
      "                    \"Amount\": \"1000000000\",\n" +
      "                    \"date\": 666212460,\n" +
      "                    \"Destination\": \"r3ubyDp4gPGKH5bJx9KMmzpTSTW7EtRixS\",\n" +
      "                    \"Fee\": \"12\",\n" +
      "                    \"Flags\": 2147483648,\n" +
      "                    \"LastLedgerSequence\": 13010048,\n" +
      "                    \"Sequence\": 2062126,\n" +
      "                    \"SigningPubKey\": \"02356E89059A75438887F9FEE2056A2890DB82A68353BE9C0C0C8F89C001" +
      "8B37FC\",\n" +
      "                    \"TransactionType\": \"Payment\",\n" +
      "                    \"TxnSignature\": \"3045022100AA15E1F82455712B7D3CE138F6B913238CFBFF56DCB3E2DE3962" +
      "4EE4C639F190022003A04CE739D93DF23BB7F646E274191F550AC73975737FA5436BCF8FEF29E4DD\",\n" +
      "                    \"validated\": false,\n" +
      "                    \"hash\": \"E939C30F233E3E6B0A9F829BDDA258CB9DA38D11C0F66C7D60E38B9D9FA987B8\",\n" +
      "                    \"meta\": {" +
      "                        \"TransactionIndex\": 4294967295,\n" +
      "                        \"TransactionResult\": \"tesSUCCESS\",\n" +
      "                        \"delivered_amount\": \"1000000000\"\n" +
      "                     }\n" +
      "                }";

    assertCanSerializeAndDeserialize(paymentResult, json);
  }

  @Test
  public void testPaymentTransactionResultWithoutCloseDateJson() throws JsonProcessingException, JSONException {
    XrpCurrencyAmount amount = XrpCurrencyAmount.of(UnsignedLong.valueOf(1000000000));
    TransactionResult<Payment> paymentResult = TransactionResult.<Payment>builder()
      .transaction(Payment.builder()
        .account(Address.of("rPT1Sjq2YGrBMTttX4GZHjKu9dyfzbpAYe"))
        .amount(amount)
        .destination(Address.of("r3ubyDp4gPGKH5bJx9KMmzpTSTW7EtRixS"))
        .fee(XrpCurrencyAmount.of(UnsignedLong.valueOf(12)))
        .flags(PaymentFlags.of(TransactionFlags.FULLY_CANONICAL_SIG.getValue()))
        .lastLedgerSequence(UnsignedInteger.valueOf(13010048))
        .sequence(UnsignedInteger.valueOf(2062126))
        .signingPublicKey(
          PublicKey.fromBase16EncodedPublicKey("02356E89059A75438887F9FEE2056A2890DB82A68353BE9C0C0C8F89C0018B37FC")
        )
        .transactionSignature(Signature.fromBase16(
          "3045022100AA15E1F82455712B7D3CE138F6B913238CFBFF56DCB3E2DE39624EE4C6" +
            "39F190022003A04CE739D93DF23BB7F646E274191F550AC73975737FA5436BCF8FEF29E4DD"
        ))
        .build())
      .hash(Hash256.of("E939C30F233E3E6B0A9F829BDDA258CB9DA38D11C0F66C7D60E38B9D9FA987B8"))
      .metadata(TransactionMetadata.builder()
        .transactionResult(TransactionResultCodes.TES_SUCCESS)
        .transactionIndex(UnsignedInteger.MAX_VALUE)
        .deliveredAmount(amount)
        .build()
      )
      .build();

    String json = "{\n" +
      "                    \"Account\": \"rPT1Sjq2YGrBMTttX4GZHjKu9dyfzbpAYe\",\n" +
      "                    \"Amount\": \"1000000000\",\n" +
      "                    \"Destination\": \"r3ubyDp4gPGKH5bJx9KMmzpTSTW7EtRixS\",\n" +
      "                    \"Fee\": \"12\",\n" +
      "                    \"Flags\": 2147483648,\n" +
      "                    \"LastLedgerSequence\": 13010048,\n" +
      "                    \"Sequence\": 2062126,\n" +
      "                    \"SigningPubKey\": \"02356E89059A75438887F9FEE2056A2890DB82A68353BE9C0C0C8F89C001" +
      "8B37FC\",\n" +
      "                    \"TransactionType\": \"Payment\",\n" +
      "                    \"TxnSignature\": \"3045022100AA15E1F82455712B7D3CE138F6B913238CFBFF56DCB3E2DE3962" +
      "4EE4C639F190022003A04CE739D93DF23BB7F646E274191F550AC73975737FA5436BCF8FEF29E4DD\",\n" +
      "                    \"validated\": false,\n" +
      "                    \"hash\": \"E939C30F233E3E6B0A9F829BDDA258CB9DA38D11C0F66C7D60E38B9D9FA987B8\",\n" +
      "                    \"meta\": {" +
      "                        \"TransactionIndex\": 4294967295,\n" +
      "                        \"TransactionResult\": \"tesSUCCESS\",\n" +
      "                        \"delivered_amount\": \"1000000000\"\n" +
      "                     }\n" +
      "                }";

    assertCanSerializeAndDeserialize(paymentResult, json);
  }

  @Test
  public void testPaymentTransactionResultWithMetaDataJson() throws JsonProcessingException, JSONException {
    XrpCurrencyAmount amount = XrpCurrencyAmount.of(UnsignedLong.valueOf(1000000000));
    TransactionResult<Payment> paymentResult = TransactionResult.<Payment>builder()
      .transaction(Payment.builder()
        .account(Address.of("rPT1Sjq2YGrBMTttX4GZHjKu9dyfzbpAYe"))
        .amount(amount)
        .destination(Address.of("r3ubyDp4gPGKH5bJx9KMmzpTSTW7EtRixS"))
        .fee(XrpCurrencyAmount.of(UnsignedLong.valueOf(12)))
        .flags(PaymentFlags.of(TransactionFlags.FULLY_CANONICAL_SIG.getValue()))
        .lastLedgerSequence(UnsignedInteger.valueOf(13010048))
        .sequence(UnsignedInteger.valueOf(2062126))
        .signingPublicKey(
          PublicKey.fromBase16EncodedPublicKey("02356E89059A75438887F9FEE2056A2890DB82A68353BE9C0C0C8F89C0018B37FC")
        )
        .transactionSignature(Signature.fromBase16(
          "3045022100AA15E1F82455712B7D3CE138F6B913238CFBFF56DCB3E2DE39624EE4C6" +
            "39F190022003A04CE739D93DF23BB7F646E274191F550AC73975737FA5436BCF8FEF29E4DD"
        ))
        .build())
      .hash(Hash256.of("E939C30F233E3E6B0A9F829BDDA258CB9DA38D11C0F66C7D60E38B9D9FA987B8"))
      .metadata(TransactionMetadata.builder()
        .transactionResult("tesSUCCESS")
        .transactionIndex(UnsignedInteger.MAX_VALUE)
        .deliveredAmount(amount)
        .build()
      )
      .build();

    String json = "{\n" +
      "                    \"Account\": \"rPT1Sjq2YGrBMTttX4GZHjKu9dyfzbpAYe\",\n" +
      "                    \"Amount\": \"1000000000\",\n" +
      "                    \"Destination\": \"r3ubyDp4gPGKH5bJx9KMmzpTSTW7EtRixS\",\n" +
      "                    \"Fee\": \"12\",\n" +
      "                    \"Flags\": 2147483648,\n" +
      "                    \"LastLedgerSequence\": 13010048,\n" +
      "                    \"Sequence\": 2062126,\n" +
      "                    \"SigningPubKey\": \"02356E89059A75438887F9FEE2056A2890DB82A68353BE9C0C0C8F89C001" +
      "8B37FC\",\n" +
      "                    \"TransactionType\": \"Payment\",\n" +
      "                    \"TxnSignature\": \"3045022100AA15E1F82455712B7D3CE138F6B913238CFBFF56DCB3E2DE3962" +
      "4EE4C639F190022003A04CE739D93DF23BB7F646E274191F550AC73975737FA5436BCF8FEF29E4DD\",\n" +
      "                    \"validated\": false,\n" +
      "                    \"hash\": \"E939C30F233E3E6B0A9F829BDDA258CB9DA38D11C0F66C7D60E38B9D9FA987B8\",\n" +
      "                    \"metaData\": {" +
      "                        \"TransactionIndex\": 4294967295,\n" +
      "                        \"TransactionResult\": \"tesSUCCESS\",\n" +
      "                        \"delivered_amount\": \"1000000000\"\n" +
      "                     }\n" +
      "                }";

    assertCanDeserialize(json, paymentResult);
  }

  @Test
  public void testRoundTripTransactionResultWithAffectedNodes() throws JsonProcessingException {
    XrpCurrencyAmount amount = XrpCurrencyAmount.of(UnsignedLong.valueOf(1000000000));
    TransactionResult<Payment> paymentResult = TransactionResult.<Payment>builder()
      .transaction(Payment.builder()
        .account(Address.of("rPT1Sjq2YGrBMTttX4GZHjKu9dyfzbpAYe"))
        .amount(amount)
        .destination(Address.of("r3ubyDp4gPGKH5bJx9KMmzpTSTW7EtRixS"))
        .fee(XrpCurrencyAmount.of(UnsignedLong.valueOf(12)))
        .sequence(UnsignedInteger.valueOf(2062126))
        .signingPublicKey(
          PublicKey.fromBase16EncodedPublicKey("02356E89059A75438887F9FEE2056A2890DB82A68353BE9C0C0C8F89C0018B37FC")
        )
        .build())
      .hash(Hash256.of("E939C30F233E3E6B0A9F829BDDA258CB9DA38D11C0F66C7D60E38B9D9FA987B8"))
      .metadata(TransactionMetadata.builder()
        .transactionResult("tesSUCCESS")
        .transactionIndex(UnsignedInteger.ONE)
        .deliveredAmount(amount)
        .addAffectedNodes(
          ImmutableModifiedNode.<MetaAccountRootObject>builder()
            .ledgerEntryType(MetaLedgerEntryType.ACCOUNT_ROOT)
            .ledgerIndex(Hash256.of("D6C4EE995A40D6A22172016806CE813DE1578B11158B4EAA5115C563B4DC4B29"))
            .finalFields(
              ImmutableMetaAccountRootObject.builder()
                .account(Address.of("rPT1Sjq2YGrBMTttX4GZHjKu9dyfzbpAYe"))
                .balance(XrpCurrencyAmount.of(UnsignedLong.valueOf(999)))
                .sequence(UnsignedInteger.valueOf(2062127))
                .build()
            )
            .previousFields(
              ImmutableMetaAccountRootObject.builder()
                .balance(XrpCurrencyAmount.of(UnsignedLong.valueOf(1000000999)))
                .sequence(UnsignedInteger.valueOf(2062126))
                .build()
            )
            .build()
        )
        .build()
      )
      .build();

    String serialized = objectMapper.writeValueAsString(paymentResult);
    TransactionResult<Payment> deserialized = objectMapper.readValue(
      serialized,
      objectMapper.getTypeFactory().constructParametricType(TransactionResult.class, Payment.class)
    );
    assertThat(deserialized).isEqualTo(paymentResult);
  }

  @Test
  public void testTransactionResultJsonWithMissingHash() {
    assertThatThrownBy(() -> objectMapper.readValue(
      paymentResultJsonWithoutHash(""),
      objectMapper.getTypeFactory().constructParametricType(TransactionResult.class, Payment.class)
    ))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("Missing required field 'hash'.");
  }

  @Test
  public void testTransactionResultJsonWithNullHash() {
    assertThatThrownBy(() -> objectMapper.readValue(
      paymentResultJsonWithoutHash("\"hash\": null,"),
      objectMapper.getTypeFactory().constructParametricType(TransactionResult.class, Payment.class)
    ))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("Missing required field 'hash'.");
  }

  @ParameterizedTest
  @ValueSource(strings = {"\"validated\"", "-1", "4294967296", "1.5", "true"})
  public void testTransactionResultJsonWithInvalidLedgerIndex(final String ledgerIndex) {
    assertThatThrownBy(() -> objectMapper.readValue(
      paymentResultJsonWithoutHash(HASH_FIELD + "\"ledger_index\": " + ledgerIndex + ","),
      objectMapper.getTypeFactory().constructParametricType(TransactionResult.class, Payment.class)
    ))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("Field 'ledger_index' must be an unsigned 32-bit integer");
  }

  @Test
  public void testTransactionResultJsonWithNumericStringLedgerIndex() throws JsonProcessingException {
    TransactionResult<Payment> result = objectMapper.readValue(
      paymentResultJsonWithoutHash(HASH_FIELD + "\"ledger_index\": \"57112015\","),
      objectMapper.getTypeFactory().constructParametricType(TransactionResult.class, Payment.class)
    );

    assertThat(result.ledgerIndex()).hasValue(LedgerIndex.of(UnsignedInteger.valueOf(57112015)));
  }

  @Test
  public void testTransactionResultJsonWithNullLedgerIndex() throws JsonProcessingException {
    TransactionResult<Payment> result = objectMapper.readValue(
      paymentResultJsonWithoutHash(HASH_FIELD + "\"ledger_index\": null,"),
      objectMapper.getTypeFactory().constructParametricType(TransactionResult.class, Payment.class)
    );

    assertThat(result.ledgerIndex()).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {"", ", \"TransactionType\": null"})
  public void testTransactionResultJsonWithMissingOrNullTransactionType(final String transactionTypeField) {
    String json = "{" + HASH_FIELD + "\"Account\": \"rPT1Sjq2YGrBMTttX4GZHjKu9dyfzbpAYe\"" + transactionTypeField + "}";

    assertThatThrownBy(() -> objectMapper.readValue(
      json, objectMapper.getTypeFactory().constructParametricType(TransactionResult.class, Payment.class)
    ))
      .isInstanceOf(MismatchedInputException.class)
      .hasMessageContaining("Missing required field 'TransactionType'.");
  }

  /**
   * Builds the JSON for an otherwise valid Payment {@link TransactionResult}.
   *
   * @param extraFields The JSON for the {@code hash} field (and any other result-level fields), each including a
   *                    trailing comma, or an empty string to omit them.
   *
   * @return A JSON {@link String}.
   */
  private static String paymentResultJsonWithoutHash(final String extraFields) {
    return "{" +
      "\"Account\": \"rPT1Sjq2YGrBMTttX4GZHjKu9dyfzbpAYe\"," +
      "\"Amount\": \"1000000000\"," +
      "\"Destination\": \"r3ubyDp4gPGKH5bJx9KMmzpTSTW7EtRixS\"," +
      "\"Fee\": \"12\"," +
      "\"Flags\": 2147483648," +
      "\"Sequence\": 2062126," +
      "\"SigningPubKey\": \"02356E89059A75438887F9FEE2056A2890DB82A68353BE9C0C0C8F89C0018B37FC\"," +
      extraFields +
      "\"TransactionType\": \"Payment\"" +
      "}";
  }

  /**
   * Builds a {@link TransactionResult} JSON document whose transaction fields are followed by the supplied members.
   *
   * @param metadataFields Comma-separated JSON members to append, written in the order given.
   *
   * @return A JSON {@link String}.
   */
  private static String paymentResultJson(String metadataFields) {
    return "{" +
      "\"Account\":\"rPT1Sjq2YGrBMTttX4GZHjKu9dyfzbpAYe\"," +
      "\"Amount\":\"1000000000\"," +
      "\"Destination\":\"r3ubyDp4gPGKH5bJx9KMmzpTSTW7EtRixS\"," +
      "\"Fee\":\"12\"," +
      "\"Sequence\":2062126," +
      "\"SigningPubKey\":\"02356E89059A75438887F9FEE2056A2890DB82A68353BE9C0C0C8F89C0018B37FC\"," +
      "\"TransactionType\":\"Payment\"," +
      "\"hash\":\"E939C30F233E3E6B0A9F829BDDA258CB9DA38D11C0F66C7D60E38B9D9FA987B8\"," +
      metadataFields + "}";
  }

  // The following tests pin the behavior documented on TransactionResult#metadata(): both `meta` and `metaData` are
  // accepted, `meta` takes precedence regardless of key order when both are present, and `meta` is what is written.

  private static final String META_SUCCESS =
    "\"meta\":{\"TransactionIndex\":1,\"TransactionResult\":\"tesSUCCESS\"}";
  private static final String META_DATA_FAILURE =
    "\"metaData\":{\"TransactionIndex\":2,\"TransactionResult\":\"tecNO_DST\"}";

  @Test
  public void metaTakesPrecedenceWhenItFollowsMetaData() throws JsonProcessingException {
    TransactionResult<Payment> result = objectMapper.readValue(
      paymentResultJson(META_DATA_FAILURE + "," + META_SUCCESS),
      objectMapper.getTypeFactory().constructParametricType(TransactionResult.class, Payment.class)
    );

    assertThat(result.metadata()).isPresent();
    assertThat(result.metadata().get().transactionResult()).isEqualTo(TransactionResultCodes.TES_SUCCESS);
    assertThat(result.metadata().get().transactionIndex()).isEqualTo(UnsignedInteger.ONE);
    assertThat(result.transaction().unknownFields().isEmpty()).isTrue();
  }

  @Test
  public void metaTakesPrecedenceWhenItPrecedesMetaData() throws JsonProcessingException {
    TransactionResult<Payment> result = objectMapper.readValue(
      paymentResultJson(META_SUCCESS + "," + META_DATA_FAILURE),
      objectMapper.getTypeFactory().constructParametricType(TransactionResult.class, Payment.class)
    );

    assertThat(result.metadata()).isPresent();
    assertThat(result.metadata().get().transactionResult()).isEqualTo(TransactionResultCodes.TES_SUCCESS);
    assertThat(result.metadata().get().transactionIndex()).isEqualTo(UnsignedInteger.ONE);
    assertThat(result.transaction().unknownFields().isEmpty()).isTrue();
  }

  @Test
  public void metaDataOnlyIsAcceptedAndSerializesAsMeta() throws JsonProcessingException {
    TransactionResult<Payment> result = objectMapper.readValue(
      paymentResultJson(META_DATA_FAILURE),
      objectMapper.getTypeFactory().constructParametricType(TransactionResult.class, Payment.class)
    );

    assertThat(result.metadata()).isPresent();
    assertThat(result.metadata().get().transactionResult()).isEqualTo(TransactionResultCodes.TEC_NO_DST);

    JsonNode reserialized = objectMapper.readTree(objectMapper.writeValueAsString(result));
    assertThat(reserialized.has("meta")).isTrue();
    assertThat(reserialized.has("metaData")).isFalse();
  }
}
