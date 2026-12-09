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
import com.google.common.primitives.UnsignedLong;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.xrpl.xrpl4j.client.JsonRpcClientErrorException;
import org.xrpl.xrpl4j.crypto.keys.KeyPair;
import org.xrpl.xrpl4j.crypto.keys.Seed;
import org.xrpl.xrpl4j.crypto.signing.SingleSignedTransaction;
import org.xrpl.xrpl4j.model.client.accounts.AccountInfoResult;
import org.xrpl.xrpl4j.model.client.common.LedgerSpecifier;
import org.xrpl.xrpl4j.model.client.fees.FeeResult;
import org.xrpl.xrpl4j.model.client.ledger.LedgerRequestParams;
import org.xrpl.xrpl4j.model.client.ledger.LedgerResult;
import org.xrpl.xrpl4j.model.client.transactions.SubmitResult;
import org.xrpl.xrpl4j.model.client.transactions.TransactionResult;
import org.xrpl.xrpl4j.model.transactions.AccountDelete;
import org.xrpl.xrpl4j.model.transactions.AccountSet;
import org.xrpl.xrpl4j.model.transactions.EscrowCreate;
import org.xrpl.xrpl4j.model.transactions.XrpCurrencyAmount;
import org.xrpl.xrpl4j.tests.environment.LocalRippledEnvironment;

import java.time.Duration;
import java.util.Collections;

/**
 * An integration test that submits AccountDelete transactions that handle a successful usage along with examples of all
 * failure cases.
 *
 * @see "https://xrpl.org/accountset.html"
 */
@EnabledIf(value = "shouldRun", disabledReason = "AccountDeleteIT only runs with local rippled nodes.")
class AccountDeleteIT extends AbstractIT {

  private final HandSignedSubmitter handSignedSubmitter =
    new HandSignedSubmitter(((LocalRippledEnvironment) xrplEnvironment).getBaseUri());

  /**
   * If any "real" testnet is being used (i.e., the environment specified is not a local one) then this test should not
   * be run.
   *
   * @return {@code true} if test/dev/clio networks are the execution environment; {@code false} otherwise.
   */
  private static boolean shouldRun() {
    return System.getProperty("useTestnet") == null &&
      System.getProperty("useDevnet") == null &&
      System.getProperty("useClioTestnet") == null;
  }

  /**
   * This test requires the Ledger Acceptor to be disabled, in order to tightly control advancement of ledgers. Because
   * of this, some of the tests do not execute when running against real networks (because controlling ledger
   * advancement is not possible).
   */
  @BeforeAll
  static void setupTest() {
    // Turn the LedgerAcceptor off
    xrplEnvironment.stopLedgerAcceptor();
  }

  /**
   * Because this test requires the Ledger Acceptor to be disabled, once the test completes, the Ledger Acceptor must be
   * enabled again so that follow-on tests execute as expected.
   */
  @AfterAll
  static void cleanupTest() {
    // Turn the LedgerAcceptor off
    xrplEnvironment.startLedgerAcceptor(POLL_INTERVAL);
  }

  @Test
  void testAccountDeleteItFailsWith_TooSoon() throws JsonRpcClientErrorException, JsonProcessingException {
    // create two accounts, one will be the destination in the tx
    KeyPair senderAccount = constructRandomAccount();
    KeyPair receiverAccount = constructRandomAccount();
    xrplEnvironment.acceptLedger(); // <-- Progress the ledger to ensure the above tx becomes Validated.

    // get sender account info for the sequence number
    AccountInfoResult accountInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(senderAccount.publicKey().deriveAddress())
    );

    // create, sign & submit AccountDelete tx
    AccountDelete accountDelete = AccountDelete.builder()
      .account(senderAccount.publicKey().deriveAddress())
      .fee(XrpCurrencyAmount.builder().value(UnsignedLong.valueOf(2000000)).build())
      .sequence(accountInfo.accountData().sequence())
      .destination(receiverAccount.publicKey().deriveAddress())
      .signingPublicKey(senderAccount.publicKey())
      .build();

