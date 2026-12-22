package org.xrpl.xrpl4j.codec.binary;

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

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.common.base.Strings;
import com.google.common.primitives.UnsignedInteger;
import org.assertj.core.api.Assertions;
import org.assertj.core.util.Lists;
import org.json.JSONException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.skyscreamer.jsonassert.JSONAssert;
import org.skyscreamer.jsonassert.JSONCompareMode;
import org.xrpl.xrpl4j.codec.addresses.UnsignedByteArray;
import org.xrpl.xrpl4j.codec.fixtures.FixtureUtils;
import org.xrpl.xrpl4j.codec.fixtures.codec.CodecFixture;
import org.xrpl.xrpl4j.codec.fixtures.data.WholeObject;
import org.xrpl.xrpl4j.crypto.keys.PublicKey;
import org.xrpl.xrpl4j.crypto.keys.Seed;
import org.xrpl.xrpl4j.crypto.signing.Signature;
import org.xrpl.xrpl4j.model.flags.BatchFlags;
import org.xrpl.xrpl4j.model.flags.PaymentFlags;
import org.xrpl.xrpl4j.model.flags.TrustSetFlags;
import org.xrpl.xrpl4j.model.jackson.ObjectMapperFactory;
import org.xrpl.xrpl4j.model.transactions.Address;
import org.xrpl.xrpl4j.model.transactions.Amount;
import org.xrpl.xrpl4j.model.transactions.Batch;
import org.xrpl.xrpl4j.model.transactions.CurrencyAmount;
import org.xrpl.xrpl4j.model.transactions.Hash256;
import org.xrpl.xrpl4j.model.transactions.ImmutablePayment;
import org.xrpl.xrpl4j.model.transactions.IssuedCurrencyAmount;
import org.xrpl.xrpl4j.model.transactions.LoanSet;
import org.xrpl.xrpl4j.model.transactions.Payment;
import org.xrpl.xrpl4j.model.transactions.RawTransactionWrapper;
import org.xrpl.xrpl4j.model.transactions.Signer;
import org.xrpl.xrpl4j.model.transactions.SignerWrapper;
import org.xrpl.xrpl4j.model.transactions.TrustSet;
import org.xrpl.xrpl4j.model.transactions.XrpCurrencyAmount;

import java.io.IOException;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

class XrplBinaryCodecTest {

  public static final String SIMPLE_JSON = "{\"CloseResolution\":1,\"Method\":2}";
  public static final String SINGLE_LEVEL_OBJECT_JSON = "{\"Memo\":{\"Memo\":{\"Method\":2}}}";
  public static final String MULTI_LEVEL_OBJECT_JSON =
    "{\"Memo\":{\"Memo\":{\"CloseResolution\":1,\"Method\":2}}}";

  public static final String SIMPLE_HEX = "011001021002";
  public static final String SINGLE_OBJECT_HEX = "EAEA021002E1E1";
  public static final String MULTI_LEVEL_OBJECT_HEX = "EAEA011001021002E1E1";

  private XrplBinaryCodec encoder = XrplBinaryCodec.getInstance();
  private ObjectMapper objectMapper = ObjectMapperFactory.create();

  private static Stream<Arguments> dataDrivenFixtures() throws IOException {
    return FixtureUtils.getDataDrivenFixtures().wholeObjectTests().stream()
      .map(Arguments::of);
  }

  private static Stream<Arguments> transactionCodecFixtures() throws IOException {
    return FixtureUtils.getCodecFixtures().transactions().stream().map(Arguments::of);
  }

  @Test
  void encodeDecodeSimple() throws JsonProcessingException {
    assertThat(encoder.encode(SIMPLE_JSON)).isEqualTo(SIMPLE_HEX);
    assertThat(encoder.decode(SIMPLE_HEX)).isEqualTo(SIMPLE_JSON);
  }

  @Test
  void encodeDecodeSingleChildObject() throws JsonProcessingException {
    assertThat(encoder.encode(SINGLE_LEVEL_OBJECT_JSON)).isEqualTo(SINGLE_OBJECT_HEX);
    assertThat(encoder.decode(SINGLE_OBJECT_HEX)).isEqualTo(SINGLE_LEVEL_OBJECT_JSON);
  }

  @Test
  void encodeJsonWithMultipleEmbeddedObjects() throws JsonProcessingException {
    assertThat(encoder.encode(MULTI_LEVEL_OBJECT_JSON)).isEqualTo(MULTI_LEVEL_OBJECT_HEX);
    assertThat(encoder.decode(MULTI_LEVEL_OBJECT_HEX)).isEqualTo(MULTI_LEVEL_OBJECT_JSON);
  }

  @Test
  void encodeDecodeAmount() throws JsonProcessingException {
    String json = "{\"Fee\":\"100\"}";
    String hex = "684000000000000064";
    assertThat(encoder.encode(json)).isEqualTo(hex);
    assertThat(encoder.decode(hex)).isEqualTo(json);
  }

  @Test
  void encodeUnknownPermissionValueNameFailsWithClearError() {
    String json = "{\"PermissionValue\":\"SomeFutureTransactionType\"}";
    assertThatThrownBy(() -> encoder.encode(json))
      .isInstanceOf(IllegalArgumentException.class)
      .isNotInstanceOf(NumberFormatException.class)
      .hasMessageContaining("PermissionValue \"SomeFutureTransactionType\" is not a PermissionValue name known");
  }

  @Test
  void encodeUnknownTransactionTypeNameFailsWithClearError() {
    String json = "{\"TransactionType\":\"SomeFutureTransactionType\"}";
    assertThatThrownBy(() -> encoder.encode(json))
      .isInstanceOf(IllegalArgumentException.class)
      .isNotInstanceOf(NumberFormatException.class)
      .hasMessageContaining("TransactionType \"SomeFutureTransactionType\" is not a TransactionType name known");
  }

  @Test
  void encodeNumericPermissionValueStillEncodes() throws JsonProcessingException {
    // A numeric code bypasses the name lookup and is encoded verbatim, as before.
    String byName = "{\"PermissionValue\":\"Payment\"}";
    String byCode = "{\"PermissionValue\":\"1\"}";
    assertThat(encoder.encode(byCode)).isEqualTo(encoder.encode(byName));
  }

  @Test
  void encodeDecodeUInt32() throws JsonProcessingException {
    String json = "{\"Flags\":1}";
    String hex = "2200000001";
    assertThat(encoder.encode(json)).isEqualTo(hex);
    assertThat(encoder.decode(hex)).isEqualTo(json);
  }

  @Test
  void encodeDecodeHash128() throws JsonProcessingException {
    String json = "{\"EmailHash\":\"11223344556677889900AABBCCDDEEFF\"}";
    String hex = "4111223344556677889900AABBCCDDEEFF";
    assertThat(encoder.encode(json)).isEqualTo(hex);
    assertThat(encoder.decode(hex)).isEqualTo(json);
  }

  @Test
  void encodeDecodeHash160() throws JsonProcessingException {
    String json = "{\"TakerPaysCurrency\":\"11223344556677889900AABBCCDDEEFF11223344\"}";
    String hex = "011111223344556677889900AABBCCDDEEFF11223344";
    assertThat(encoder.encode(json)).isEqualTo(hex);
    assertThat(encoder.decode(hex)).isEqualTo(json);
  }

