package org.xrpl.xrpl4j.tests;

/*-
 * ========================LICENSE_START=================================
 * xrpl4j :: integration-tests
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

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import okhttp3.HttpUrl;
import org.xrpl.xrpl4j.client.JsonRpcClient;
import org.xrpl.xrpl4j.client.JsonRpcClientErrorException;
import org.xrpl.xrpl4j.client.JsonRpcRequest;
import org.xrpl.xrpl4j.codec.addresses.UnsignedByteArray;
import org.xrpl.xrpl4j.codec.binary.XrplBinaryCodec;
import org.xrpl.xrpl4j.crypto.keys.KeyPair;
import org.xrpl.xrpl4j.crypto.keys.PrivateKey;
import org.xrpl.xrpl4j.crypto.signing.Signature;
import org.xrpl.xrpl4j.crypto.signing.bc.BcSignatureService;
import org.xrpl.xrpl4j.model.client.XrplMethods;
import org.xrpl.xrpl4j.model.client.transactions.SubmitRequestParams;
import org.xrpl.xrpl4j.model.client.transactions.SubmitResult;
import org.xrpl.xrpl4j.model.jackson.ObjectMapperFactory;
import org.xrpl.xrpl4j.model.transactions.Transaction;

/**
 * Test support for proving what xrpld does with a collection field that is present but empty on the wire.
 *
 * <p>The xrpl4j model classes deliberately cannot produce such a blob: every collection accessor that carries
 * {@code @JsonInclude(NON_EMPTY)} omits an empty list. To show that omission is load-bearing, a test needs to submit
 * the blob the model would <em>not</em> produce. This class takes a fully built (unsigned) {@link Transaction}, forces
 * the named JSON fields to {@code []}, signs the result by hand, and submits the {@code tx_blob} directly to the local
 * xrpld node, bypassing the model classes on the way out.
 *
 * <p>A negative test built on this class should always be paired with a control that submits the same transaction
 * without the empty field (a normal {@code xrplClient.submit(...)}), so a rejection is attributable to the empty array
 * and not to a bad hand-built signature.
 */
final class HandSignedSubmitter {

  private static final ObjectMapper OBJECT_MAPPER = ObjectMapperFactory.create();

  private static final XrplBinaryCodec BINARY_CODEC = XrplBinaryCodec.getInstance();

  private final JsonRpcClient jsonRpcClient;

  /**
   * Required-args Constructor.
   *
   * @param baseUri The base {@link HttpUrl} of the local xrpld node's JSON-RPC endpoint.
   */
  HandSignedSubmitter(final HttpUrl baseUri) {
    this.jsonRpcClient = JsonRpcClient.construct(baseUri);
  }

  /**
   * Forces each named field of {@code transaction} to an empty JSON array, signs the result with {@code signer}, and
   * submits it. Any value the model had for a named field is replaced, so this also works for fields the model refuses
   * to leave empty at build time.
   *
   * @param transaction A fully built, unsigned {@link Transaction} whose {@code SigningPubKey} belongs to
   *                    {@code signer}.
   * @param signer      The {@link KeyPair} that signs; must be ed25519.
   * @param emptyFields The JSON field names to force to {@code []} (for example {@code "CredentialIDs"}).
   *
   * @return xrpld's {@code engine_result} for the submission.
   *
   * @throws JsonRpcClientErrorException If xrpld answers with a JSON-RPC level error instead of an engine result.
   * @throws JsonProcessingException     If the transaction cannot be (de)serialized.
   */
  String submitWithEmptyArrays(
    final Transaction transaction, final KeyPair signer, final String... emptyFields
  ) throws JsonRpcClientErrorException, JsonProcessingException {
    // Round-trip through a String: valueToTree() would turn UnsignedInteger fields into doubles ("119.0").
    final ObjectNode txJson = (ObjectNode) OBJECT_MAPPER.readTree(OBJECT_MAPPER.writeValueAsString(transaction));
    for (final String field : emptyFields) {
      txJson.putArray(field);
    }

    // Sign the exact JSON that will be submitted. toString() (not the mapper) so empty arrays are never trimmed.
    final String signableHex = BINARY_CODEC.encodeForSigning(txJson.toString());
    final Signature signature = new RawBytesSigner().signEd25519(
      signer.privateKey(), UnsignedByteArray.fromHex(signableHex)
    );
    txJson.put("TxnSignature", signature.base16Value());

    final String txBlob = BINARY_CODEC.encode(txJson.toString());

    // Guard against a vacuous negative test: the blob must really carry every empty array that was requested.
    final String decoded = BINARY_CODEC.decode(txBlob).replace(" ", "");
    for (final String field : emptyFields) {
      assertThat(decoded).contains("\"" + field + "\":[]");
    }

    final JsonRpcRequest request = JsonRpcRequest.builder()
      .method(XrplMethods.SUBMIT)
      .addParams(SubmitRequestParams.of(txBlob))
      .build();
    final JavaType resultType = OBJECT_MAPPER.getTypeFactory()
      .constructParametricType(SubmitResult.class, transaction.getClass());
    final SubmitResult<?> result = jsonRpcClient.send(request, resultType);
    return result.engineResult();
  }

  /**
   * Whether {@code transaction}'s signed form would carry {@code field}. Used by positive tests to pin that an
   * explicitly empty model list is omitted from the wire rather than serialized as {@code []}.
   *
   * @param transaction The {@link Transaction} to serialize with the standard xrpl4j mapper.
   * @param field       The JSON field name.
   *
   * @return {@code true} if the field is present in the serialized JSON.
   *
   * @throws JsonProcessingException If the transaction cannot be serialized.
   */
  static boolean serializesField(final Transaction transaction, final String field) throws JsonProcessingException {
    return OBJECT_MAPPER.readTree(OBJECT_MAPPER.writeValueAsString(transaction)).has(field);
  }

  /**
   * Exposes {@link BcSignatureService}'s protected ed25519 primitive so a test can sign bytes it assembled itself.
   */
  private static class RawBytesSigner extends BcSignatureService {

    Signature signEd25519(final PrivateKey privateKey, final UnsignedByteArray signableBytes) {
      return this.edDsaSign(privateKey, signableBytes);
    }
  }
}
