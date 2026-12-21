package org.xrpl.xrpl4j.model.transactions;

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

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.google.common.primitives.UnsignedInteger;
import org.json.JSONException;
import org.junit.jupiter.api.Test;
import org.xrpl.xrpl4j.codec.binary.XrplBinaryCodec;
import org.xrpl.xrpl4j.model.AbstractJsonTest;

public class PathStepTypeTest extends AbstractJsonTest {

  private static final String TYPED_PATH_STEP = "{" +
    "\"currency\":\"5245414C00000000000000000000000000000000\"," +
    "\"issuer\":\"rKVyXn1AhqMTvNA9hS6XkFjQNn2VE8Nz88\"," +
    "\"type\":48," +
    "\"type_hex\":\"0000000000000030\"" +
    "}";

  private static final String UNTYPED_PATH_STEP = "{" +
    "\"currency\":\"5245414C00000000000000000000000000000000\"," +
    "\"issuer\":\"rKVyXn1AhqMTvNA9hS6XkFjQNn2VE8Nz88\"" +
    "}";

  @Test
  public void typeAndTypeHexRoundTrip() throws JsonProcessingException, JSONException {
    PathStep pathStep = PathStep.builder()
      .currency("5245414C00000000000000000000000000000000")
      .issuer(Address.of("rKVyXn1AhqMTvNA9hS6XkFjQNn2VE8Nz88"))
      .type(UnsignedInteger.valueOf(48))
      .typeHex("0000000000000030")
      .build();

    assertCanSerializeAndDeserialize(pathStep, TYPED_PATH_STEP, PathStep.class);
  }

  @Test
  public void paymentWithTypedPathStepKeepsTypeAndEncodesLikeUntyped() throws JsonProcessingException {
    String typedJson = payment(TYPED_PATH_STEP);
    Payment payment = objectMapper.readValue(typedJson, Payment.class);

    PathStep pathStep = payment.paths().get(0).get(0);
    assertThat(pathStep.type()).hasValue(UnsignedInteger.valueOf(48));
    assertThat(pathStep.typeHex()).hasValue("0000000000000030");

    String reserialized = objectMapper.writeValueAsString(payment);
    assertThat(objectMapper.readTree(reserialized).get("Paths").get(0).get(0))
      .isEqualTo(objectMapper.readTree(TYPED_PATH_STEP));

    XrplBinaryCodec codec = XrplBinaryCodec.getInstance();
    assertThat(codec.encode(reserialized))
      .isEqualTo(codec.encode(payment(UNTYPED_PATH_STEP)));
  }

  @Test
  public void batchInnerPaymentKeepsPathStepType() throws JsonProcessingException {
    String batchJson = "{" +
      "\"TransactionType\":\"Batch\"," +
      "\"Account\":\"rHb9CJAWyB4rj91VRWn96DkukG4bwdtyTh\"," +
      "\"Fee\":\"40\"," +
      "\"Sequence\":1," +
      "\"Flags\":65536," +
      "\"SigningPubKey\":\"\"," +
      "\"RawTransactions\":[" +
      "{\"RawTransaction\":" + innerPayment(TYPED_PATH_STEP, 2) + "}," +
      "{\"RawTransaction\":" + innerPayment(UNTYPED_PATH_STEP, 3) + "}" +
      "]}";

    Batch batch = objectMapper.readValue(batchJson, Batch.class);

    Payment inner = (Payment) batch.rawTransactions().get(0).rawTransaction();
    assertThat(inner.paths().get(0).get(0).type()).hasValue(UnsignedInteger.valueOf(48));
    assertThat(inner.paths().get(0).get(0).typeHex()).hasValue("0000000000000030");
  }

  private static String payment(String pathStep) {
    return "{" +
      "\"TransactionType\":\"Payment\"," +
      "\"Account\":\"rHb9CJAWyB4rj91VRWn96DkukG4bwdtyTh\"," +
      "\"Destination\":\"rPT1Sjq2YGrBMTttX4GZHjKu9dyfzbpAYe\"," +
      "\"Amount\":\"1000\"," +
      "\"Fee\":\"12\"," +
      "\"Sequence\":1," +
      "\"SigningPubKey\":\"\"," +
      "\"Paths\":[[" + pathStep + "]]" +
      "}";
  }

  private static String innerPayment(String pathStep, int sequence) {
    return "{" +
      "\"TransactionType\":\"Payment\"," +
      "\"Account\":\"rHb9CJAWyB4rj91VRWn96DkukG4bwdtyTh\"," +
      "\"Destination\":\"rPT1Sjq2YGrBMTttX4GZHjKu9dyfzbpAYe\"," +
      "\"Amount\":\"1000\"," +
      "\"Fee\":\"0\"," +
      "\"Sequence\":" + sequence + "," +
      "\"Flags\":1073741824," +
      "\"SigningPubKey\":\"\"," +
      "\"Paths\":[[" + pathStep + "]]" +
      "}";
  }
}