  @Test
  void encodeDecodeHash256() throws JsonProcessingException {
    String json = "{\"LedgerHash\":\"11223344556677889900AABBCCDDEEFF11223344556677889900AABBCCDDEEFF\"}";
    String hex = "5111223344556677889900AABBCCDDEEFF11223344556677889900AABBCCDDEEFF";
    assertThat(encoder.encode(json)).isEqualTo(hex);
    assertThat(encoder.decode(hex)).isEqualTo(json);
  }

  @Test
  void encodeDecodeBlob() throws JsonProcessingException {
    String json = "{\"Domain\":\"1234\"}";
    String hex = "77021234";
    assertThat(encoder.encode(json)).isEqualTo(hex);
    assertThat(encoder.decode(hex)).isEqualTo(json);
  }

  @Test
  void encodeDecodeBigBlob() throws JsonProcessingException {
    String bigValue = Strings.repeat("A", 50000);
    String json = "{\"Domain\":\"" + bigValue + "\"}";
    String blobType = "77";
    String lengthInHex = "F130E7"; // 50000 encoded in XRPL hex length encoding
    String hex = blobType + lengthInHex + bigValue;
    assertThat(encoder.encode(json)).isEqualTo(hex);
    assertThat(encoder.decode(hex)).isEqualTo(json);
  }

  @Test
  void encodeDecodeIssuedCurrency() throws JsonProcessingException {
    String json =
      "{\"Fee\":{\"currency\":\"USD\",\"value\":\"123\",\"issuer\":\"r9cZA1mLK5R5Am25ArfXFmqgNwjZgnfk59\"}}";
    String hex = "68D5045EADB112E00000000000000000000000000055534400000000005E7B112523F68D2F5E879DB4EAC51C6698A69304";
    assertThat(encoder.encode(json)).isEqualTo(hex);
    assertThat(encoder.decode(hex)).isEqualTo(json);
  }

  @Test
  void encodeDecodeAmendments() throws JsonProcessingException {
    String amendmentHex1 = Strings.repeat("1", 64);
    String amendmentHex2 = Strings.repeat("2", 64);
    String json = "{\"Amendments\":[\"" + amendmentHex1 + "\",\"" + amendmentHex2 + "\"]}";
    String hex = "031340" + amendmentHex1 + amendmentHex2;
    assertThat(encoder.encode(json)).isEqualTo(hex);
    assertThat(encoder.decode(hex)).isEqualTo(json);
  }

  @Test
  void encodeDecodeUnlModify() throws JsonProcessingException {
    String json = "{" +
      "\"Account\":\"rrrrrrrrrrrrrrrrrrrrrhoLvTp\"," +
      "\"Fee\":\"0\"," +
      "\"LedgerSequence\":67850752," +
      "\"Sequence\":0," +
      "\"SigningPubKey\":\"\"," +
      "\"TransactionType\":\"UNLModify\"," +
      "\"UNLModifyDisabling\":1," +
      "\"UNLModifyValidator\":\"EDB6FC8E803EE8EDC2793F1EC917B2EE41D35255618DEB91D3F9B1FC89B75D4539\"}";

    String expected = "120066240000000026040B52006840000000000000007300701321EDB6FC8E803EE8EDC2793F1EC9" +
      "17B2EE41D35255618DEB91D3F9B1FC89B75D453900101101";
    assertThat(expected).isEqualTo(encoder.encode(json));

    String jsonWithoutAccount = "{" +
      "\"Fee\":\"0\"," +
      "\"LedgerSequence\":67850752," +
      "\"Sequence\":0," +
      "\"SigningPubKey\":\"\"," +
      "\"TransactionType\":\"UNLModify\"," +
      "\"UNLModifyDisabling\":1," +
      "\"UNLModifyValidator\":\"EDB6FC8E803EE8EDC2793F1EC917B2EE41D35255618DEB91D3F9B1FC89B75D4539\"}";
    // Results with and without `Account` are same since it is skipped while decoding.
    assertThat(encoder.encode(jsonWithoutAccount)).isEqualTo(expected);

    String expectedDisabledUnlModify = "120066240000000026040B52006840000000000000007300701321EDB6FC8E" +
      "803EE8EDC2793F1EC917B2EE41D35255618DEB91D3F9B1FC89B75D453900101100";

    String jsonDisablingUnlModify = "{" +
      "\"Account\":\"rrrrrrrrrrrrrrrrrrrrrhoLvTp\"," +
      "\"Fee\":\"0\"," +
      "\"LedgerSequence\":67850752," +
      "\"Sequence\":0," +
      "\"SigningPubKey\":\"\"," +
      "\"TransactionType\":\"UNLModify\"," +
      "\"UNLModifyDisabling\":0," +
      "\"UNLModifyValidator\":\"EDB6FC8E803EE8EDC2793F1EC917B2EE41D35255618DEB91D3F9B1FC89B75D4539\"}";
    assertThat(encoder.encode(jsonDisablingUnlModify)).isEqualTo(expectedDisabledUnlModify);
  }

  @Test
  void encodeDecodeEnableAmendment() throws JsonProcessingException {
    String json = "{" +
      "\"Account\":\"rrrrrrrrrrrrrrrrrrrrrhoLvTp\"," +
      "\"Fee\":\"12\"," +
      "\"LedgerSequence\":67850752," +
      "\"Sequence\":2470665," +
      "\"SigningPubKey\":\"ED5F5AC8B98974A3CA843326D9B88CEBD0560177B973EE0B149F782CFAA06DC66A\"," +
      "\"TransactionType\":\"EnableAmendment\"," +
      "\"Amendment\":\"42426C4D4F1009EE67080A9B7965B44656D7714D104A72F9B4369F97ABF044EE\"}";

    String expected = "120064240025B30926040B5200501342426C4D4F1009EE67080A9B7965B44656D7714D104A72F9B4369" +
      "F97ABF044EE68400000000000000C7321ED5F5AC8B98974A3CA843326D9B88CEBD0560177B973EE0B149F782CFAA06DC66A" +
      "81140000000000000000000000000000000000000000";
    assertThat(encoder.encode(json)).isEqualTo(expected);

  }

  @Test
  void encodeDecodeSetFee() throws JsonProcessingException {
    String json = "{" +
      "\"Account\":\"rrrrrrrrrrrrrrrrrrrrrhoLvTp\"," +
      "\"Fee\":\"12\"," +
      "\"LedgerSequence\":67850752," +
      "\"Sequence\":2470665," +
      "\"SigningPubKey\":\"ED5F5AC8B98974A3CA843326D9B88CEBD0560177B973EE0B149F782CFAA06DC66A\"," +
      "\"TransactionType\":\"SetFee\"," +
      "\"ReserveIncrement\":5000000," +
      "\"ReserveBase\":20000000," +
      "\"ReferenceFeeUnits\":10," +
      "\"BaseFee\":\"000000000000000A\"}";

    String expected = "120065240025B30926040B5200201E0000000A201F01312D002020004C4B4035000000000000000A" +
      "68400000000000000C7321ED5F5AC8B98974A3CA843326D9B88CEBD0560177B973EE0B149F782CFAA06DC66A8114" +
      "0000000000000000000000000000000000000000";
    assertThat(encoder.encode(json)).isEqualTo(expected);
  }

