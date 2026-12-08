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
import com.google.common.primitives.UnsignedInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.xrpl.xrpl4j.client.JsonRpcClientErrorException;
import org.xrpl.xrpl4j.crypto.keys.KeyPair;
import org.xrpl.xrpl4j.model.client.accounts.AccountInfoResult;
import org.xrpl.xrpl4j.model.client.fees.FeeUtils;
import org.xrpl.xrpl4j.model.client.transactions.SubmitResult;
import org.xrpl.xrpl4j.model.transactions.Address;
import org.xrpl.xrpl4j.model.transactions.DepositPreAuth;
import org.xrpl.xrpl4j.model.transactions.Payment;
import org.xrpl.xrpl4j.model.transactions.SignerListSet;
import org.xrpl.xrpl4j.model.transactions.Transaction;
import org.xrpl.xrpl4j.model.transactions.XrpCurrencyAmount;
import org.xrpl.xrpl4j.tests.environment.LocalRippledEnvironment;

import java.util.Collections;

/**
 * Proves, against a real local xrpld node, what xrpld does when a collection field is <em>present but empty</em> on the
 * wire, which is the case that the {@code @JsonInclude(NON_EMPTY)} annotations on {@code Transaction} collection
 * accessors exist to prevent.
 *
 * <p>Each test follows the same shape. (1) The model is built with an explicitly empty list and is shown to omit the
 * field from its JSON. (2) {@link HandSignedSubmitter} then submits the blob the model would <em>not</em> produce, with
 * {@code []} forced onto the wire. (3) A control submits the same transaction the normal way, so a rejection in (2) is
 * attributable to the empty array and not to a bad hand-built signature.
 *
 * <p>Only the cases where this proves something are covered here:
 * <ul>
 *   <li>{@code AccountDelete.CredentialIDs} is covered in {@link AccountDeleteIT}. {@code Payment},
 *   {@code EscrowFinish}, {@code PaymentChannelClaim}, {@code VaultWithdraw}, {@code LoanBrokerCoverWithdraw} and
 *   {@code ConfidentialMptSend} reach the same {@code credentials::checkFields} in xrpld, so {@code Payment} stands in
 *   for them below.</li>
 *   <li>{@code SignerListSet.SignerEntries} and {@code DepositPreAuth}'s credential lists are the cases where omission
 *   is what makes an otherwise legitimate transaction (deleting a signer list, a plain authorize) valid.</li>
 *   <li>{@code Memos} is a characterization test: xrpld tolerates an empty array, so omission is a consistency choice,
 *   not a requirement.</li>
 * </ul>
 *
 * <p>Deliberately not covered, with the xrpld behavior that makes an IT meaningless: {@code Payment.Paths} (an empty
 * PathSet has no valid binary form; xrpld throws "empty path" while parsing), {@code Signers} (a single-signed
 * transaction carrying {@code Signers} is invalid regardless of emptiness), {@code AmmBid.AuthAccounts} (tolerated),
 * and {@code OracleSet.PriceDataSeries}, {@code PermissionedDomainSet.AcceptedCredentials},
 * {@code NfTokenCancelOffer.NFTokenOffers} and {@code Batch.RawTransactions} (required fields that xrpld, or the Java
 * builder, rejects whether the array is empty or absent).
 */
@EnabledIf(value = "shouldRun", disabledReason = "EmptyCollectionWireIT only runs with local xrpld nodes.")
class EmptyCollectionWireIT extends AbstractIT {

  /**
   * {@link HandSignedSubmitter} talks to the local node's JSON-RPC endpoint directly, so this test only runs against
   * the local container.
   *
   * @return {@code true} if no real network was selected; {@code false} otherwise.
   */
  private static boolean shouldRun() {
    return System.getProperty("useTestnet") == null &&
      System.getProperty("useDevnet") == null &&
      System.getProperty("useClioTestnet") == null;
  }

  private final HandSignedSubmitter handSignedSubmitter =
    new HandSignedSubmitter(((LocalRippledEnvironment) xrplEnvironment).getBaseUri());

  @Test
  void testSignerListDeleteRequiresSignerEntriesToBeOmitted()
    throws JsonRpcClientErrorException, JsonProcessingException {
    final Fixture fixture = newFixture();

    // Quorum 0 with no entries is how a signer list is deleted.
    final SignerListSet deleteSignerList = SignerListSet.builder()
      .account(fixture.sender.publicKey().deriveAddress())
      .fee(fixture.fee)
      .sequence(fixture.sequence)
      .signingPublicKey(fixture.sender.publicKey())
      .signerQuorum(UnsignedInteger.ZERO)
      .signerEntries(Collections.emptyList())
      .build();

    assertThat(HandSignedSubmitter.serializesField(deleteSignerList, "SignerEntries")).isFalse();

    // With SignerEntries: [] present, xrpld no longer sees a delete, and a quorum of 0 is malformed.
    assertThat(handSignedSubmitter.submitWithEmptyArrays(deleteSignerList, fixture.sender, "SignerEntries"))
      .isEqualTo("temMALFORMED");

    assertThat(submit(deleteSignerList, fixture.sender)).isEqualTo("tesSUCCESS");
  }