    SingleSignedTransaction<AccountDelete> signedAccountDelete = signatureService.sign(
      senderAccount.privateKey(), accountDelete
    );
    SubmitResult<AccountDelete> response = xrplClient.submit(signedAccountDelete);

    // get tecTOO_SOON because need to wait for ledger index to be greater than sequenceNumber + 256
    assertThat(response.engineResult()).isEqualTo("tecTOO_SOON");
    assertThat(signedAccountDelete.hash()).isEqualTo(response.transactionResult().hash());
  }

  @Test
  void testAccountDeleteItFailsWith_DestinationIsSource() throws JsonRpcClientErrorException, JsonProcessingException {
    // create one account, will be the sender & destination in the tx
    KeyPair senderAccount = constructRandomAccount();
    xrplEnvironment.acceptLedger(); // <-- Progress the ledger to ensure the above tx becomes Validated.

    // get sender account info for the sequence number
    AccountInfoResult accountInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(senderAccount.publicKey().deriveAddress())
    );

    // create, sign & submit AccountDelete tx
    AccountDelete accountDelete = AccountDelete.builder()
      .account(senderAccount.publicKey().deriveAddress())
      .fee(XrpCurrencyAmount.builder().value(UnsignedLong.valueOf(2000000)).build())
      .sequence(accountInfo.accountData().sequence())
      .destination(senderAccount.publicKey().deriveAddress())
      .signingPublicKey(senderAccount.publicKey())
      .build();

    SingleSignedTransaction<AccountDelete> signedAccountDelete = signatureService.sign(
      senderAccount.privateKey(), accountDelete
    );
    SubmitResult<AccountDelete> response = xrplClient.submit(signedAccountDelete);

    // get temDST_IS_SRC because sender is the same as the destination
    assertThat(response.engineResult()).isEqualTo("temDST_IS_SRC");
    assertThat(signedAccountDelete.hash()).isEqualTo(response.transactionResult().hash());
  }

  @Test
  void testAccountDeleteItFailsWith_DestinationTagNeeded() throws JsonRpcClientErrorException, JsonProcessingException {
    // create two accounts, one will be the destination in the tx
    KeyPair receiverAccount = constructRandomAccount();
    xrplEnvironment.acceptLedger(); // <-- Progress the ledger to ensure the above tx becomes Validated.

    // get receiver account info for the sequence number
    AccountInfoResult receiverAccountInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(receiverAccount.publicKey().deriveAddress())
    );

    // create, sign & submit REQUIRE_DEST AccountSet tx for receiver
    FeeResult feeResult = xrplClient.fee();
    AccountSet accountSet = AccountSet.builder()
      .account(receiverAccount.publicKey().deriveAddress())
      .fee(feeResult.drops().openLedgerFee())
      .sequence(receiverAccountInfo.accountData().sequence())
      .setFlag(AccountSet.AccountSetFlag.REQUIRE_DEST)
      .signingPublicKey(receiverAccount.publicKey())
      .build();

    SingleSignedTransaction<AccountSet> signedAccountSet = signatureService.sign(
      receiverAccount.privateKey(), accountSet
    );
    SubmitResult<AccountSet> accountSetSubmitResult = xrplClient.submit(signedAccountSet);
    assertThat(accountSetSubmitResult.engineResult()).isEqualTo("tesSUCCESS");
    assertThat(signedAccountSet.hash()).isEqualTo(accountSetSubmitResult.transactionResult().hash());

    xrplEnvironment.acceptLedger(); // <-- Progress the ledger to ensure the above tx becomes Validated.

    // confirm flag was set
    TransactionResult<AccountSet> accountSetTransactionResult = this.scanForResult(() ->
      this.getValidatedTransaction(signedAccountSet.hash(), AccountSet.class)
    );
    assertThat(accountSetTransactionResult.transaction().setFlag().orElse(null))
      .isEqualTo(AccountSet.AccountSetFlag.REQUIRE_DEST);

    AccountInfoResult updatedReceiverAccountInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(receiverAccount.publicKey().deriveAddress())
    );
    assertThat(updatedReceiverAccountInfo.accountData().flags().lsfRequireDestTag()).isTrue();

    KeyPair senderAccount = constructRandomAccount();
    xrplEnvironment.acceptLedger(); // <-- Progress the ledge

    // get sender account info for the sequence number
    AccountInfoResult senderAccountInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(senderAccount.publicKey().deriveAddress())
    );

    // create, sign & submit AccountDelete tx
    AccountDelete accountDelete = AccountDelete.builder()
      .account(senderAccount.publicKey().deriveAddress())
      .fee(XrpCurrencyAmount.builder().value(UnsignedLong.valueOf(2000000)).build())
      .sequence(senderAccountInfo.accountData().sequence())
      .destination(receiverAccount.publicKey().deriveAddress())
      .signingPublicKey(senderAccount.publicKey())
      .build();

    SingleSignedTransaction<AccountDelete> signedAccountDelete = signatureService.sign(
      senderAccount.privateKey(), accountDelete
    );
    SubmitResult<AccountDelete> response = xrplClient.submit(signedAccountDelete);

    // get tecDST_TAG_NEEDED because the receiver requires the destination tag to be set
    assertThat(response.engineResult()).isEqualTo("tecDST_TAG_NEEDED");
    assertThat(signedAccountDelete.hash()).isEqualTo(response.transactionResult().hash());
  }

  @Test
  void testAccountDeleteItFailsWith_NoPermission() throws JsonRpcClientErrorException, JsonProcessingException {
    // create the destination account...
    KeyPair receiverAccount = constructRandomAccount();
    xrplEnvironment.acceptLedger(); // <-- Progress the ledger to ensure the above tx becomes Validated.

    // get receiver account info for the sequence number
    AccountInfoResult receiverAccountInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(receiverAccount.publicKey().deriveAddress())
    );

    // create, sign & submit DEPOSIT_AUTH AccountSet tx for receiver
    FeeResult feeResult = xrplClient.fee();
    AccountSet accountSet = AccountSet.builder()
      .account(receiverAccount.publicKey().deriveAddress())
      .fee(feeResult.drops().openLedgerFee())
      .sequence(receiverAccountInfo.accountData().sequence())
      .setFlag(AccountSet.AccountSetFlag.DEPOSIT_AUTH)
      .signingPublicKey(receiverAccount.publicKey())
      .build();

    SingleSignedTransaction<AccountSet> signedAccountSet = signatureService.sign(
      receiverAccount.privateKey(), accountSet
    );
    SubmitResult<AccountSet> accountSetSubmitResult = xrplClient.submit(signedAccountSet);
    assertThat(accountSetSubmitResult.engineResult()).isEqualTo("tesSUCCESS");
    assertThat(signedAccountSet.hash()).isEqualTo(accountSetSubmitResult.transactionResult().hash());
    xrplEnvironment.acceptLedger(); // <-- Progress the ledger to ensure the above tx becomes Validated.

    // confirm flag was set
    TransactionResult<AccountSet> accountSetTransactionResult = this.scanForResult(
      () -> this.getValidatedTransaction(signedAccountSet.hash(), AccountSet.class)
    );
    assertThat(accountSetTransactionResult.transaction().setFlag().orElse(null))
      .isEqualTo(AccountSet.AccountSetFlag.DEPOSIT_AUTH);

    AccountInfoResult updatedReceiverAccountInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(receiverAccount.publicKey().deriveAddress())
    );
    assertThat(updatedReceiverAccountInfo.accountData().flags().lsfDepositAuth()).isTrue();

    // Create the source account
    KeyPair senderAccount = constructRandomAccount();
    xrplEnvironment.acceptLedger();

    // get sender account info for the sequence number
    AccountInfoResult senderAccountInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(senderAccount.publicKey().deriveAddress())
    );

    // create, sign & submit AccountDelete tx
    AccountDelete accountDelete = AccountDelete.builder()
      .account(senderAccount.publicKey().deriveAddress())
      .fee(XrpCurrencyAmount.builder().value(UnsignedLong.valueOf(2000000)).build())
      .sequence(senderAccountInfo.accountData().sequence())
      .destination(receiverAccount.publicKey().deriveAddress())
      .signingPublicKey(senderAccount.publicKey())
      .build();

    SingleSignedTransaction<AccountDelete> signedAccountDelete = signatureService.sign(
      senderAccount.privateKey(), accountDelete
    );
    SubmitResult<AccountDelete> response = xrplClient.submit(signedAccountDelete);

    // get tecNO_PERMISSION because deposit auth is enabled by receiver and sender is not authorized
    assertThat(response.engineResult()).isEqualTo("tecNO_PERMISSION");
    assertThat(signedAccountDelete.hash()).isEqualTo(response.transactionResult().hash());
  }

  @Test
  void testAccountDeleteItFailsWith_NoDestination() throws JsonRpcClientErrorException, JsonProcessingException {
    // create one account and a random key pair that will be used for the destination
    KeyPair senderAccount = constructRandomAccount();
    KeyPair randomDestinationKeyPair = Seed.ed25519Seed().deriveKeyPair();
    xrplEnvironment.acceptLedger(); // <-- Progress the ledger to ensure the above tx becomes Validated.

    // get sender account info for the sequence number
    AccountInfoResult senderAccountInfoResult = this.scanForResult(
      () -> this.getValidatedAccountInfo(senderAccount.publicKey().deriveAddress())
    );

    // create, sign & submit AccountDelete tx
    AccountDelete accountDelete = AccountDelete.builder()
      .account(senderAccount.publicKey().deriveAddress())
      .fee(XrpCurrencyAmount.builder().value(UnsignedLong.valueOf(2000000)).build())
      .sequence(senderAccountInfoResult.accountData().sequence())
      .destination(randomDestinationKeyPair.publicKey().deriveAddress())
      .signingPublicKey(senderAccount.publicKey())
      .build();

    SingleSignedTransaction<AccountDelete> signedAccountDelete = signatureService.sign(
      senderAccount.privateKey(), accountDelete
    );
    SubmitResult<AccountDelete> response = xrplClient.submit(signedAccountDelete);

    // get tecNO_DST because destination was not a funded account on the ledger
    assertThat(response.engineResult()).isEqualTo("tecNO_DST");
    assertThat(signedAccountDelete.hash()).isEqualTo(response.transactionResult().hash());
  }

  @Test
  void testAccountDeleteItFailsWith_HasObligations() throws JsonRpcClientErrorException, JsonProcessingException {
    // create sender account
    KeyPair senderAccount = constructRandomAccount();
    xrplEnvironment.acceptLedger(); // <-- Progress the ledger to ensure the above tx becomes Validated.

    // get account info for the sequence number
    AccountInfoResult accountInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(senderAccount.publicKey().deriveAddress())
    );

    // create EscrowCreate tx to link an account with an object for tecHAS_OBLIGATIONS error
    EscrowCreate escrowCreate = EscrowCreate.builder()
      .account(senderAccount.publicKey().deriveAddress())
      .fee(XrpCurrencyAmount.builder().value(UnsignedLong.valueOf(200)).build())
      .amount(XrpCurrencyAmount.of(UnsignedLong.valueOf(10)))
      .sequence(accountInfo.accountData().sequence())
      .destination(senderAccount.publicKey().deriveAddress())
      .finishAfter(instantToXrpTimestamp(getMinExpirationTime().plus(Duration.ofSeconds(10))))
      .signingPublicKey(senderAccount.publicKey())
      .build();

    // sign and submit EscrowCreate tx
    SingleSignedTransaction<EscrowCreate> signedEscrowCreate = signatureService.sign(
      senderAccount.privateKey(), escrowCreate
    );
    SubmitResult<EscrowCreate> escrowCreateResult = xrplClient.submit(signedEscrowCreate);

    assertThat(escrowCreateResult.engineResult()).isEqualTo("tesSUCCESS");
    assertThat(signedEscrowCreate.hash()).isEqualTo(escrowCreateResult.transactionResult().hash());

    // accept next 256 ledgers to avoid tec_TOOSOON error case and get current ledger index
    for (int i = 0; i < 256; i++) {
      LocalRippledEnvironment localRippledEnvironment = (LocalRippledEnvironment) xrplEnvironment;
      localRippledEnvironment.acceptLedger();
    }

    LedgerResult lastLedgerResult = xrplClient.ledger(
      LedgerRequestParams.builder()
        .ledgerSpecifier(LedgerSpecifier.CURRENT).build()
    );

    // create receiver account, then create sign & submit AccountDelete tx
    KeyPair receiverAccount = constructRandomAccount();

    AccountDelete accountDelete = AccountDelete.builder()
      .account(senderAccount.publicKey().deriveAddress())
      .fee(XrpCurrencyAmount.builder().value(UnsignedLong.valueOf(2000000)).build())
      .sequence(signedEscrowCreate.signedTransaction().sequence().plus(UnsignedInteger.ONE))
      .destination(receiverAccount.publicKey().deriveAddress())
      .lastLedgerSequence(
        lastLedgerResult.ledgerCurrentIndexSafe().unsignedIntegerValue().plus(UnsignedInteger.valueOf(4000))
      )
      .signingPublicKey(senderAccount.publicKey())
      .build();

    SingleSignedTransaction<AccountDelete> signedAccountDelete = signatureService.sign(
      senderAccount.privateKey(), accountDelete
    );

    SubmitResult<AccountDelete> response = xrplClient.submit(signedAccountDelete);

    // get tecHAS_OBLIGATIONS because there are objects depending on the account that is trying to be deleted
    assertThat(response.engineResult()).isEqualTo("tecHAS_OBLIGATIONS");
    assertThat(signedAccountDelete.hash()).isEqualTo(response.transactionResult().hash());
  }

  @Test
  void testAccountDeleteIt() throws JsonRpcClientErrorException, JsonProcessingException {
    // create two accounts, one will be the destination in the tx
    KeyPair senderAccount = constructRandomAccount();
    KeyPair receiverAccount = constructRandomAccount();
    xrplEnvironment.acceptLedger(); // <-- Progress the ledger to ensure the above tx becomes Validated.

    // get account info for the sequence number
    AccountInfoResult accountInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(senderAccount.publicKey().deriveAddress())
    );

    // accept next 256 ledgers to avoid tec_TOOSOON error case and get current ledger index
    for (int i = 0; i < 256; i++) {
      LocalRippledEnvironment localRippledEnvironment = (LocalRippledEnvironment) xrplEnvironment;
      localRippledEnvironment.acceptLedger();
    }

    LedgerResult lastLedgerResult = xrplClient.ledger(LedgerRequestParams.builder()
      .ledgerSpecifier(LedgerSpecifier.CURRENT).build());

    // create, sign & submit AccountDelete tx
    AccountDelete accountDelete = AccountDelete.builder()
      .account(senderAccount.publicKey().deriveAddress())
      .fee(XrpCurrencyAmount.builder().value(UnsignedLong.valueOf(2000000)).build())
      .sequence(accountInfo.accountData().sequence())
      .destination(receiverAccount.publicKey().deriveAddress())
      .lastLedgerSequence(
        lastLedgerResult.ledgerCurrentIndexSafe().unsignedIntegerValue().plus(UnsignedInteger.valueOf(4000))
      )
      .signingPublicKey(senderAccount.publicKey())
      .build();

    SingleSignedTransaction<AccountDelete> signedAccountDelete = signatureService.sign(
      senderAccount.privateKey(), accountDelete
    );

    // after 256 other txs are submitted, then submit AccountDelete
    SubmitResult<AccountDelete> response = xrplClient.submit(signedAccountDelete);

    // get tesSUCCESS because we wait for sequence # + 256 is less than ledger index
    assertThat(response.engineResult()).isEqualTo("tesSUCCESS");
    assertThat(signedAccountDelete.hash()).isEqualTo(response.transactionResult().hash());
  }

  @Test
  void testAccountDeleteItWithDepositAuth() throws JsonRpcClientErrorException, JsonProcessingException {
    // create destination of the transaction.
    KeyPair receiverAccount = constructRandomAccount();
    xrplEnvironment.acceptLedger(); // <-- Progress the ledger to ensure the above tx becomes Validated.

    // Enable deposit authorization.
    AccountInfoResult receiverAccountInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(receiverAccount.publicKey().deriveAddress())
    );

    AccountSet accountSet = AccountSet.builder()
      .account(receiverAccount.publicKey().deriveAddress())
      .fee(XrpCurrencyAmount.builder().value(UnsignedLong.valueOf(2000000)).build())
      .sequence(receiverAccountInfo.accountData().sequence())
      .signingPublicKey(receiverAccount.publicKey())
      .setFlag(AccountSet.AccountSetFlag.DEPOSIT_AUTH)
      .build();

    SingleSignedTransaction<AccountSet> signedAccountSet = signatureService.sign(
      receiverAccount.privateKey(), accountSet
    );

    SubmitResult<AccountSet> accountSetResult = xrplClient.submit(signedAccountSet);
    assertThat(accountSetResult.engineResult()).isEqualTo("tesSUCCESS");
    xrplEnvironment.acceptLedger();

    logger.info(
      "AccountSet to enable Deposit Authorization successful. https://testnet.xrpl.org/transactions/{}",
      accountSetResult.transactionResult().hash()
    );

    this.scanForResult(
      () -> this.getValidatedAccountInfo(receiverAccount.publicKey().deriveAddress()),
      accountInfo -> accountInfo.accountData().flags().lsfDepositAuth()
    );

    // get account info for the sequence number
    KeyPair senderAccount = constructRandomAccount();
    xrplEnvironment.acceptLedger(); // <-- Progress the ledger to ensure the above tx becomes Validated.
    AccountInfoResult accountInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(senderAccount.publicKey().deriveAddress())
    );

    // accept next 256 ledgers to avoid tec_TOOSOON error case and get current ledger index
    for (int i = 0; i < 256; i++) {
      LocalRippledEnvironment localRippledEnvironment = (LocalRippledEnvironment) xrplEnvironment;
      localRippledEnvironment.acceptLedger();
    }

    LedgerResult lastLedgerResult = xrplClient.ledger(LedgerRequestParams.builder()
      .ledgerSpecifier(LedgerSpecifier.CURRENT).build());

    // create, sign & submit AccountDelete tx without senderAccount being pre-authorized.
    AccountDelete accountDelete = AccountDelete.builder()
      .account(senderAccount.publicKey().deriveAddress())
      .fee(XrpCurrencyAmount.builder().value(UnsignedLong.valueOf(2000000)).build())
      .sequence(accountInfo.accountData().sequence())
      .destination(receiverAccount.publicKey().deriveAddress())
      .lastLedgerSequence(
        lastLedgerResult.ledgerCurrentIndexSafe().unsignedIntegerValue().plus(UnsignedInteger.valueOf(4000))
      )
      .signingPublicKey(senderAccount.publicKey())
      .build();

    SingleSignedTransaction<AccountDelete> signedAccountDelete = signatureService.sign(
      senderAccount.privateKey(), accountDelete
    );

    // after 256 other txs are submitted, then submit AccountDelete
    SubmitResult<AccountDelete> response = xrplClient.submit(signedAccountDelete);

    // get tecNO_PERMISSION since senderAccount is not pre-authorized to send funds to receiverAccount.
    assertThat(response.engineResult()).isEqualTo("tecNO_PERMISSION");
    assertThat(signedAccountDelete.hash()).isEqualTo(response.transactionResult().hash());
  }

  /**
   * {@code CredentialIDs} must never reach xrpld as an empty array: {@code credentials::checkFields} returns
   * {@code temMALFORMED} when the field is present with zero entries. This test pins that a model built with an
   * explicitly empty {@code credentialIds} (the {@code @JsonInclude(NON_EMPTY)} case) omits the field from the signed
   * JSON, and that xrpld therefore accepts the transaction and deletes the account.
   */
  @Test
  void testAccountDeleteWithExplicitlyEmptyCredentialIdsIsOmittedAndSucceeds()
    throws JsonRpcClientErrorException, JsonProcessingException {
    KeyPair senderAccount = constructRandomAccount();
    KeyPair receiverAccount = constructRandomAccount();
    xrplEnvironment.acceptLedger(); // <-- Progress the ledger to ensure the above txs become Validated.

    AccountInfoResult senderAccountInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(senderAccount.publicKey().deriveAddress())
    );

    acceptLedgersUntilAccountIsDeletable();

    AccountDelete accountDelete = AccountDelete.builder()
      .account(senderAccount.publicKey().deriveAddress())
      .fee(XrpCurrencyAmount.builder().value(UnsignedLong.valueOf(2000000)).build())
      .sequence(senderAccountInfo.accountData().sequence())
      .destination(receiverAccount.publicKey().deriveAddress())
      .credentialIds(Collections.emptyList())
      .signingPublicKey(senderAccount.publicKey())
      .build();

    SingleSignedTransaction<AccountDelete> signedAccountDelete = signatureService.sign(
      senderAccount.privateKey(), accountDelete
    );

    // The field is omitted from what is signed and submitted, not serialized as [].
    assertThat(
      HandSignedSubmitter.serializesField(signedAccountDelete.signedTransaction(), "CredentialIDs")
    ).isFalse();

    SubmitResult<AccountDelete> response = xrplClient.submit(signedAccountDelete);

    // The explicitly empty list did not cause temMALFORMED: the account is deleted.
    assertThat(response.engineResult()).isEqualTo("tesSUCCESS");
    assertThat(signedAccountDelete.hash()).isEqualTo(response.transactionResult().hash());
  }

  /**
   * Negative test proving the omission above is load-bearing: the model classes can no longer produce an empty
   * {@code CredentialIDs}, so {@link HandSignedSubmitter} builds and signs the blob by hand. The same AccountDelete is
   * submitted first with {@code "CredentialIDs": []} (xrpld must reject it with {@code temMALFORMED}) and then, as a
   * control, the normal way without it. The control succeeds and deletes the account, so the transaction is otherwise
   * valid and the rejection is attributable to the empty array alone.
   */
  @Test
  void testAccountDeleteWithEmptyCredentialIdsOnTheWireIsRejectedAsMalformed()
    throws JsonRpcClientErrorException, JsonProcessingException {
    KeyPair senderAccount = constructRandomAccount();
    KeyPair receiverAccount = constructRandomAccount();
    xrplEnvironment.acceptLedger(); // <-- Progress the ledger to ensure the above txs become Validated.

    AccountInfoResult senderAccountInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(senderAccount.publicKey().deriveAddress())
    );

    // Advance first, so that the negative and the control below are submitted under the same conditions.
    acceptLedgersUntilAccountIsDeletable();

    AccountDelete accountDelete = AccountDelete.builder()
      .account(senderAccount.publicKey().deriveAddress())
      .fee(XrpCurrencyAmount.builder().value(UnsignedLong.valueOf(2000000)).build())
      .sequence(senderAccountInfo.accountData().sequence())
      .destination(receiverAccount.publicKey().deriveAddress())
      .signingPublicKey(senderAccount.publicKey())
      .build();

    // Negative: present-but-empty CredentialIDs. Submitted first because temMALFORMED does not consume the sequence.
    assertThat(handSignedSubmitter.submitWithEmptyArrays(accountDelete, senderAccount, "CredentialIDs"))
      .isEqualTo("temMALFORMED");

    // Control: the identical transaction, signed and submitted the normal way, with the field absent.
    SubmitResult<AccountDelete> control = xrplClient.submit(
      signatureService.sign(senderAccount.privateKey(), accountDelete)
    );
    assertThat(control.engineResult()).isEqualTo("tesSUCCESS");
  }

  /**
   * Accepts 256 ledgers. xrpld only allows an account to be deleted once the current ledger index is at least 256
   * above the account's sequence, and answers {@code tecTOO_SOON} before that.
   */
  private void acceptLedgersUntilAccountIsDeletable() {
    for (int i = 0; i < 256; i++) {
      xrplEnvironment.acceptLedger();
    }
  }
}