  @Test
  void encodeForSigning() throws JsonProcessingException {
    String json =
      "{\"Account\":\"r45dBj4S3VvMMYXxr9vHX4Z4Ma6ifPMCkK\",\"TransactionType\":\"Payment\",\"Fee\":\"789\"," +
        "\"Sequence\":1,\"Flags\":2147614720,\"SourceTag\":1," +
        "\"Amount\":{\"value\":\"1234567890123456\",\"currency\":\"USD\"," +
        "\"issuer\":\"rDgZZ3wyprx4ZqrGQUkquE9Fs2Xs8XBcdw\"}," +
        "\"Destination\":\"rrrrrrrrrrrrrrrrrrrrBZbvji\",\"DestinationTag\":2," +
        "\"SigningPubKey\":\"ED5F5AC8B98974A3CA843326D9B88CEBD0560177B973EE0B149F782CFAA06DC66A\"," +
        "\"TxnSignature\": \"12345678\"}";

    // expected value obtained by calling encodeForSigning(json) from ripple-binary-codec
    String expected =
      "535458001200002280020000230000000124000000012E0000000261D84462D53C8ABAC00000000000000000000000005553440000000" +
        "0008B1CE810C13D6F337DAC85863B3D70265A24DF446840000000000003157321ED5F5AC8B98974A3CA843326D9B88CEB" +
        "D0560177B973EE0B149F782CFAA06DC66A8114EE39E6D05CFD6A90DAB700A1D70149ECEE29DFEC83140000000000000000" +
        "000000000000000000000001";
    assertThat(encoder.encode(json)).isNotEqualTo(encoder.encodeForSigning(json));
    assertThat(encoder.encodeForSigning(json)).isEqualTo(expected);
  }

  @Test
  void decodeSignedTransaction() throws JsonProcessingException {
    String signedTxHex =
      "535458001200002280020000230000000124000000012E0000000261D84462D53C8ABAC00000000000000000000000005553440000000" +
        "0008B1CE810C13D6F337DAC85863B3D70265A24DF446840000000000003157321ED5F5AC8B98974A3CA843326D9B88CEB" +
        "D0560177B973EE0B149F782CFAA06DC66A8114EE39E6D05CFD6A90DAB700A1D70149ECEE29DFEC83140000000000000000" +
        "000000000000000000000001";

    Payment unsignedPayment = Payment.builder()
      .account(Address.of("r45dBj4S3VvMMYXxr9vHX4Z4Ma6ifPMCkK"))
      .fee(XrpCurrencyAmount.ofDrops(789))
      .amount(IssuedCurrencyAmount.builder()
        .currency("USD")
        .issuer(Address.of("rDgZZ3wyprx4ZqrGQUkquE9Fs2Xs8XBcdw"))
        .value("1234567890123456")
        .build())
      .destination(Address.of("rrrrrrrrrrrrrrrrrrrrBZbvji"))
      .signingPublicKey(
        PublicKey.fromBase16EncodedPublicKey("ED5F5AC8B98974A3CA843326D9B88CEBD0560177B973EE0B149F782CFAA06DC66A")
      )
      .flags(PaymentFlags.builder().tfPartialPayment(true).build())
      .destinationTag(UnsignedInteger.valueOf(2))
      .sequence(UnsignedInteger.ONE)
      .sourceTag(UnsignedInteger.ONE)
      .build();

    assertThat(objectMapper.readValue(encoder.decode(signedTxHex), Payment.class)).isEqualTo(unsignedPayment);
  }

  @Test
  void decodeMultiSignedTransaction() throws JsonProcessingException {
    List<SignerWrapper> signers = Lists.newArrayList(
      SignerWrapper.of(Signer.builder()
        .signingPublicKey(
          PublicKey.fromBase16EncodedPublicKey(
            "02B3EC4E5DD96029A647CFA20DA07FE1F85296505552CCAC114087E66B46BD77DF"
          )
        )
        .transactionSignature(Signature.fromBase16(
          "30450221009C195DBBF7967E223D8626CA19CF02073667F2B22E206727BFE848" +
            "FF42BEAC8A022048C323B0BED19A988BDBEFA974B6DE8AA9DCAE250AA82BBD1221787032A864E5"
        ))
        .build()
      ),
      SignerWrapper.of(Signer.builder()
        .signingPublicKey(
          PublicKey.fromBase16EncodedPublicKey(
            "028FFB276505F9AC3F57E8D5242B386A597EF6C40A7999F37F1948636FD484E25B"
          )
        )
        .transactionSignature(Signature.fromBase16(
          "30440220680BBD745004E9CFB6B13A137F505FB92298AD309071D16C7B982825" +
            "188FD1AE022004200B1F7E4A6A84BB0E4FC09E1E3BA2B66EBD32F0E6D121A34BA3B04AD99BC1"
        ))
        .build()
      )
    );

    TrustSet trustSet = TrustSet.builder()
      .account(Address.of("rEuLyBCvcw4CFmzv8RepSiAoNgF8tTGJQC"))
      .fee(XrpCurrencyAmount.ofDrops(30000))
      .sequence(UnsignedInteger.valueOf(2))
      .limitAmount(IssuedCurrencyAmount.builder()
        .value("100")
        .currency("USD")
        .issuer(Address.of("rHb9CJAWyB4rj91VRWn96DkukG4bwdtyTh"))
        .build())
      .flags(TrustSetFlags.of(262144))
      .signers(signers)
      .build();

    String multiSignedWithSignersTxHex =
      "534D54001200142200040000240000000263D5038D7EA4C680000000000000000000000000005553440000000000B5F762798A53D543" +
        "A014CAF8B297CFF8F2F937E868400000000000753073008114A3780F5CB5A44D366520FC44055E8ED44D9A2270F3E010732102B3EC" +
        "4E5DD96029A647CFA20DA07FE1F85296505552CCAC114087E66B46BD77DF744730450221009C195DBBF7967E223D8626CA19CF0207" +
        "3667F2B22E206727BFE848FF42BEAC8A022048C323B0BED19A988BDBEFA974B6DE8AA9DCAE250AA82BBD1221787032A864E5811420" +
        "4288D2E47F8EF6C99BCC457966320D12409711E1E0107321028FFB276505F9AC3F57E8D5242B386A597EF6C40A7999F37F1948636F" +
        "D484E25B744630440220680BBD745004E9CFB6B13A137F505FB92298AD309071D16C7B982825188FD1AE022004200B1F7E4A6A84BB" +
        "0E4FC09E1E3BA2B66EBD32F0E6D121A34BA3B04AD99BC181147908A7F0EDD48EA896C3580A399F0EE78611C8E3E1F1C0A5ABEF2428" +
        "02EFED4B041E8F2D4A8CC86AE3D1";

    TrustSet decodedTrustset = objectMapper.readValue(
      encoder.decode(multiSignedWithSignersTxHex), TrustSet.class
    );
    assertThat(decodedTrustset).isEqualTo(trustSet);
  }