  @Test
  void testDepositPreAuthAuthorizeRejectsEmptyAuthorizeCredentials()
    throws JsonRpcClientErrorException, JsonProcessingException {
    final Fixture fixture = newFixture();

    final DepositPreAuth authorize = DepositPreAuth.builder()
      .account(fixture.sender.publicKey().deriveAddress())
      .fee(fixture.fee)
      .sequence(fixture.sequence)
      .signingPublicKey(fixture.sender.publicKey())
      .authorize(fixture.receiver.publicKey().deriveAddress())
      .authorizeCredentials(Collections.emptyList())
      .build();

    assertThat(HandSignedSubmitter.serializesField(authorize, "AuthorizeCredentials")).isFalse();

    // Authorize plus an (empty) AuthorizeCredentials counts as two operations, which xrpld rejects.
    assertThat(handSignedSubmitter.submitWithEmptyArrays(authorize, fixture.sender, "AuthorizeCredentials"))
      .isEqualTo("temMALFORMED");

    assertThat(submit(authorize, fixture.sender)).isEqualTo("tesSUCCESS");
  }

  @Test
  void testDepositPreAuthUnauthorizeRejectsEmptyUnauthorizeCredentials()
    throws JsonRpcClientErrorException, JsonProcessingException {
    final Fixture fixture = newFixture();

    final DepositPreAuth unauthorize = DepositPreAuth.builder()
      .account(fixture.sender.publicKey().deriveAddress())
      .fee(fixture.fee)
      .sequence(fixture.sequence)
      .signingPublicKey(fixture.sender.publicKey())
      .unauthorize(fixture.receiver.publicKey().deriveAddress())
      .unauthorizeCredentials(Collections.emptyList())
      .build();

    assertThat(HandSignedSubmitter.serializesField(unauthorize, "UnauthorizeCredentials")).isFalse();

    assertThat(handSignedSubmitter.submitWithEmptyArrays(unauthorize, fixture.sender, "UnauthorizeCredentials"))
      .isEqualTo("temMALFORMED");

    // Past preflight: there is simply nothing to unauthorize yet.
    assertThat(submit(unauthorize, fixture.sender)).isEqualTo("tecNO_ENTRY");
  }

  /**
   * Payment stands in for every transaction type that carries {@code CredentialIDs}; they all reach the same
   * {@code credentials::checkFields} in xrpld.
   */
  @Test
  void testPaymentRejectsEmptyCredentialIds() throws JsonRpcClientErrorException, JsonProcessingException {
    final Fixture fixture = newFixture();

    final Payment payment = Payment.builder()
      .account(fixture.sender.publicKey().deriveAddress())
      .fee(fixture.fee)
      .sequence(fixture.sequence)
      .signingPublicKey(fixture.sender.publicKey())
      .destination(fixture.receiver.publicKey().deriveAddress())
      .amount(XrpCurrencyAmount.ofDrops(1000))
      .credentialIds(Collections.emptyList())
      .build();

    assertThat(HandSignedSubmitter.serializesField(payment, "CredentialIDs")).isFalse();

    assertThat(handSignedSubmitter.submitWithEmptyArrays(payment, fixture.sender, "CredentialIDs"))
      .isEqualTo("temMALFORMED");

    assertThat(submit(payment, fixture.sender)).isEqualTo("tesSUCCESS");
  }

  /**
   * Characterization, not a requirement: xrpld tolerates an empty {@code Memos} array, so the model omits it only for
   * consistency. If xrpld ever starts rejecting it, this test will say so.
   */
  @Test
  void testPaymentToleratesEmptyMemos() throws JsonRpcClientErrorException, JsonProcessingException {
    final Fixture fixture = newFixture();

    final Payment payment = Payment.builder()
      .account(fixture.sender.publicKey().deriveAddress())
      .fee(fixture.fee)
      .sequence(fixture.sequence)
      .signingPublicKey(fixture.sender.publicKey())
      .destination(fixture.receiver.publicKey().deriveAddress())
      .amount(XrpCurrencyAmount.ofDrops(1000))
      .memos(Collections.emptyList())
      .build();

    assertThat(HandSignedSubmitter.serializesField(payment, "Memos")).isFalse();

    // Accepted, so there is no control to run afterward: the sequence is consumed.
    assertThat(handSignedSubmitter.submitWithEmptyArrays(payment, fixture.sender, "Memos"))
      .isEqualTo("tesSUCCESS");
  }

  private <T extends Transaction> String submit(final T transaction, final KeyPair signer)
    throws JsonRpcClientErrorException, JsonProcessingException {
    final SubmitResult<T> result = xrplClient.submit(signatureService.sign(signer.privateKey(), transaction));
    return result.engineResult();
  }

  private Fixture newFixture() throws JsonRpcClientErrorException {
    final KeyPair sender = constructRandomAccount();
    final KeyPair receiver = constructRandomAccount();
    final Address senderAddress = sender.publicKey().deriveAddress();
    final AccountInfoResult info = this.scanForResult(() -> this.getValidatedAccountInfo(senderAddress));
    this.scanForResult(() -> this.getValidatedAccountInfo(receiver.publicKey().deriveAddress()));
    return new Fixture(
      sender,
      receiver,
      info.accountData().sequence(),
      FeeUtils.computeNetworkFees(xrplClient.fee()).recommendedFee()
    );
  }

  /**
   * Two funded, validated accounts plus the sender's current sequence and a fee.
   */
  private static final class Fixture {

    private final KeyPair sender;
    private final KeyPair receiver;
    private final UnsignedInteger sequence;
    private final XrpCurrencyAmount fee;

    private Fixture(
      final KeyPair sender, final KeyPair receiver, final UnsignedInteger sequence, final XrpCurrencyAmount fee
    ) {
      this.sender = sender;
      this.receiver = receiver;
      this.sequence = sequence;
      this.fee = fee;
    }
  }
}
