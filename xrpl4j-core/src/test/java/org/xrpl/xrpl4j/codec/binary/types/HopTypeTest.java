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

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.xrpl.xrpl4j.codec.binary.BinaryCodecObjectMapperFactory;
import org.xrpl.xrpl4j.codec.binary.serdes.BinaryParser;

class HopTypeTest {

  private static final ObjectMapper objectMapper = BinaryCodecObjectMapperFactory.getObjectMapper();
  private static final HopType codec = new HopType();
  // The 20-byte AccountID of rDgZZ3wyprx4ZqrGQUkquE9Fs2Xs8XBcdw.
  private static final String ISSUER_ACCOUNT_ID_HEX = "8B1CE810C13D6F337DAC85863B3D70265A24DF44";
  private static final String USD_CURRENCY_HEX = "0000000000000000000000005553440000000000";

  @Test
  void issuerFieldPreservedOnRoundTrip() throws JsonProcessingException {
    String hopJson = "{\"account\":\"r9cZA1mLK5R5Am25ArfXFmqgNwjZgnfk59\"," +
      "\"currency\":\"USD\",\"issuer\":\"rDgZZ3wyprx4ZqrGQUkquE9Fs2Xs8XBcdw\"}";
    JsonNode inputNode = objectMapper.readTree(hopJson);
    HopType encoded = codec.fromJson(inputNode);
    JsonNode outputNode = encoded.toJson();
    Hop outputHop = objectMapper.treeToValue(outputNode, Hop.class);
    assertThat(outputHop.issuer()).isPresent();
  }

  @Test
  void accountFieldNotOverwrittenByIssuerData() throws JsonProcessingException {
    String hopJson = "{\"account\":\"r9cZA1mLK5R5Am25ArfXFmqgNwjZgnfk59\"," +
      "\"currency\":\"USD\",\"issuer\":\"rDgZZ3wyprx4ZqrGQUkquE9Fs2Xs8XBcdw\"}";
    JsonNode inputNode = objectMapper.readTree(hopJson);
    HopType encoded = codec.fromJson(inputNode);
    JsonNode outputNode = encoded.toJson();
    Hop outputHop = objectMapper.treeToValue(outputNode, Hop.class);
    assertThat(outputHop.account()).isPresent();
    assertThat(outputHop.account().get().asText()).isEqualTo("r9cZA1mLK5R5Am25ArfXFmqgNwjZgnfk59");
    assertThat(outputHop.issuer().get().asText()).isEqualTo("rDgZZ3wyprx4ZqrGQUkquE9Fs2Xs8XBcdw");
  }

  @Test
  void issuerOnlyHopRoundTripsFromBinary() throws JsonProcessingException {
    String hex = "20" + ISSUER_ACCOUNT_ID_HEX;

    JsonNode json = codec.fromParser(new BinaryParser(hex)).toJson();

    assertThat(json.has("account")).isFalse();
    assertThat(json.get("issuer").asText()).isEqualTo("rDgZZ3wyprx4ZqrGQUkquE9Fs2Xs8XBcdw");
    assertThat(codec.fromJson(json).toHex()).isEqualTo(hex);
  }

  @Test
  void currencyAndIssuerHopRoundTripsFromBinary() throws JsonProcessingException {
    String hex = "30" + USD_CURRENCY_HEX + ISSUER_ACCOUNT_ID_HEX;

    JsonNode json = codec.fromParser(new BinaryParser(hex)).toJson();

    assertThat(json.has("account")).isFalse();
    assertThat(json.get("currency").asText()).isEqualTo("USD");
    assertThat(json.get("issuer").asText()).isEqualTo("rDgZZ3wyprx4ZqrGQUkquE9Fs2Xs8XBcdw");
    assertThat(codec.fromJson(json).toHex()).isEqualTo(hex);
  }

  @Test
  void hexIssuerMatchingMptIssuanceIdEncodesLikeBase58Issuer() throws JsonProcessingException {
    String mptIssuanceId = "00000001B5F762798A53D543A014CAF8B297CFF8F2F937E8";
    JsonNode hexIssuer = objectMapper.readTree(
      "{\"mpt_issuance_id\":\"" + mptIssuanceId + "\",\"issuer\":\"B5F762798A53D543A014CAF8B297CFF8F2F937E8\"}");
    JsonNode base58Issuer = objectMapper.readTree(
      "{\"mpt_issuance_id\":\"" + mptIssuanceId + "\",\"issuer\":\"rHb9CJAWyB4rj91VRWn96DkukG4bwdtyTh\"}");

    assertThat(codec.fromJson(hexIssuer).toHex()).isEqualTo(codec.fromJson(base58Issuer).toHex());
  }

  @Test
  void hexIssuerNotMatchingMptIssuanceIdIsRejected() throws JsonProcessingException {
    JsonNode hop = objectMapper.readTree(
      "{\"mpt_issuance_id\":\"00000001B5F762798A53D543A014CAF8B297CFF8F2F937E8\",\"issuer\":\"" +
        ISSUER_ACCOUNT_ID_HEX + "\"}");

    assertThatThrownBy(() -> codec.fromJson(hop))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessage("Bad path element: issuer does not match MPT issuance id issuer");
  }

  @Test
  void nonTextIssuerWithMptIssuanceIdIsRejected() throws JsonProcessingException {
    JsonNode hop = objectMapper.readTree(
      "{\"mpt_issuance_id\":\"00000001B5F762798A53D543A014CAF8B297CFF8F2F937E8\",\"issuer\":5}");

    assertThatThrownBy(() -> codec.fromJson(hop))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessage("Bad path element: issuer does not match MPT issuance id issuer");
  }

}