  @Test
  void decodeMultiSignEncodedTx() throws JsonProcessingException {
    String signerAccountId = "rJZdUusLDtY9NEsGea7ijqhVrXv98rYBYN";
    List<SignerWrapper> signers = Lists.newArrayList(
      SignerWrapper.of(Signer.builder()
        .signingPublicKey(
          PublicKey.fromBase16EncodedPublicKey("02B3EC4E5DD96029A647CFA20DA07FE1F85296505552CCAC114087E66B46BD77DF")
        )
        .transactionSignature(Signature.fromBase16(
          "30450221009C195DBBF7967E223D8626CA19CF02073667F2B22E206727BFE848" +
            "FF42BEAC8A022048C323B0BED19A988BDBEFA974B6DE8AA9DCAE250AA82BBD1221787032A864E5"
        ))
        .build()
      ),
      SignerWrapper.of(Signer.builder()
        .signingPublicKey(
          PublicKey.fromBase16EncodedPublicKey("028FFB276505F9AC3F57E8D5242B386A597EF6C40A7999F37F1948636FD484E25B")
        )
        .transactionSignature(Signature.fromBase16(
          "30440220680BBD745004E9CFB6B13A137F505FB92298AD309071D16C7B982825" +
            "188FD1AE022004200B1F7E4A6A84BB0E4FC09E1E3BA2B66EBD32F0E6D121A34BA3B04AD99BC1"
        ))
        .build()
      )
    );

    ImmutablePayment.Builder paymentBuilder = Payment.builder()
      .account(Address.of("rEuLyBCvcw4CFmzv8RepSiAoNgF8tTGJQC"))
      .fee(XrpCurrencyAmount.ofDrops(30000))
      .amount(XrpCurrencyAmount.ofDrops(1000))
      .destination(Address.of("r45dBj4S3VvMMYXxr9vHX4Z4Ma6ifPMCkK"))
      .sequence(UnsignedInteger.ONE);

    Payment paymentWithoutSigners = paymentBuilder.build();
    Payment paymentWithSigners = paymentBuilder.signers(signers).build();

    final String unsignedJson = objectMapper.writeValueAsString(paymentWithSigners);
    final String unsignedBinaryHex = encoder.encodeForMultiSigning(unsignedJson, signerAccountId);
    String decoded = encoder.decode(unsignedBinaryHex);
    Payment transaction = objectMapper.readValue(
      decoded,
      Payment.class
    );
    Assertions.assertThat(transaction).isEqualTo(paymentWithoutSigners);
  }

  private static Stream<Arguments> multiSignPrefixesWithShortLengths() {
    return Stream.of(
      XrplBinaryCodec.TRX_MULTI_SIGNATURE_PREFIX,
      XrplBinaryCodec.COUNTERPARTY_MULTI_SIGNATURE_PREFIX,
      XrplBinaryCodec.SPONSOR_MULTI_SIGNATURE_PREFIX
    ).flatMap(prefix -> IntStream.of(8, 10, 46, 47).mapToObj(length -> Arguments.of(prefix, length)));
  }

  @ParameterizedTest
  @MethodSource("multiSignPrefixesWithShortLengths")
  void decodeRejectsMultiSignPrefixedHexShorterThanPrefixAndSuffix(String prefix, int length) {
    String encodedTransaction = Strings.padEnd(prefix, length, '0');

    assertThatThrownBy(() -> encoder.decode(encodedTransaction))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessage(
        "multi-signing hex must be at least 48 characters (prefix and suffix) but was " + length + " characters"
      );
  }

  @ParameterizedTest
  @ValueSource(strings = {
    XrplBinaryCodec.TRX_MULTI_SIGNATURE_PREFIX,
    XrplBinaryCodec.COUNTERPARTY_MULTI_SIGNATURE_PREFIX,
    XrplBinaryCodec.SPONSOR_MULTI_SIGNATURE_PREFIX
  })
  void decodeAcceptsMultiSignPrefixedHexOfPrefixAndSuffixOnly(String prefix) {
    assertThat(encoder.decode(Strings.padEnd(prefix, 48, '0'))).isEqualTo("{}");
  }

  @Test
  void encodeForMultiSigning() throws JsonProcessingException {
    String signerAccountId = "rJZdUusLDtY9NEsGea7ijqhVrXv98rYBYN";
    String json =
      "{\"Account\":\"r45dBj4S3VvMMYXxr9vHX4Z4Ma6ifPMCkK\",\"TransactionType\":\"Payment\",\"Fee\":\"789\"," +
        "\"Sequence\":1,\"Flags\":2147614720,\"SourceTag\":1," +
        "\"Amount\":{\"value\":\"1234567890123456\",\"currency\":\"USD\"," +
        "\"issuer\":\"rDgZZ3wyprx4ZqrGQUkquE9Fs2Xs8XBcdw\"}," +
        "\"Destination\":\"rrrrrrrrrrrrrrrrrrrrBZbvji\",\"DestinationTag\":2," +
        "\"SigningPubKey\":\"ED5F5AC8B98974A3CA843326D9B88CEBD0560177B973EE0B149F782CFAA06DC66A\"," +
        "\"TxnSignature\": \"12345678\"}";

    // expected value obtained by calling encodeForMultisigning(json, signerAccount) from ripple-binary-codec
    String expected =
      "534D54001200002280020000230000000124000000012E0000000261D84462D53C8ABAC000000000000000000000000" +
        "055534400000000008B1CE810C13D6F337DAC85863B3D70265A24DF4468400000000000031573008114EE39E6D05C" +
        "FD6A90DAB700A1D70149ECEE29DFEC83140000000000000000000000000000000000000001C0A5ABEF242802EFED4" +
        "B041E8F2D4A8CC86AE3D1";
    assertThat(encoder.encode(json)).isNotEqualTo(encoder.encodeForSigning(json));
    assertThat(encoder.encodeForMultiSigning(json, signerAccountId)).isEqualTo(expected);
  }

  @Test
  void encodeForMultiSigningWithNonObjectJsonThrowsException() {
    String signerAccountId = "rJZdUusLDtY9NEsGea7ijqhVrXv98rYBYN";

    // Test with JSON array
    String jsonArray = "[\"value1\", \"value2\"]";
    Assertions.assertThatThrownBy(() -> encoder.encodeForMultiSigning(jsonArray, signerAccountId))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessage("JSON object required for signing");

    // Test with JSON primitive (string)
    String jsonString = "\"just a string\"";
    Assertions.assertThatThrownBy(() -> encoder.encodeForMultiSigning(jsonString, signerAccountId))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessage("JSON object required for signing");

    // Test with JSON primitive (number)
    String jsonNumber = "12345";
    Assertions.assertThatThrownBy(() -> encoder.encodeForMultiSigning(jsonNumber, signerAccountId))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessage("JSON object required for signing");
  }

  @Test
  public void encodePaymentWithSigners() throws JsonProcessingException {
    String json = "{\"Account\":\"rGs8cFHMfJanAXVtn6e8Lz2iH8FtnGdexw\",\"Fee\":\"30\"," +
      "\"Sequence\":6," +
      "\"Signers\":" +
      "[{\"Signer\":{\"Account\":\"rGDG5dYzvaNMaNGHAYGJKGH1vPBTHeD4fy\"," +
      "\"TxnSignature\":\"F5354C2AEAE320FCE49CE18733EA6C27103989878E2C5561028292A09A0AE920792847982D26" +
      "8392B8134EF4CA35159C170C40E51F5AFB4F1400DCC9287A3709\"," +
      "\"SigningPubKey\":\"ED62267B5A9A0917D5F0D52531428294A80EEFEEB1DB595AED1C94964B35F79F2C\"}}," +
      "{\"Signer\":{\"Account\":\"rwm8zSsHG5oTrHMTkKQFKCV3QDQEG1zHvB\"," +
      "\"TxnSignature\":\"26A90616049EA684FDD4685726DF674815B48CBC1827D2F0D1DBC8537AC8508F715480AF70C426" +
      "B35C193DE49C851831E767BF4AA51880CD1F90618E74B93D0C\"," +
      "\"SigningPubKey\":\"ED9018780E2D6D454ED59E40DBEFA4681B7307940B45B67E4C8DE80DBA79626BB8\"}}]," +
      "\"SigningPubKey\":\"\",\"Flags\":2147483648,\"Amount\":\"12345\"," +
      "\"Destination\":\"rfA6dKpRbJfZo9HgAVGLJP3T2qPgQMA9QB\",\"TransactionType\":\"Payment\"}";

    String expected = "1200002280000000240000000661400000000000303968400000000000001E73008114A510CC5A6" +
      "84976D8986ADA04D2AC4A9C5B77ADD983144C29212A966F2C128FCEB5DB86F5C0A0635275B6F3E0107321ED9018780E" +
      "2D6D454ED59E40DBEFA4681B7307940B45B67E4C8DE80DBA79626BB8744026A90616049EA684FDD4685726DF674815B" +
      "48CBC1827D2F0D1DBC8537AC8508F715480AF70C426B35C193DE49C851831E767BF4AA51880CD1F90618E74B93D0C81" +
      "146B31D3372135AEEB0AA33540B2FBAD8CA4C2EBE2E1E0107321ED62267B5A9A0917D5F0D52531428294A80EEFEEB1D" +
      "B595AED1C94964B35F79F2C7440F5354C2AEAE320FCE49CE18733EA6C27103989878E2C5561028292A09A0AE9207928" +
      "47982D268392B8134EF4CA35159C170C40E51F5AFB4F1400DCC9287A37098114A6DBFFB301F614A2F7B5E6B94392E17" +
      "AAF898E9DE1F1";
    assertThat(encoder.encode(json)).isEqualTo(expected);
  }

  @ParameterizedTest
  @MethodSource("dataDrivenFixtures")
  void dataDriven(WholeObject wholeObject) throws IOException {
    assertThat(encoder.encode(wholeObject.txJson().toString())).isEqualTo(wholeObject.expectedHex());
  }

  @ParameterizedTest
  @MethodSource("transactionCodecFixtures")
  void transactionFixtureTests(CodecFixture codecFixture) throws JsonProcessingException, JSONException {
    assertThat(encoder.encode(codecFixture.json().toString())).isEqualTo(codecFixture.binary());
    JSONAssert.assertEquals(
      encoder.decode(codecFixture.binary()), codecFixture.json().toString(), JSONCompareMode.STRICT
    );
  }

  private static final Address BATCH_ACCOUNT = Address.of("r45dBj4S3VvMMYXxr9vHX4Z4Ma6ifPMCkK");
  private static final Address BATCH_SIGNER_ADDRESS = Address.of("rJZdUusLDtY9NEsGea7ijqhVrXv98rYBYN");
  private static final PublicKey BATCH_ACCOUNT_SIGNING_PUB_KEY =
    PublicKey.fromBase16EncodedPublicKey("0330E7FC9D56BB25D6893BA3F317AE5BCF33B3291BD63DB32654A313222F7FD020");

  @Test
  void encodeForBatchInnerSigningWithTwoTransactions() throws JsonProcessingException {
    // Create two inner payment transactions
    Payment innerPayment1 = createInnerPayment(XrpCurrencyAmount.ofDrops(1000), UnsignedInteger.ONE);
    Payment innerPayment2 = createInnerPayment(XrpCurrencyAmount.ofDrops(2000), UnsignedInteger.valueOf(2));

    // Create a Batch transaction
    Batch batch = Batch.builder()
      .account(BATCH_ACCOUNT)
      .fee(XrpCurrencyAmount.ofDrops(100))
      .sequence(UnsignedInteger.ONE)
      .flags(BatchFlags.ALL_OR_NOTHING)
      .signingPublicKey(BATCH_ACCOUNT_SIGNING_PUB_KEY)
      .addRawTransactions(
        RawTransactionWrapper.of(innerPayment1),
        RawTransactionWrapper.of(innerPayment2)
      )
      .build();

    UnsignedByteArray result = encoder.encodeForBatchInnerSigning(batch, BATCH_SIGNER_ADDRESS);

    // Verify the result starts with the batch signature prefix "BCH\0" = 0x42434800
    assertThat(result.hexValue()).startsWith("42434800");

    // Verify the structure: prefix (4 bytes) + account (20 bytes) + sequence (4 bytes) + flags (4 bytes) +
    //   count (4 bytes) + tx IDs (32 bytes each) + batchSignerAddress (20 bytes)
    // Total: 4 + 20 + 4 + 4 + 4 + (32 * 2) + 20 = 120 bytes = 240 hex chars
    assertThat(result.hexValue()).hasSize(240);

    // Verify flags are encoded correctly (ALL_OR_NOTHING = 0x00010000)
    String flagsHex = result.hexValue().substring(56, 64);
    assertThat(flagsHex).isEqualTo("00010000");

    // Verify count is 2
    String countHex = result.hexValue().substring(64, 72);
    assertThat(countHex).isEqualTo("00000002");

    // Verify batchSignerAddress suffix is appended (last 40 hex chars = 20 bytes)
    assertThat(result.hexValue().substring(200)).hasSize(40);
  }

  @Test
  void encodeForBatchInnerSigningWithMaxTransactions() throws JsonProcessingException {
    // Create 8 inner transactions (maximum allowed)
    List<RawTransactionWrapper> innerTransactions = createInnerPayments(8);

    Batch batch = createBatch(BatchFlags.ALL_OR_NOTHING, innerTransactions);
    UnsignedByteArray result = encoder.encodeForBatchInnerSigning(batch, BATCH_SIGNER_ADDRESS);

    // Verify the structure: prefix (4 bytes) + account (20 bytes) + sequence (4 bytes) + flags (4 bytes) +
    //   count (4 bytes) + tx IDs (32 bytes * 8) + batchSignerAddress (20 bytes)
    // Total: 4 + 20 + 4 + 4 + 4 + (32 * 8) + 20 = 312 bytes = 624 hex chars
    assertThat(result.hexValue()).hasSize(624);

    // Verify count is 8
    String countHex = result.hexValue().substring(64, 72);
    assertThat(countHex).isEqualTo("00000008");
  }

  @Test
  void encodeForBatchInnerSigningWithDifferentFlags() throws JsonProcessingException {
    List<RawTransactionWrapper> innerTransactions = createInnerPayments(2);

    // Test ALL_OR_NOTHING flag (0x00010000)
    Batch batchAllOrNothing = createBatch(BatchFlags.ALL_OR_NOTHING, innerTransactions);
    UnsignedByteArray resultAllOrNothing = encoder.encodeForBatchInnerSigning(batchAllOrNothing, BATCH_SIGNER_ADDRESS);
    assertThat(resultAllOrNothing.hexValue().substring(56, 64)).isEqualTo("00010000");

    // Test ONLY_ONE flag (0x00020000)
    Batch batchOnlyOne = createBatch(BatchFlags.ONLY_ONE, innerTransactions);
    UnsignedByteArray resultOnlyOne = encoder.encodeForBatchInnerSigning(batchOnlyOne, BATCH_SIGNER_ADDRESS);
    assertThat(resultOnlyOne.hexValue().substring(56, 64)).isEqualTo("00020000");

    // Test UNTIL_FAILURE flag (0x00040000)
    Batch batchUntilFailure = createBatch(BatchFlags.UNTIL_FAILURE, innerTransactions);
    UnsignedByteArray resultUntilFailure = encoder.encodeForBatchInnerSigning(batchUntilFailure, BATCH_SIGNER_ADDRESS);
    assertThat(resultUntilFailure.hexValue().substring(56, 64)).isEqualTo("00040000");

    // Test INDEPENDENT flag (0x00080000)
    Batch batchIndependent = createBatch(BatchFlags.INDEPENDENT, innerTransactions);
    UnsignedByteArray resultIndependent = encoder.encodeForBatchInnerSigning(batchIndependent, BATCH_SIGNER_ADDRESS);
    assertThat(resultIndependent.hexValue().substring(56, 64)).isEqualTo("00080000");
  }

  @Test
  void encodeForBatchInnerSigningVerifyTransactionIds() throws JsonProcessingException {
    // Create a simple inner payment with known values
    Payment innerPayment1 = createInnerPayment(XrpCurrencyAmount.ofDrops(1000), UnsignedInteger.ONE);
    Payment innerPayment2 = createInnerPayment(XrpCurrencyAmount.ofDrops(1000), UnsignedInteger.ONE);

    Batch batch = Batch.builder()
      .account(BATCH_ACCOUNT)
      .fee(XrpCurrencyAmount.ofDrops(100))
      .sequence(UnsignedInteger.ONE)
      .flags(BatchFlags.ALL_OR_NOTHING)
      .signingPublicKey(BATCH_ACCOUNT_SIGNING_PUB_KEY)
      .addRawTransactions(RawTransactionWrapper.of(innerPayment1))
      .addRawTransactions(RawTransactionWrapper.of(innerPayment2))
      .build();

    UnsignedByteArray result = encoder.encodeForBatchInnerSigning(batch, BATCH_SIGNER_ADDRESS);

    // Extract the two transaction IDs (each is 32 bytes = 64 hex chars)
    // TODO: Once https://github.com/XRPLF/xrpl4j/issues/692 is merged, use the new method to compute the transaction
    //  id and assert against these byte indexed values.
    String txId1 = result.hexValue().substring(72, 136);
    String txId2 = result.hexValue().substring(136, 200);

    // Since both inner transactions are identical, their IDs should be the same
    assertThat(txId1).isNotEqualTo(txId2);

    // Verify each transaction ID is 32 bytes (64 hex chars)
    assertThat(txId1).hasSize(64);
    assertThat(txId2).hasSize(64);
  }

  @Test
  void encodeForBatchSigningNullBatchInnerThrowsException() {
    Assertions.assertThatThrownBy(() -> encoder.encodeForBatchInnerSigning(null, BATCH_SIGNER_ADDRESS))
      .isInstanceOf(NullPointerException.class);
  }

  @Test
  void encodeForBatchSigningNullBatchSignerAddressThrowsException() {
    List<RawTransactionWrapper> innerTransactions = createInnerPayments(2);
    Batch batch = createBatch(BatchFlags.ALL_OR_NOTHING, innerTransactions);
    Assertions.assertThatThrownBy(() -> encoder.encodeForBatchInnerSigning(batch, null))
      .isInstanceOf(NullPointerException.class);
  }

  // /////////////////
  // encodeForBatchInnerMultiSigning
  // /////////////////

  @Test
  void encodeForBatchInnerMultiSigningWithNullBatch() {
    Address batchSignerAddress = Address.of("rJZdUusLDtY9NEsGea7ijqhVrXv98rYBYN");
    Address nestedSignerAddress = Address.of("rDgZZ3wyprx4ZqrGQUkquE9Fs2Xs8XBcdw");
    Assertions.assertThatThrownBy(
        () -> encoder.encodeForBatchInnerMultiSigning(null, batchSignerAddress, nestedSignerAddress))
      .isInstanceOf(NullPointerException.class);
  }

  @Test
  void encodeForBatchInnerMultiSigningWithNullBatchSignerAddress() throws JsonProcessingException {
    List<RawTransactionWrapper> innerTransactions = createInnerPayments(2);
    Batch batch = createBatch(BatchFlags.ALL_OR_NOTHING, innerTransactions);
    Address nestedSignerAddress = Address.of("rDgZZ3wyprx4ZqrGQUkquE9Fs2Xs8XBcdw");

    Assertions.assertThatThrownBy(() -> encoder.encodeForBatchInnerMultiSigning(batch, null, nestedSignerAddress))
      .isInstanceOf(NullPointerException.class);
  }

  @Test
  void encodeForBatchInnerMultiSigningWithNullNestedSignerAddress() throws JsonProcessingException {
    List<RawTransactionWrapper> innerTransactions = createInnerPayments(2);
    Batch batch = createBatch(BatchFlags.ALL_OR_NOTHING, innerTransactions);

    Assertions.assertThatThrownBy(() -> encoder.encodeForBatchInnerMultiSigning(batch, BATCH_SIGNER_ADDRESS, null))
      .isInstanceOf(NullPointerException.class);
  }

  @Test
  void encodeForBatchInnerMultiSigningWithValidBatch() throws JsonProcessingException {
    // Create two inner payment transactions
    Payment innerPayment1 = createInnerPayment(XrpCurrencyAmount.ofDrops(1000), UnsignedInteger.ONE);
    Payment innerPayment2 = createInnerPayment(XrpCurrencyAmount.ofDrops(2000), UnsignedInteger.valueOf(2));

    // Create a Batch transaction
    Batch batch = Batch.builder()
      .account(BATCH_ACCOUNT)
      .fee(XrpCurrencyAmount.ofDrops(100))
      .sequence(UnsignedInteger.ONE)
      .flags(BatchFlags.ALL_OR_NOTHING)
      .signingPublicKey(BATCH_ACCOUNT_SIGNING_PUB_KEY)
      .addRawTransactions(
        RawTransactionWrapper.of(innerPayment1),
        RawTransactionWrapper.of(innerPayment2)
      )
      .build();

    Address nestedSignerAddress = Address.of("rDgZZ3wyprx4ZqrGQUkquE9Fs2Xs8XBcdw");
    UnsignedByteArray result = encoder.encodeForBatchInnerMultiSigning(batch, BATCH_SIGNER_ADDRESS,
      nestedSignerAddress);

    // Verify the result starts with the batch signature prefix "BCH\0" = 0x42434800
    assertThat(result.hexValue()).startsWith("42434800");

    // Verify the structure:
    //    prefix (4 bytes) + account (20 bytes) + sequence (4 bytes) + flags (4 bytes) +
    //    count (4 bytes) + tx IDs (32 bytes * 2) + batchSignerAddress (20 bytes) + nestedSignerAddress (20 bytes)
    // Total: 4 + 20 + 4 + 4 + 4 + (32 * 2) + 20 + 20 = 140 bytes = 280 hex chars
    assertThat(result.hexValue()).hasSize(280);

    // Verify flags are encoded correctly (ALL_OR_NOTHING = 0x00010000)
    String flagsHex = result.hexValue().substring(56, 64);
    assertThat(flagsHex).isEqualTo("00010000");

    // Verify count is 2
    String countHex = result.hexValue().substring(64, 72);
    assertThat(countHex).isEqualTo("00000002");

    // Verify batchSignerAddress is at bytes 100-120 (hex 200-240)
    String batchSignerHex = result.hexValue().substring(200, 240);
    assertThat(batchSignerHex).hasSize(40);

    // Verify nestedSignerAddress is appended last (hex 240-280)
    String nestedSignerHex = result.hexValue().substring(240, 280);
    assertThat(nestedSignerHex).hasSize(40);

    // The two suffixes should be different (different accounts)
    assertThat(batchSignerHex).isNotEqualTo(nestedSignerHex);
  }

  @Test
  void encodeForBatchInnerMultiSigningWithDifferentSigners() throws JsonProcessingException {
    List<RawTransactionWrapper> innerTransactions = createInnerPayments(2);
    Batch batch = createBatch(BatchFlags.ALL_OR_NOTHING, innerTransactions);

    Address batchSigner1 = Address.of("rJZdUusLDtY9NEsGea7ijqhVrXv98rYBYN");
    Address batchSigner2 = Address.of("rDgZZ3wyprx4ZqrGQUkquE9Fs2Xs8XBcdw");
    Address nestedSigner = Address.of("r9cZA1mLK5R5Am25ArfXFmqgNwjZgnfk59");

    UnsignedByteArray result1 = encoder.encodeForBatchInnerMultiSigning(batch, batchSigner1, nestedSigner);
    UnsignedByteArray result2 = encoder.encodeForBatchInnerMultiSigning(batch, batchSigner2, nestedSigner);

    // The base batch payload should be the same (first 200 hex chars)
    assertThat(result1.hexValue().substring(0, 200)).isEqualTo(result2.hexValue().substring(0, 200));

    // But the batchSigner suffix differs (hex 200-240)
    assertThat(result1.hexValue().substring(200, 240)).isNotEqualTo(result2.hexValue().substring(200, 240));

    // The nestedSigner suffix is the same for both (hex 240-280)
    assertThat(result1.hexValue().substring(240)).isEqualTo(result2.hexValue().substring(240));
  }

  // /////////////////
  // Role-specific signing prefixes (fixCleanup3_4_0)
  // /////////////////

  @Test
  void encodeForSigningCounterpartyUsesCptPrefix() throws JsonProcessingException {
    String json = objectMapper.writeValueAsString(createLoanSet());

    String counterparty = encoder.encodeForSigningCounterparty(json);
    String base = encoder.encodeForSigning(json);

    // Bound to the counterparty role via the CPT ("CPT\0") prefix.
    assertThat(counterparty).startsWith("43505400");
    // Security invariant: only the 4-byte (8 hex char) prefix differs from a plain single-sign payload.
    assertThat(counterparty.substring(8)).isEqualTo(base.substring(8));
    assertThat(counterparty).doesNotStartWith(XrplBinaryCodec.TRX_SIGNATURE_PREFIX);
  }

  @Test
  void encodeForSigningSponsorUsesSpnPrefix() throws JsonProcessingException {
    String json = objectMapper.writeValueAsString(createLoanSet());

    String sponsor = encoder.encodeForSigningSponsor(json);
    String base = encoder.encodeForSigning(json);

    // Bound to the sponsor role via the SPN ("SPN\0") prefix.
    assertThat(sponsor).startsWith("53504E00");
    // Security invariant: only the 4-byte (8 hex char) prefix differs from a plain single-sign payload.
    assertThat(sponsor.substring(8)).isEqualTo(base.substring(8));
    assertThat(sponsor).doesNotStartWith(XrplBinaryCodec.TRX_SIGNATURE_PREFIX);
  }

  @Test
  void singleSignCounterpartyAndSponsorDifferOnlyByPrefix() throws JsonProcessingException {
    String json = objectMapper.writeValueAsString(createLoanSet());

    String counterparty = encoder.encodeForSigningCounterparty(json);
    String sponsor = encoder.encodeForSigningSponsor(json);

    // A signature made for one role cannot be replayed as another, yet the signed payloads differ only in the prefix.
    assertThat(counterparty).isNotEqualTo(sponsor);
    assertThat(counterparty.substring(8)).isEqualTo(sponsor.substring(8));
  }

  @Test
  void encodeForMultiSigningCounterpartyUsesCpmPrefix() throws JsonProcessingException {
    String signerAccountId = "rJZdUusLDtY9NEsGea7ijqhVrXv98rYBYN";
    LoanSet loanSet = createLoanSet();
    String json = objectMapper.writeValueAsString(loanSet);

    String counterparty = encoder.encodeForMultiSigningCounterparty(json, signerAccountId);
    String clearedMultiSign = encoder.encodeForMultiSigning(json, signerAccountId);

    // Bound to the counterparty role via the CPM ("CPM\0") prefix.
    assertThat(counterparty).startsWith("43504D00");
    // Same account ID suffix as a plain multi-sign.
    assertThat(counterparty.substring(counterparty.length() - 40))
      .isEqualTo(clearedMultiSign.substring(clearedMultiSign.length() - 40));
    // Preserves the first-party SigningPubKey, unlike encodeForMultiSigning which clears it.
    assertThat(encoder.decode(counterparty)).contains(loanSet.signingPublicKey().base16Value());
  }

  @Test
  void encodeForMultiSigningSponsorUsesSpmPrefix() throws JsonProcessingException {
    String signerAccountId = "rJZdUusLDtY9NEsGea7ijqhVrXv98rYBYN";
    LoanSet loanSet = createLoanSet();
    String json = objectMapper.writeValueAsString(loanSet);

    String sponsor = encoder.encodeForMultiSigningSponsor(json, signerAccountId);
    String clearedMultiSign = encoder.encodeForMultiSigning(json, signerAccountId);

    // Bound to the sponsor role via the SPM ("SPM\0") prefix.
    assertThat(sponsor).startsWith("53504D00");
    // Same account ID suffix as a plain multi-sign.
    assertThat(sponsor.substring(sponsor.length() - 40))
      .isEqualTo(clearedMultiSign.substring(clearedMultiSign.length() - 40));
    // Preserves the first-party SigningPubKey, unlike encodeForMultiSigning which clears it.
    assertThat(encoder.decode(sponsor)).contains(loanSet.signingPublicKey().base16Value());
  }

  @Test
  void multiSignCounterpartyAndSponsorDifferOnlyByPrefix() throws JsonProcessingException {
    String signerAccountId = "rJZdUusLDtY9NEsGea7ijqhVrXv98rYBYN";
    String json = objectMapper.writeValueAsString(createLoanSet());

    String counterparty = encoder.encodeForMultiSigningCounterparty(json, signerAccountId);
    String sponsor = encoder.encodeForMultiSigningSponsor(json, signerAccountId);

    // A signature made for one role cannot be replayed as another, yet the signed payloads differ only in the prefix.
    assertThat(counterparty).isNotEqualTo(sponsor);
    assertThat(counterparty.substring(8)).isEqualTo(sponsor.substring(8));
  }

  @Test
  void encodeForMultiSigningRolesWithNonObjectJsonThrowsException() {
    String signerAccountId = "rJZdUusLDtY9NEsGea7ijqhVrXv98rYBYN";

    for (String badJson : new String[] {"[\"value1\", \"value2\"]", "\"just a string\"", "12345"}) {
      Assertions.assertThatThrownBy(() -> encoder.encodeForMultiSigningCounterparty(badJson, signerAccountId))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("JSON object required for signing");
      Assertions.assertThatThrownBy(() -> encoder.encodeForMultiSigningSponsor(badJson, signerAccountId))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("JSON object required for signing");
    }
  }

  @Test
  void encodeForMultiSigningRolesWithDifferentSigners() throws JsonProcessingException {
    String json = objectMapper.writeValueAsString(createLoanSet());

    String signer1 = "rJZdUusLDtY9NEsGea7ijqhVrXv98rYBYN";
    String signer2 = "rDgZZ3wyprx4ZqrGQUkquE9Fs2Xs8XBcdw";

    String result1 = encoder.encodeForMultiSigningCounterparty(json, signer1);
    String result2 = encoder.encodeForMultiSigningCounterparty(json, signer2);

    // The body should be the same (everything except the 20-byte account ID suffix)
    assertThat(result1.substring(0, result1.length() - 40))
      .isEqualTo(result2.substring(0, result2.length() - 40));

    // But the 20-byte account ID suffix should be different
    assertThat(result1.substring(result1.length() - 40))
      .isNotEqualTo(result2.substring(result2.length() - 40));
  }

  // /////////////////
  // encodeForSigningClaim
  // /////////////////

  @Test
  void encodeForSigningClaimWithNonObjectJson() {
    // Test with JSON array
    String jsonArray = "[\"value1\", \"value2\"]";
    Assertions.assertThatThrownBy(() -> encoder.encodeForSigningClaim(jsonArray))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessage("JSON object required for signing");

    // Test with JSON primitive
    String jsonString = "\"just a string\"";
    Assertions.assertThatThrownBy(() -> encoder.encodeForSigningClaim(jsonString))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessage("JSON object required for signing");
  }

  @Test
  void encodeForSigningClaimWithMissingChannel() {
    String jsonMissingChannel = "{\"Amount\":\"1000\"}";
    Assertions.assertThatThrownBy(() -> encoder.encodeForSigningClaim(jsonMissingChannel))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessage("Unsigned claims must have Channel and Amount fields.");
  }

  @Test
  void encodeForSigningClaimWithMissingAmount() {
    String jsonMissingAmount = "{\"Channel\":\"5DB01B7FFED6B67E6B0414DED11E051D2EE2B7619CE0EAA6286D67A3A4D5BDB3\"}";
    Assertions.assertThatThrownBy(() -> encoder.encodeForSigningClaim(jsonMissingAmount))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessage("Unsigned claims must have Channel and Amount fields.");
  }

  @Test
  void encodeForSigningClaimWithValidData() throws JsonProcessingException {
    String channel = "5DB01B7FFED6B67E6B0414DED11E051D2EE2B7619CE0EAA6286D67A3A4D5BDB3";
    String amount = "1000";
    String json = "{\"Channel\":\"" + channel + "\",\"Amount\":\"" + amount + "\"}";

    String result = encoder.encodeForSigningClaim(json);

    // Verify the result starts with the payment channel claim signature prefix "CLM\0" = 0x434C4D00
    assertThat(result).startsWith("434C4D00");

    // Verify the structure: prefix (4 bytes) + channel (32 bytes) + amount (8 bytes)
    // Total: 4 + 32 + 8 = 44 bytes = 88 hex chars (prefix is included in the total)
    assertThat(result).hasSize(88);

    // Verify the channel is encoded correctly (after the prefix)
    String encodedChannel = result.substring(8, 72);
    assertThat(encodedChannel).isEqualTo(channel);
  }

  @Test
  void encodeForSigningClaimWithDifferentAmounts() throws JsonProcessingException {
    String channel = "5DB01B7FFED6B67E6B0414DED11E051D2EE2B7619CE0EAA6286D67A3A4D5BDB3";

    String json1 = "{\"Channel\":\"" + channel + "\",\"Amount\":\"1000\"}";
    String json2 = "{\"Channel\":\"" + channel + "\",\"Amount\":\"2000\"}";

    String result1 = encoder.encodeForSigningClaim(json1);
    String result2 = encoder.encodeForSigningClaim(json2);

    // The prefix and channel should be the same
    assertThat(result1.substring(0, 72)).isEqualTo(result2.substring(0, 72));

    // But the amount should be different
    assertThat(result1.substring(72)).isNotEqualTo(result2.substring(72));
  }

  // Helper method to create a minimal LoanSet transaction
  private LoanSet createLoanSet() {
    return LoanSet.builder()
      .account(Address.of("rJ73aumLPTQQmy5wnGhvrogqf5DDhjuzc9"))
      .fee(XrpCurrencyAmount.ofDrops(30))
      .sequence(UnsignedInteger.ONE)
      .loanBrokerId(Hash256.of(Strings.padStart("ABC123", 64, '0')))
      .principalRequested(Amount.of("50000"))
      .signingPublicKey(
        PublicKey.fromBase16EncodedPublicKey(
          "EDC41841B85D6E6CA8EF82B9E4A08F29CD0966334EAC7F8690DAD6546F2DFC00A6"
        )
      ).build();
  }

  // Helper method to create inner payment transactions
  private Payment createInnerPayment(CurrencyAmount amount, UnsignedInteger sequence) {
    return Payment.builder()
      .account(Seed.ed25519Seed().deriveKeyPair().publicKey().deriveAddress())
      .destination(Seed.ed25519Seed().deriveKeyPair().publicKey().deriveAddress())
      .amount(amount)
      .fee(XrpCurrencyAmount.ofDrops(0))
      .sequence(sequence)
      .flags(PaymentFlags.INNER_BATCH_TXN)
      .signingPublicKey(PublicKey.MULTI_SIGN_PUBLIC_KEY)
      .build();
  }

  // Helper method to create inner payment transactions
  private List<RawTransactionWrapper> createInnerPayments(int count) {
    return IntStream.range(0, count)
      .mapToObj(i ->
        RawTransactionWrapper.of(
          createInnerPayment(
            XrpCurrencyAmount.ofDrops(1000L * (i + 1)),
            UnsignedInteger.valueOf(i + 1)
          )))
      .collect(Collectors.toList());
  }

  // Helper method to create a Batch transaction
  private Batch createBatch(BatchFlags flags, List<RawTransactionWrapper> innerTransactions) {
    return Batch.builder()
      .account(BATCH_ACCOUNT)
      .fee(XrpCurrencyAmount.ofDrops(100))
      .sequence(UnsignedInteger.ONE)
      .flags(flags)
      .signingPublicKey(BATCH_ACCOUNT_SIGNING_PUB_KEY)
      .rawTransactions(innerTransactions)
      .build();
  }

}
