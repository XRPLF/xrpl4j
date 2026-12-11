package org.xrpl.xrpl4j.tests;

/*-
 * ========================LICENSE_START=================================
 * xrpl4j :: integration-tests
 * %%
 * Copyright (C) 2020 - 2026 XRPL Foundation and its contributors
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
import org.assertj.core.util.Lists;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledIf;
import org.xrpl.xrpl4j.client.JsonRpcClientErrorException;
import org.xrpl.xrpl4j.crypto.keys.KeyPair;
import org.xrpl.xrpl4j.crypto.keys.PublicKey;
import org.xrpl.xrpl4j.crypto.signing.MultiSignedTransaction;
import org.xrpl.xrpl4j.crypto.signing.Signature;
import org.xrpl.xrpl4j.crypto.signing.SingleSignedTransaction;
import org.xrpl.xrpl4j.model.client.accounts.AccountInfoResult;
import org.xrpl.xrpl4j.model.client.fees.FeeParams;
import org.xrpl.xrpl4j.model.client.fees.FeeResult;
import org.xrpl.xrpl4j.model.client.fees.FeeUtils;
import org.xrpl.xrpl4j.model.client.transactions.SubmitMultiSignedResult;
import org.xrpl.xrpl4j.model.client.transactions.SubmitResult;
import org.xrpl.xrpl4j.model.client.transactions.TransactionResult;
import org.xrpl.xrpl4j.model.flags.BatchFlags;
import org.xrpl.xrpl4j.model.flags.PaymentFlags;
import org.xrpl.xrpl4j.model.ledger.SignerEntry;
import org.xrpl.xrpl4j.model.ledger.SignerEntryWrapper;
import org.xrpl.xrpl4j.model.ledger.TicketObject;
import org.xrpl.xrpl4j.model.transactions.Address;
import org.xrpl.xrpl4j.model.transactions.Batch;
import org.xrpl.xrpl4j.model.transactions.BatchSigner;
import org.xrpl.xrpl4j.model.transactions.BatchSignerWrapper;
import org.xrpl.xrpl4j.model.transactions.ImmutableBatch;
import org.xrpl.xrpl4j.model.transactions.Payment;
import org.xrpl.xrpl4j.model.transactions.RawTransactionWrapper;
import org.xrpl.xrpl4j.model.transactions.SetRegularKey;
import org.xrpl.xrpl4j.model.transactions.Signer;
import org.xrpl.xrpl4j.model.transactions.SignerListSet;
import org.xrpl.xrpl4j.model.transactions.SignerWrapper;
import org.xrpl.xrpl4j.model.transactions.TicketCreate;
import org.xrpl.xrpl4j.model.transactions.TransactionMetadata;
import org.xrpl.xrpl4j.model.transactions.TransactionResultCodes;
import org.xrpl.xrpl4j.model.transactions.XrpCurrencyAmount;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Integration tests for {@link Batch} transactions (XLS-0056).
 */
@DisabledIf(value = "shouldNotRun", disabledReason = "BatchTransactionIT only runs on local rippled node.")
public class BatchTransactionIT extends AbstractIT {

  static boolean shouldNotRun() {
    return System.getProperty("useDevnet") != null ||
      System.getProperty("useTestnet") != null ||
      System.getProperty("useClioTestnet") != null;
  }

  // //////////////////////
  // 1. This section tests a Batch transaction with two inner payments where all transactions are signed
  // the same single-sign account. Each Batch flag is tested over the same test.
  // //////////////////////

  /**
   * Test a single-account batch transaction containing two payments.
   */
  @Test
  void batchWithInnerSingleSigOuterSingleSigSame() throws JsonRpcClientErrorException, JsonProcessingException {
    final KeyPair sourceKeyPair = createRandomAccountEd25519();
    final KeyPair destination1KeyPair = createRandomAccountEd25519();
    final KeyPair destination2KeyPair = createRandomAccountEd25519();

    batchWithInnerSingleSigOuterSingleSigSameHelper(sourceKeyPair, destination1KeyPair, destination2KeyPair,
      BatchFlags.ofAllOrNothing());
    batchWithInnerSingleSigOuterSingleSigSameHelper(sourceKeyPair, destination1KeyPair, destination2KeyPair,
      BatchFlags.ofOnlyOne());
    batchWithInnerSingleSigOuterSingleSigSameHelper(sourceKeyPair, destination1KeyPair, destination2KeyPair,
      BatchFlags.ofUntilFailure());
    batchWithInnerSingleSigOuterSingleSigSameHelper(sourceKeyPair, destination1KeyPair, destination2KeyPair,
      BatchFlags.ofIndependent());
  }

  /**
   * Helper method to Test a single-account batch transaction containing two payments with the specified Batch flags.
   */
  private void batchWithInnerSingleSigOuterSingleSigSameHelper(
    final KeyPair sourceKeyPair,
    final KeyPair destination1KeyPair,
    final KeyPair destination2KeyPair,
    final BatchFlags batchFlags
  ) throws JsonRpcClientErrorException, JsonProcessingException {
    Objects.requireNonNull(sourceKeyPair);
    Objects.requireNonNull(destination1KeyPair);
    Objects.requireNonNull(destination2KeyPair);
    Objects.requireNonNull(batchFlags);

    FeeResult feeResult = xrplClient.fee();
    AccountInfoResult sourceAccountInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(sourceKeyPair.publicKey().deriveAddress())
    );

    // Create inner payment1
    Payment innerPayment1 = createInnerPayment(
      sourceKeyPair.publicKey().deriveAddress(),
      sourceAccountInfo.accountData().sequence().plus(UnsignedInteger.ONE),
      destination1KeyPair.publicKey().deriveAddress(),
      10000
    );

    // Create inner payment2
    Payment innerPayment2 = createInnerPayment(
      sourceKeyPair.publicKey().deriveAddress(),
      sourceAccountInfo.accountData().sequence().plus(UnsignedInteger.valueOf(2L)),
      destination2KeyPair.publicKey().deriveAddress(),
      20000
    );

    // Build the Batch transaction
    Batch batch = createBatchTransaction(
      sourceKeyPair, feeResult, sourceAccountInfo.accountData().sequence(),
      innerPayment1, innerPayment2, batchFlags
    );

    // ///////////////
    // Outer Sign
    // ///////////////

    // Only outer needs to be signed because the same accounts authorize inner and outer transactions.
    SingleSignedTransaction<Batch> signedBatch = signatureService.sign(sourceKeyPair.privateKey(), batch);
    SubmitResult<Batch> submitResult = xrplClient.submit(signedBatch);
    assertTesSuccess(submitResult);

    TransactionResult<Batch> validatedBatch = this.scanForResult(
      () -> this.getValidatedTransaction(submitResult.transactionResult().hash(), Batch.class)
    );
    assertTesSuccess(validatedBatch);
    logger.info("Batch transaction (flags: {}) successful: {}", batchFlags, submitResult.transactionResult().hash());

    // Verify metadata
    verifyBatchMetadata(validatedBatch);

    // Verify destination accounts received the payments
    AccountInfoResult dest1Info = this.scanForResult(
      () -> this.getValidatedAccountInfo(destination1KeyPair.publicKey().deriveAddress())
    );
    AccountInfoResult dest2Info = this.scanForResult(
      () -> this.getValidatedAccountInfo(destination2KeyPair.publicKey().deriveAddress())
    );

    // Accounts should exist and have received funds (minus reserve)
    assertThat(dest1Info.accountData().balance()).isNotNull();
    assertThat(dest2Info.accountData().balance()).isNotNull();
  }

  // //////////////////////
  // 2. This section tests a Batch transaction with two inner payments where each inner payment transaction is
  // authorized by a different single-sign account. Each Batch flag is tested over the same test.
  // //////////////////////

  /**
   * Test a multi-account batch transaction where multiple accounts contribute inner transactions.
   */
  @Test
  void batchWithInnerSingleSigOuterSingleSigDifferent() throws JsonRpcClientErrorException, JsonProcessingException {
    final KeyPair account1KeyPair = createRandomAccountEd25519();
    final KeyPair account2KeyPair = createRandomAccountEd25519();
    final KeyPair destinationKeyPair = createRandomAccountEd25519();

    batchWithInnerSingleSigOuterSingleSigDifferentHelper(account1KeyPair, account2KeyPair, destinationKeyPair,
      BatchFlags.ofAllOrNothing());
    batchWithInnerSingleSigOuterSingleSigDifferentHelper(account1KeyPair, account2KeyPair, destinationKeyPair,
      BatchFlags.ofOnlyOne());
    batchWithInnerSingleSigOuterSingleSigDifferentHelper(account1KeyPair, account2KeyPair, destinationKeyPair,
      BatchFlags.ofUntilFailure());
    batchWithInnerSingleSigOuterSingleSigDifferentHelper(account1KeyPair, account2KeyPair, destinationKeyPair,
      BatchFlags.ofIndependent());
  }

  /**
   * Helper to test a multi-account batch transaction where multiple different accounts contribute inner transactions
   * with the specified flags.
   */
  private void batchWithInnerSingleSigOuterSingleSigDifferentHelper(
    final KeyPair account1KeyPair,
    final KeyPair account2KeyPair,
    final KeyPair destinationKeyPair,
    final BatchFlags batchFlags
  ) throws JsonRpcClientErrorException, JsonProcessingException {
    Objects.requireNonNull(account1KeyPair);
    Objects.requireNonNull(account2KeyPair);
    Objects.requireNonNull(destinationKeyPair);
    Objects.requireNonNull(batchFlags);

    final FeeResult feeResult = xrplClient.fee();
    final AccountInfoResult account1Info = this.scanForResult(
      () -> this.getValidatedAccountInfo(account1KeyPair.publicKey().deriveAddress())
    );
    final AccountInfoResult account2Info = this.scanForResult(
      () -> this.getValidatedAccountInfo(account2KeyPair.publicKey().deriveAddress())
    );

    // Create inner payment from account1
    final Payment innerPayment1 = createInnerPayment(
      account1KeyPair.publicKey().deriveAddress(),
      account1Info.accountData().sequence().plus(UnsignedInteger.ONE),
      destinationKeyPair.publicKey().deriveAddress(),
      10000
    );

    // Create inner payment from account2
    final Payment innerPayment2 = createInnerPayment(
      account2KeyPair.publicKey().deriveAddress(),
      account2Info.accountData().sequence(),
      destinationKeyPair.publicKey().deriveAddress(),
      20000
    );

    // Build the Batch transaction - account1 is the batch submitter
    final Batch unpricedUnsignedBatch = Batch.builder()
      .account(account1KeyPair.publicKey().deriveAddress())
      .signingPublicKey(account1KeyPair.publicKey())
      .sequence(account1Info.accountData().sequence())
      .flags(batchFlags)
      .addRawTransactions(
        RawTransactionWrapper.of(innerPayment1),
        RawTransactionWrapper.of(innerPayment2)
      )
      .build();

    // ///////////////
    // Inner Sign (account2 is the inner signer)
    // ///////////////
    final List<BatchSignerWrapper> signerWrappers = Lists.newArrayList(
      BatchSignerWrapper.of(BatchSigner.builder()
        .account(account2KeyPair.publicKey().deriveAddress())
        .signingPublicKey(account2KeyPair.publicKey())
        .transactionSignature(
          signatureService.signInner(
            account2KeyPair.privateKey(), unpricedUnsignedBatch, account2KeyPair.publicKey().deriveAddress()
          ) // <-- `signInner` is crucial here
        )
        .build()
      )
    );

    // ///////////////
    // Outer Sign (account1 is the batch submitter)
    // ///////////////
    final Batch batchWithSigners = Batch.builder().from(unpricedUnsignedBatch)
      .batchSigners(signerWrappers)
      .build();
    final Batch unsignedBatch = ImmutableBatch.copyOf(batchWithSigners).withFee(
      // Priced only once the BatchSigners exist: each batch signature costs one base fee. serializeBatch
      // excludes the outer Fee, so the inner signatures taken above remain valid.
      FeeUtils.computeFee(FeeParams.forBatch(feeResult, batchWithSigners).build()).recommendedFee()
    );

    final SingleSignedTransaction<Batch> signedBatch = signatureService.sign(
      account1KeyPair.privateKey(), unsignedBatch
    );

    // Submit and wait for validation
    final SubmitResult<Batch> result = xrplClient.submit(signedBatch);
    assertTesSuccess(result);
    final TransactionResult<Batch> validatedBatch = this.scanForResult(
      () -> this.getValidatedTransaction(result.transactionResult().hash(), Batch.class)
    );
    assertTesSuccess(validatedBatch);

    // Verify metadata
    verifyBatchMetadata(validatedBatch);

    // Verify the destination account received both payments
    final AccountInfoResult destInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(destinationKeyPair.publicKey().deriveAddress())
    );
    assertThat(destInfo.accountData().balance()).isNotNull();
  }

  // //////////////////////
  // 3. This section tests a Batch transaction with two inner payments where each inner payment transaction is
  // authorized by the same multi-sig account. Each Batch flag is tested over the same test.
  // //////////////////////

  /**
   * Test a batch transaction where both inner transactions are from the same multi-sig account.
   */
  @Test
  void batchWithInnerMultiSigOuterMultiSigSame() throws JsonRpcClientErrorException, JsonProcessingException {
    // Create accounts: one multi-sig account owner, two signers (signer1 and signer2), and two destinations
    final KeyPair account1KeyPair = createRandomAccountEd25519();
    final KeyPair account1Signer1KeyPair = createRandomAccountEd25519();
    final KeyPair account2Signer1KeyPair = createRandomAccountEd25519();
    final KeyPair destination1KeyPair = createRandomAccountEd25519();
    final KeyPair destination2KeyPair = createRandomAccountEd25519();

    batchWithInnerMultiSigOuterMultiSigSameHelper(
      account1KeyPair, account1Signer1KeyPair, account2Signer1KeyPair, destination1KeyPair, destination2KeyPair,
      BatchFlags.ofAllOrNothing()
    );
    batchWithInnerMultiSigOuterMultiSigSameHelper(
      account1KeyPair, account1Signer1KeyPair, account2Signer1KeyPair, destination1KeyPair, destination2KeyPair,
      BatchFlags.ofOnlyOne()
    );
    batchWithInnerMultiSigOuterMultiSigSameHelper(
      account1KeyPair, account1Signer1KeyPair, account2Signer1KeyPair, destination1KeyPair, destination2KeyPair,
      BatchFlags.ofIndependent()
    );
    batchWithInnerMultiSigOuterMultiSigSameHelper(
      account1KeyPair, account1Signer1KeyPair, account2Signer1KeyPair, destination1KeyPair, destination2KeyPair,
      BatchFlags.ofUntilFailure()
    );
  }

  /**
   * Helper to a batch transaction where both inner transactions are from the same multi-sig account with the specified
   * flags.
   */
  private void batchWithInnerMultiSigOuterMultiSigSameHelper(
    final KeyPair account1KeyPair,
    final KeyPair account1Signer1KeyPair,
    final KeyPair account1Signer2KeyPair,
    final KeyPair destination1KeyPair,
    final KeyPair destination2KeyPair,
    final BatchFlags batchFlags
  ) throws JsonRpcClientErrorException, JsonProcessingException {
    Objects.requireNonNull(account1KeyPair);
    Objects.requireNonNull(account1Signer1KeyPair);
    Objects.requireNonNull(account1Signer2KeyPair);
    Objects.requireNonNull(destination1KeyPair);
    Objects.requireNonNull(destination2KeyPair);
    Objects.requireNonNull(batchFlags);

    FeeResult feeResult = xrplClient.fee();

    final AccountInfoResult account1Result = this.setupMultiSigAccount(
      account1KeyPair, account1Signer1KeyPair, account1Signer2KeyPair
    );

    final Payment innerPayment1 = createInnerPayment(
      account1KeyPair.publicKey().deriveAddress(),
      account1Result.accountData().sequence().plus(UnsignedInteger.ONE),
      destination1KeyPair.publicKey().deriveAddress(),
      10000
    );
    // Create inner payment from account2
    final Payment innerPayment2 = createInnerPayment(
      account1KeyPair.publicKey().deriveAddress(),
      account1Result.accountData().sequence().plus(UnsignedInteger.valueOf(2)),
      destination2KeyPair.publicKey().deriveAddress(),
      20000
    );

    // Build the Batch transaction with Independent mode
    Batch unpricedUnsignedBatch = Batch.builder()
      .account(account1KeyPair.publicKey().deriveAddress())
      .sequence(account1Result.accountData().sequence())
      .flags(batchFlags)
      .addRawTransactions(
        RawTransactionWrapper.of(innerPayment1),
        RawTransactionWrapper.of(innerPayment2)
      )
      .build();

    // Every inner belongs to the outer account, so there are no BatchSigners to collect and the Batch can be priced
    // straight away.
    Batch unsignedBatch = ImmutableBatch.copyOf(unpricedUnsignedBatch).withFee(
      FeeUtils.computeFee(FeeParams.forBatch(feeResult, unpricedUnsignedBatch)
        .signersCount(UnsignedInteger.valueOf(2))
        .build()).recommendedFee()
    );

    // ///////////////
    // Outer MultiSign (account1Signer1 and account1Signer2 are the outer multi-signers)
    // ///////////////

    Set<Signer> signers = Lists.newArrayList(account1Signer1KeyPair, account1Signer2KeyPair).stream()
      .map(keyPair -> {
        Signature signature = signatureService.multiSign(keyPair.privateKey(), unsignedBatch);
        return Signer.builder()
          .signingPublicKey(keyPair.publicKey())
          .transactionSignature(signature)
          .build();
      })
      .collect(Collectors.toSet());

    MultiSignedTransaction<Batch> multiSignedBatch = MultiSignedTransaction.<Batch>builder()
      .unsignedTransaction(unsignedBatch)
      .signerSet(signers)
      .build();

    // Submit and wait for validation
    SubmitMultiSignedResult<Batch> result = xrplClient.submitMultisigned(multiSignedBatch);
    assertTesSuccess(result);
    TransactionResult<Batch> validatedBatch = this.scanForResult(
      () -> this.getValidatedTransaction(result.transactionResult().hash(), Batch.class)
    );
    assertTesSuccess(validatedBatch);

    // Verify metadata
    verifyBatchMetadata(validatedBatch);

    // Verify destination accounts received the payments
    AccountInfoResult dest1Info = this.scanForResult(
      () -> this.getValidatedAccountInfo(destination1KeyPair.publicKey().deriveAddress())
    );
    AccountInfoResult dest2Info = this.scanForResult(
      () -> this.getValidatedAccountInfo(destination2KeyPair.publicKey().deriveAddress())
    );

    assertThat(dest1Info.accountData().balance()).isNotNull();
    assertThat(dest2Info.accountData().balance()).isNotNull();
  }

  // //////////////////////
  // 4. This section tests a Batch transaction with two inner payments where each inner payment transaction is
  // authorized by a different multi-sig account. Each Batch flag is tested over the same test.
  // //////////////////////

  /**
   * Test a batch transaction where inner transactions are from different multi-sig accounts.
   */
  @Test
  void batchWithInnerMultiSigOuterMultiSigDifferent() throws JsonRpcClientErrorException, JsonProcessingException {
    // Create two multi-sig accounts, each with their own signers
    final KeyPair account1KeyPair = createRandomAccountEd25519();
    final KeyPair account1Signer1KeyPair = createRandomAccountEd25519();
    final KeyPair account1Signer2KeyPaid = createRandomAccountEd25519();

    final KeyPair account2KeyPair = createRandomAccountEd25519();
    final KeyPair account2Signer1KeyPair = createRandomAccountEd25519();
    final KeyPair account2Signer2KeyPair = createRandomAccountEd25519();

    final KeyPair destinationKeyPair = createRandomAccountEd25519();

    batchWithInnerMultiSigOuterMultiSigDifferentHelper(
      account1KeyPair, account1Signer1KeyPair, account1Signer2KeyPaid,
      account2KeyPair, account2Signer1KeyPair, account2Signer2KeyPair,
      destinationKeyPair,
      BatchFlags.ofAllOrNothing()
    );
    batchWithInnerMultiSigOuterMultiSigDifferentHelper(
      account1KeyPair, account1Signer1KeyPair, account1Signer2KeyPaid,
      account2KeyPair, account2Signer1KeyPair, account2Signer2KeyPair,
      destinationKeyPair,
      BatchFlags.ofOnlyOne()
    );
    batchWithInnerMultiSigOuterMultiSigDifferentHelper(
      account1KeyPair, account1Signer1KeyPair, account1Signer2KeyPaid,
      account2KeyPair, account2Signer1KeyPair, account2Signer2KeyPair,
      destinationKeyPair,
      BatchFlags.ofUntilFailure()
    );
    batchWithInnerMultiSigOuterMultiSigDifferentHelper(
      account1KeyPair, account1Signer1KeyPair, account1Signer2KeyPaid,
      account2KeyPair, account2Signer1KeyPair, account2Signer2KeyPair,
      destinationKeyPair,
      BatchFlags.ofIndependent()
    );
  }

  /**
   * Test a batch transaction where inner transactions are from different multi-sig accounts with the specified Batch
   * flag.
   */
  private void batchWithInnerMultiSigOuterMultiSigDifferentHelper(
    final KeyPair account1KeyPair,
    final KeyPair account1Signer1KeyPair,
    final KeyPair account1Signer2KeyPair,
    final KeyPair account2KeyPair,
    final KeyPair account2Signer1KeyPair,
    final KeyPair account2Signer2KeyPair,
    final KeyPair destinationKeyPair,
    final BatchFlags batchFlags
  ) throws JsonRpcClientErrorException, JsonProcessingException {
    Objects.requireNonNull(account1KeyPair);
    Objects.requireNonNull(account1Signer1KeyPair);
    Objects.requireNonNull(account1Signer2KeyPair);
    Objects.requireNonNull(account2KeyPair);
    Objects.requireNonNull(account2Signer1KeyPair);
    Objects.requireNonNull(account2Signer2KeyPair);
    Objects.requireNonNull(destinationKeyPair);
    Objects.requireNonNull(batchFlags);

    final FeeResult feeResult = xrplClient.fee();

    final AccountInfoResult account1Result = setupMultiSigAccount(
      account1KeyPair, account1Signer1KeyPair, account1Signer2KeyPair
    );

    final AccountInfoResult account2Result = setupMultiSigAccount(
      account2KeyPair, account2Signer1KeyPair, account2Signer2KeyPair
    );

    // Create inner payment from account1
    final Payment innerPayment1 = createInnerPayment(
      account1KeyPair.publicKey().deriveAddress(),
      account1Result.accountData().sequence(),
      destinationKeyPair.publicKey().deriveAddress(),
      10000
    );
    // Create inner payment from account2
    final Payment innerPayment2 = createInnerPayment(
      account2KeyPair.publicKey().deriveAddress(),
      account2Result.accountData().sequence(),
      destinationKeyPair.publicKey().deriveAddress(),
      20000
    );

    // Build the Batch transaction - account1 is the batch submitter
    Batch unpricedUnsignedBatch = Batch.builder()
      .account(account1KeyPair.publicKey().deriveAddress())
      .sequence(account1Result.accountData().sequence())
      .flags(batchFlags)
      .addRawTransactions(
        RawTransactionWrapper.of(innerPayment1),
        RawTransactionWrapper.of(innerPayment2)
      )
      .build();


    // ///////////////
    // Inner Multisign (account2Signer1 and account2Signer2 are the inner multi-signers)
    // ///////////////

    final Address account2BatchSignerAddress = account2KeyPair.publicKey().deriveAddress();
    final List<SignerWrapper> innerSignerWrappers = Lists.newArrayList(account2Signer1KeyPair, account2Signer2KeyPair)
      .stream()
      .map(keyPair -> {
        final PublicKey signingPublicKey = signatureService.derivePublicKey(keyPair.privateKey());
        final Signer signer = Signer.builder()
          .signingPublicKey(signingPublicKey)
          .transactionSignature(
            signatureService.multiSignInner(keyPair.privateKey(), unpricedUnsignedBatch, account2BatchSignerAddress))
          .build();
        return SignerWrapper.of(signer);
      })
      .collect(Collectors.toList());

    // ///////////////
    // Outer Multisign (account1Signer1 and account1Signer2 are the outer multi-signers)
    // ///////////////

    final Batch batchWithSigners = Batch.builder()
      .from(unpricedUnsignedBatch)
      .batchSigners(
        Lists.newArrayList(
          BatchSignerWrapper.of(BatchSigner.builder()
            .account(account2KeyPair.publicKey().deriveAddress())
            .signers(innerSignerWrappers)
            .build()
          )))
      .build();
    final Batch unsignedBatchWithInnerBatchSigner = ImmutableBatch.copyOf(batchWithSigners).withFee(
      // Priced only once the BatchSigners exist: each batch signature costs one base fee. serializeBatch
      // excludes the outer Fee, so the inner signatures taken above remain valid.
      FeeUtils.computeFee(FeeParams.forBatch(feeResult, batchWithSigners)
        .signersCount(UnsignedInteger.valueOf(2))
        .build()).recommendedFee()
    );

    // Sign the outer batch transaction (account1 is the batch submitter)
    final Signature signedOuterBatchBySigner1 = signatureService.multiSign(
      account1Signer1KeyPair.privateKey(),
      unsignedBatchWithInnerBatchSigner
    );

    final Signature signedOuterBatchBySigner21 = signatureService.multiSign(
      account1Signer2KeyPair.privateKey(),
      unsignedBatchWithInnerBatchSigner
    );

    // Sort outer signers by account address (required by XRPL)
    final List<Signer> outerMultiSigners = Lists.newArrayList(
      Signer.builder()
        // account is derived from the signing public key
        .signingPublicKey(account1Signer1KeyPair.publicKey())
        .transactionSignature(signedOuterBatchBySigner1)
        .build(),
      Signer.builder()
        // account is derived from the signing public key
        .signingPublicKey(account1Signer2KeyPair.publicKey())
        .transactionSignature(signedOuterBatchBySigner21)
        .build()
    );

    final MultiSignedTransaction<Batch> multiSignedBatch = MultiSignedTransaction.<Batch>builder()
      .unsignedTransaction(unsignedBatchWithInnerBatchSigner)
      .signerSet(outerMultiSigners)
      .build();

    // Submit and wait for validation
    final SubmitMultiSignedResult<Batch> result = xrplClient.submitMultisigned(multiSignedBatch);
    assertTesSuccess(result);
    final TransactionResult<Batch> validatedBatch = this.scanForResult(
      () -> this.getValidatedTransaction(result.transactionResult().hash(), Batch.class)
    );
    assertTesSuccess(validatedBatch);

    // Verify metadata
    verifyBatchMetadata(validatedBatch);

    // Verify the destination account received both payments
    final AccountInfoResult destInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(destinationKeyPair.publicKey().deriveAddress())
    );
    assertThat(destInfo.accountData().balance()).isNotNull();
  }

  // //////////////////////
  // 5. This section tests a Batch transaction with two inner payments where each inner payment transaction is
  // authorized by the same multi-sig account, and the outer transaction is from a different single-sig account. Each
  // Batch flag is tested over the same test.
  // //////////////////////

  /**
   * Test a batch transaction where inner transactions are from the same single-sig account, and the outer transaction
   * is from a multi-sig account.
   */
  @Test
  void batchWithInnerMultiSigOuterSingleSig() throws JsonRpcClientErrorException, JsonProcessingException {
    // Create two multi-sig accounts, each with their own signers
    final KeyPair account1KeyPair = createRandomAccountEd25519();
    final KeyPair account1Signer1KeyPair = createRandomAccountEd25519();
    final KeyPair account1Signer2KeyPaid = createRandomAccountEd25519();

    final KeyPair account2KeyPair = createRandomAccountEd25519();

    final KeyPair destinationKeyPair = createRandomAccountEd25519();

    batchWithInnerMultiSigOuterSingleSigHelper(
      account1KeyPair, account1Signer1KeyPair, account1Signer2KeyPaid,
      account2KeyPair,
      destinationKeyPair,
      BatchFlags.ofAllOrNothing()
    );
    batchWithInnerMultiSigOuterSingleSigHelper(
      account1KeyPair, account1Signer1KeyPair, account1Signer2KeyPaid,
      account2KeyPair,
      destinationKeyPair,
      BatchFlags.ofOnlyOne()
    );
    batchWithInnerMultiSigOuterSingleSigHelper(
      account1KeyPair, account1Signer1KeyPair, account1Signer2KeyPaid,
      account2KeyPair,
      destinationKeyPair,
      BatchFlags.ofUntilFailure()
    );
    batchWithInnerMultiSigOuterSingleSigHelper(
      account1KeyPair, account1Signer1KeyPair, account1Signer2KeyPaid,
      account2KeyPair,
      destinationKeyPair,
      BatchFlags.ofIndependent()
    );
  }

  /**
   * Test a batch transaction where the inner transactions are from the same single-sig account with the specified Batch
   * flag.
   */
  private void batchWithInnerMultiSigOuterSingleSigHelper(
    final KeyPair account1KeyPair,
    final KeyPair account1Signer1KeyPair,
    final KeyPair account1Signer2KeyPair,
    final KeyPair account2KeyPair,
    final KeyPair destinationKeyPair,
    final BatchFlags batchFlags
  ) throws JsonRpcClientErrorException, JsonProcessingException {
    Objects.requireNonNull(account1KeyPair);
    Objects.requireNonNull(account1Signer1KeyPair);
    Objects.requireNonNull(account1Signer2KeyPair);
    Objects.requireNonNull(account2KeyPair);
    Objects.requireNonNull(destinationKeyPair);
    Objects.requireNonNull(batchFlags);

    final FeeResult feeResult = xrplClient.fee();

    final AccountInfoResult account1Result = setupMultiSigAccount(
      account1KeyPair, account1Signer1KeyPair, account1Signer2KeyPair
    );

    final AccountInfoResult account2Info = this.scanForResult(
      () -> this.getValidatedAccountInfo(account2KeyPair.publicKey().deriveAddress())
    );

    // Create inner payment from account1
    final Payment innerPayment1 = createInnerPayment(
      account1KeyPair.publicKey().deriveAddress(),
      account1Result.accountData().sequence(),
      destinationKeyPair.publicKey().deriveAddress(),
      10000
    );
    // Create inner payment from account2
    final Payment innerPayment2 = createInnerPayment(
      account2KeyPair.publicKey().deriveAddress(),
      account2Info.accountData().sequence(),
      destinationKeyPair.publicKey().deriveAddress(),
      20000
    );

    // Build the Batch transaction - account1 is the batch submitter
    Batch unpricedUnsignedBatch = Batch.builder()
      .account(account1KeyPair.publicKey().deriveAddress())
      .sequence(account1Result.accountData().sequence())
      .flags(batchFlags)
      .addRawTransactions(
        RawTransactionWrapper.of(innerPayment1),
        RawTransactionWrapper.of(innerPayment2)
      )
      .build();

    // ///////////////
    // Inner Sign (account2 is the inner single-signer)
    // ///////////////

    final List<BatchSignerWrapper> signerWrappers = Lists.newArrayList(
      BatchSignerWrapper.of(BatchSigner.builder()
        .account(account2KeyPair.publicKey().deriveAddress())
        .signingPublicKey(account2KeyPair.publicKey())
        .transactionSignature(
          signatureService.signInner(
            account2KeyPair.privateKey(), unpricedUnsignedBatch, account2KeyPair.publicKey().deriveAddress()
          ) // <-- `signInner` is crucial here
        )
        .build()
      )
    );

    // ///////////////
    // Outer Multisign (account1Signer1 and account1Signer2 are the outer multi-signers)
    // ///////////////

    final Batch batchWithSigners = Batch.builder()
      .from(unpricedUnsignedBatch)
      .batchSigners(signerWrappers)
      .build();
    final Batch unsignedBatchWithInnerBatchSigner = ImmutableBatch.copyOf(batchWithSigners).withFee(
      // Priced only once the BatchSigners exist: each batch signature costs one base fee. serializeBatch
      // excludes the outer Fee, so the inner signatures taken above remain valid.
      FeeUtils.computeFee(FeeParams.forBatch(feeResult, batchWithSigners)
        .signersCount(UnsignedInteger.valueOf(2))
        .build()).recommendedFee()
    );

    // Sign the outer batch transaction (account1 is the batch submitter)
    final Signature signedOuterBatchBySigner1 = signatureService.multiSign(
      account1Signer1KeyPair.privateKey(),
      unsignedBatchWithInnerBatchSigner
    );

    final Signature signedOuterBatchBySigner21 = signatureService.multiSign(
      account1Signer2KeyPair.privateKey(),
      unsignedBatchWithInnerBatchSigner
    );

    // Sort outer signers by account address (required by XRPL)
    final List<Signer> outerMultiSigners = Lists.newArrayList(
      Signer.builder()
        // account is derived from the signing public key
        .signingPublicKey(account1Signer1KeyPair.publicKey())
        .transactionSignature(signedOuterBatchBySigner1)
        .build(),
      Signer.builder()
        // account is derived from the signing public key
        .signingPublicKey(account1Signer2KeyPair.publicKey())
        .transactionSignature(signedOuterBatchBySigner21)
        .build()
    );

    final MultiSignedTransaction<Batch> multiSignedBatch = MultiSignedTransaction.<Batch>builder()
      .unsignedTransaction(unsignedBatchWithInnerBatchSigner)
      .signerSet(outerMultiSigners)
      .build();

    // Submit and wait for validation
    final SubmitMultiSignedResult<Batch> result = xrplClient.submitMultisigned(multiSignedBatch);
    assertTesSuccess(result);
    final TransactionResult<Batch> validatedBatch = this.scanForResult(
      () -> this.getValidatedTransaction(result.transactionResult().hash(), Batch.class)
    );
    assertTesSuccess(validatedBatch);

    // Verify metadata
    verifyBatchMetadata(validatedBatch);

    // Verify the destination account received both payments
    final AccountInfoResult destInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(destinationKeyPair.publicKey().deriveAddress())
    );
    assertThat(destInfo.accountData().balance()).isNotNull();
  }

  // //////////////////////
  // 6. This section tests a Batch transaction with two inner payments where each inner payment transaction is
  // authorized by the same single-sig account, and the outer transaction is authorized by a different multi-sig
  // account. Each Batch flag is tested over the same test.
  // //////////////////////

  /**
   * Test a batch transaction where inner transactions are from different multi-sig accounts.
   */
  @Test
  void batchWithInnerSingleSigOuterMultiSig() throws JsonRpcClientErrorException, JsonProcessingException {
    // Create two multi-sig accounts, each with their own signers
    final KeyPair account1KeyPair = createRandomAccountEd25519();
    final KeyPair account1Signer1KeyPair = createRandomAccountEd25519();
    final KeyPair account1Signer2KeyPaid = createRandomAccountEd25519();

    final KeyPair account2KeyPair = createRandomAccountEd25519();
    final KeyPair account2Signer1KeyPair = createRandomAccountEd25519();
    final KeyPair account2Signer2KeyPair = createRandomAccountEd25519();

    final KeyPair destinationKeyPair = createRandomAccountEd25519();

    batchWithInnerSingleSigOuterMultiSigHelper(
      account1KeyPair, account1Signer1KeyPair, account1Signer2KeyPaid,
      account2KeyPair, account2Signer1KeyPair, account2Signer2KeyPair,
      destinationKeyPair,
      BatchFlags.ofAllOrNothing()
    );
    batchWithInnerSingleSigOuterMultiSigHelper(
      account1KeyPair, account1Signer1KeyPair, account1Signer2KeyPaid,
      account2KeyPair, account2Signer1KeyPair, account2Signer2KeyPair,
      destinationKeyPair,
      BatchFlags.ofOnlyOne()
    );
    batchWithInnerSingleSigOuterMultiSigHelper(
      account1KeyPair, account1Signer1KeyPair, account1Signer2KeyPaid,
      account2KeyPair, account2Signer1KeyPair, account2Signer2KeyPair,
      destinationKeyPair,
      BatchFlags.ofUntilFailure()
    );
    batchWithInnerSingleSigOuterMultiSigHelper(
      account1KeyPair, account1Signer1KeyPair, account1Signer2KeyPaid,
      account2KeyPair, account2Signer1KeyPair, account2Signer2KeyPair,
      destinationKeyPair,
      BatchFlags.ofIndependent()
    );
  }

  /**
   * Test a batch transaction where inner transactions are from different multi-sig accounts with the specified Batch
   * flag.
   */
  private void batchWithInnerSingleSigOuterMultiSigHelper(
    final KeyPair account1KeyPair,
    final KeyPair account1Signer1KeyPair,
    final KeyPair account1Signer2KeyPair,
    final KeyPair account2KeyPair,
    final KeyPair account2Signer1KeyPair,
    final KeyPair account2Signer2KeyPair,
    final KeyPair destinationKeyPair,
    final BatchFlags batchFlags
  ) throws JsonRpcClientErrorException, JsonProcessingException {
    Objects.requireNonNull(account1KeyPair);
    Objects.requireNonNull(account1Signer1KeyPair);
    Objects.requireNonNull(account1Signer2KeyPair);
    Objects.requireNonNull(account2KeyPair);
    Objects.requireNonNull(account2Signer1KeyPair);
    Objects.requireNonNull(account2Signer2KeyPair);
    Objects.requireNonNull(destinationKeyPair);
    Objects.requireNonNull(batchFlags);

    final FeeResult feeResult = xrplClient.fee();

    final AccountInfoResult account1Result = setupMultiSigAccount(
      account1KeyPair, account1Signer1KeyPair, account1Signer2KeyPair
    );

    final AccountInfoResult account2Result = setupMultiSigAccount(
      account2KeyPair, account2Signer1KeyPair, account2Signer2KeyPair
    );

    // Create inner payment from account1
    final Payment innerPayment1 = createInnerPayment(
      account1KeyPair.publicKey().deriveAddress(),
      account1Result.accountData().sequence(),
      destinationKeyPair.publicKey().deriveAddress(),
      10000
    );
    // Create inner payment from account2
    final Payment innerPayment2 = createInnerPayment(
      account2KeyPair.publicKey().deriveAddress(),
      account2Result.accountData().sequence(),
      destinationKeyPair.publicKey().deriveAddress(),
      20000
    );

    // Build the Batch transaction - account1 is the batch submitter
    Batch unpricedUnsignedBatch = Batch.builder()
      .account(account1KeyPair.publicKey().deriveAddress())
      .sequence(account1Result.accountData().sequence())
      .flags(batchFlags)
      .addRawTransactions(
        RawTransactionWrapper.of(innerPayment1),
        RawTransactionWrapper.of(innerPayment2)
      )
      .build();

    // ///////////////
    // Inner Multisign (account2Signer1 and account2Signer2 are the inner multi-signers)
    // ///////////////

    final List<BatchSignerWrapper> innerSignerWrappers = Lists.newArrayList(
      BatchSignerWrapper.of(BatchSigner.builder()
        .account(account2KeyPair.publicKey().deriveAddress())
        .signingPublicKey(account2KeyPair.publicKey())
        .transactionSignature(
          signatureService.signInner(
            account2KeyPair.privateKey(), unpricedUnsignedBatch, account2KeyPair.publicKey().deriveAddress()
          ) // <-- `signInner` is crucial here
        )
        .build()
      )
    );

    // ///////////////
    // Outer Multisign (account1Signer1 and account1Signer2 are the outer multi-signers)
    // ///////////////

    final Batch batchWithSigners = Batch.builder()
      .from(unpricedUnsignedBatch)
      .batchSigners(innerSignerWrappers)
      .build();
    final Batch unsignedBatchWithInnerBatchSigner = ImmutableBatch.copyOf(batchWithSigners).withFee(
      // Priced only once the BatchSigners exist: each batch signature costs one base fee. serializeBatch
      // excludes the outer Fee, so the inner signatures taken above remain valid.
      FeeUtils.computeFee(FeeParams.forBatch(feeResult, batchWithSigners)
        .signersCount(UnsignedInteger.valueOf(2))
        .build()).recommendedFee()
    );

    // Sign the outer batch transaction (account1 is the batch submitter)
    final Signature signedOuterBatchBySigner1 = signatureService.multiSign(
      account1Signer1KeyPair.privateKey(),
      unsignedBatchWithInnerBatchSigner
    );

    final Signature signedOuterBatchBySigner21 = signatureService.multiSign(
      account1Signer2KeyPair.privateKey(),
      unsignedBatchWithInnerBatchSigner
    );

    // Sort outer signers by account address (required by XRPL)
    final List<Signer> outerMultiSigners = Lists.newArrayList(
      Signer.builder()
        // account is derived from the signing public key
        .signingPublicKey(account1Signer1KeyPair.publicKey())
        .transactionSignature(signedOuterBatchBySigner1)
        .build(),
      Signer.builder()
        // account is derived from the signing public key
        .signingPublicKey(account1Signer2KeyPair.publicKey())
        .transactionSignature(signedOuterBatchBySigner21)
        .build()
    );

    final MultiSignedTransaction<Batch> multiSignedBatch = MultiSignedTransaction.<Batch>builder()
      .unsignedTransaction(unsignedBatchWithInnerBatchSigner)
      .signerSet(outerMultiSigners)
      .build();

    // Submit and wait for validation
    final SubmitMultiSignedResult<Batch> result = xrplClient.submitMultisigned(multiSignedBatch);
    assertTesSuccess(result);
    final TransactionResult<Batch> validatedBatch = this.scanForResult(
      () -> this.getValidatedTransaction(result.transactionResult().hash(), Batch.class)
    );
    assertTesSuccess(validatedBatch);

    // Verify metadata
    verifyBatchMetadata(validatedBatch);

    // Verify the destination account received both payments
    final AccountInfoResult destInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(destinationKeyPair.publicKey().deriveAddress())
    );
    assertThat(destInfo.accountData().balance()).isNotNull();
  }

  // //////////////////////
  // 7. This section tests a Batch transaction with two inner payments where each inner payment transaction is
  // authorized by a different single-sig account, and the outer signer is a distinct third single-sig account. Each
  // Batch flag is tested over the same test.
  // //////////////////////

  /**
   * Test a batch transaction where two different single-sig accounts contribute inner transactions and a third account
   * signs the outer batch transaction.
   */
  @Test
  void batchWithTwoDifferentInnerSingleSigsPlusThirdOuterSingleSig()
    throws JsonRpcClientErrorException, JsonProcessingException {
    final KeyPair account1KeyPair = createRandomAccountEd25519();
    final KeyPair account2KeyPair = createRandomAccountEd25519();
    final KeyPair outerSignerKeyPair = createRandomAccountEd25519(); // Third account that signs the outer batch
    final KeyPair destinationKeyPair = createRandomAccountEd25519();

    this.batchWithTwoDifferentInnerSingleSigsPlusThirdOuterSingleSigHelper(
      account1KeyPair, account2KeyPair, outerSignerKeyPair, destinationKeyPair, BatchFlags.ofAllOrNothing()
    );
    this.batchWithTwoDifferentInnerSingleSigsPlusThirdOuterSingleSigHelper(
      account1KeyPair, account2KeyPair, outerSignerKeyPair, destinationKeyPair, BatchFlags.ofOnlyOne()
    );
    this.batchWithTwoDifferentInnerSingleSigsPlusThirdOuterSingleSigHelper(
      account1KeyPair, account2KeyPair, outerSignerKeyPair, destinationKeyPair, BatchFlags.ofUntilFailure()
    );
    this.batchWithTwoDifferentInnerSingleSigsPlusThirdOuterSingleSigHelper(
      account1KeyPair, account2KeyPair, outerSignerKeyPair, destinationKeyPair, BatchFlags.ofIndependent()
    );
  }


  /**
   * Test a batch transaction with Independent mode where two different single-sig accounts contribute inner
   * transactions and a third account signs the outer batch transaction.
   */
  private void batchWithTwoDifferentInnerSingleSigsPlusThirdOuterSingleSigHelper(
    final KeyPair innerSigner1KeyPair,
    final KeyPair innerSigner2KeyPair,
    final KeyPair outerSignerKeyPair,
    final KeyPair destinationKeyPair,
    final BatchFlags batchFlags
  ) throws JsonRpcClientErrorException, JsonProcessingException {
    Objects.requireNonNull(innerSigner1KeyPair);
    Objects.requireNonNull(innerSigner2KeyPair);
    Objects.requireNonNull(outerSignerKeyPair);
    Objects.requireNonNull(destinationKeyPair);
    Objects.requireNonNull(batchFlags);

    final FeeResult feeResult = xrplClient.fee();
    final AccountInfoResult account1InfoResult = this.scanForResult(
      () -> this.getValidatedAccountInfo(innerSigner1KeyPair.publicKey().deriveAddress())
    );
    final AccountInfoResult account2InfoResult = this.scanForResult(
      () -> this.getValidatedAccountInfo(innerSigner2KeyPair.publicKey().deriveAddress())
    );
    final AccountInfoResult outerSignerInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(outerSignerKeyPair.publicKey().deriveAddress())
    );

    // Create inner payment from account1
    final Payment innerPayment1 = createInnerPayment(
      innerSigner1KeyPair.publicKey().deriveAddress(),
      account1InfoResult.accountData().sequence(),
      destinationKeyPair.publicKey().deriveAddress(),
      10000
    );
    // Create inner payment from account2
    final Payment innerPayment2 = createInnerPayment(
      innerSigner2KeyPair.publicKey().deriveAddress(),
      account2InfoResult.accountData().sequence(),
      destinationKeyPair.publicKey().deriveAddress(),
      20000
    );

    // Build the Batch transaction with Independent mode
    final Batch unpricedUnsignedBatch = Batch.builder()
      .account(outerSignerKeyPair.publicKey().deriveAddress())
      .signingPublicKey(outerSignerKeyPair.publicKey())
      .sequence(outerSignerInfo.accountData().sequence())
      .flags(batchFlags) // <-- One crux of the test
      .addRawTransactions(
        RawTransactionWrapper.of(innerPayment1),
        RawTransactionWrapper.of(innerPayment2)
      )
      .build();

    // ///////////////
    // Inner Sign (innerSigner1 and innerSigner2 are the inner signers)
    // ///////////////

    final List<BatchSignerWrapper> signerWrappers = Lists.newArrayList(
      // innerSigner1
      BatchSignerWrapper.of(BatchSigner.builder()
        .account(innerSigner1KeyPair.publicKey().deriveAddress())
        .signingPublicKey(innerSigner1KeyPair.publicKey())
        .transactionSignature(
          signatureService.signInner(
            innerSigner1KeyPair.privateKey(), unpricedUnsignedBatch,
            innerSigner1KeyPair.publicKey().deriveAddress()
          ) // <-- `signInner` is crucial here
        )
        .build()
      ),
      // innerSigner1
      BatchSignerWrapper.of(BatchSigner.builder()
        .account(innerSigner2KeyPair.publicKey().deriveAddress())
        .signingPublicKey(innerSigner2KeyPair.publicKey())
        .transactionSignature(
          signatureService.signInner(
            innerSigner2KeyPair.privateKey(), unpricedUnsignedBatch,
            innerSigner2KeyPair.publicKey().deriveAddress()
          ) // <-- `signInner` is crucial here
        )
        .build()
      )
    );

    // ///////////////
    // Inner Sign (outerSigner is the outer signer)
    // ///////////////

    // Sign the outer batch transaction with the third account
    final Batch batchWithSigners = Batch.builder()
      .from(unpricedUnsignedBatch)
      .batchSigners(signerWrappers)
      .build();
    final Batch unsignedBatch = ImmutableBatch.copyOf(batchWithSigners).withFee(
      // Priced only once the BatchSigners exist: each batch signature costs one base fee. serializeBatch
      // excludes the outer Fee, so the inner signatures taken above remain valid.
      FeeUtils.computeFee(FeeParams.forBatch(feeResult, batchWithSigners).build()).recommendedFee()
    );

    final SingleSignedTransaction<Batch> signedBatch = signatureService.sign(
      outerSignerKeyPair.privateKey(), unsignedBatch
    );

    // Submit and wait for validation
    final SubmitResult<Batch> result = xrplClient.submit(signedBatch);
    assertTesSuccess(result);
    final TransactionResult<Batch> validatedBatch = this.scanForResult(
      () -> this.getValidatedTransaction(result.transactionResult().hash(), Batch.class)
    );
    assertTesSuccess(validatedBatch);

    // Verify metadata
    verifyBatchMetadata(validatedBatch);

    // Verify the destination account received both payments
    final AccountInfoResult destInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(destinationKeyPair.publicKey().deriveAddress())
    );
    assertThat(destInfo.accountData().balance()).isNotNull();
  }

  // //////////////////////
  // 8. This section tests a Batch transaction with two separate multi-sig BatchSigner groups — one for each of two
  // different inner transaction accounts. This specifically exercises encodeForBatchInnerMultiSigning with distinct
  // batchSignerAddress + nestedSignerAddress pairs across two groups.
  // //////////////////////

  /**
   * Test a batch transaction where two different multi-sig accounts each contribute inner transactions, requiring two
   * separate multi-sig BatchSigner groups.
   */
  @Test
  void batchWithTwoMultiSigBatchSignerGroups() throws JsonRpcClientErrorException, JsonProcessingException {
    final KeyPair outerSignerKeyPair = createRandomAccountEd25519();
    final KeyPair account1KeyPair = createRandomAccountEd25519();
    final KeyPair account1Signer1KeyPair = createRandomAccountEd25519();
    final KeyPair account1Signer2KeyPair = createRandomAccountEd25519();
    final KeyPair account2KeyPair = createRandomAccountEd25519();
    final KeyPair account2Signer1KeyPair = createRandomAccountEd25519();
    final KeyPair account2Signer2KeyPair = createRandomAccountEd25519();
    final KeyPair destinationKeyPair = createRandomAccountEd25519();

    batchWithTwoMultiSigBatchSignerGroupsHelper(
      outerSignerKeyPair,
      account1KeyPair, account1Signer1KeyPair, account1Signer2KeyPair,
      account2KeyPair, account2Signer1KeyPair, account2Signer2KeyPair,
      destinationKeyPair, BatchFlags.ofAllOrNothing()
    );
    batchWithTwoMultiSigBatchSignerGroupsHelper(
      outerSignerKeyPair,
      account1KeyPair, account1Signer1KeyPair, account1Signer2KeyPair,
      account2KeyPair, account2Signer1KeyPair, account2Signer2KeyPair,
      destinationKeyPair, BatchFlags.ofOnlyOne()
    );
    batchWithTwoMultiSigBatchSignerGroupsHelper(
      outerSignerKeyPair,
      account1KeyPair, account1Signer1KeyPair, account1Signer2KeyPair,
      account2KeyPair, account2Signer1KeyPair, account2Signer2KeyPair,
      destinationKeyPair, BatchFlags.ofUntilFailure()
    );
    batchWithTwoMultiSigBatchSignerGroupsHelper(
      outerSignerKeyPair,
      account1KeyPair, account1Signer1KeyPair, account1Signer2KeyPair,
      account2KeyPair, account2Signer1KeyPair, account2Signer2KeyPair,
      destinationKeyPair, BatchFlags.ofIndependent()
    );
  }

  /**
   * Helper for a batch transaction where two different multi-sig accounts each contribute inner transactions with two
   * separate multi-sig BatchSigner groups.
   */
  private void batchWithTwoMultiSigBatchSignerGroupsHelper(
    final KeyPair outerSignerKeyPair,
    final KeyPair account1KeyPair,
    final KeyPair account1Signer1KeyPair,
    final KeyPair account1Signer2KeyPair,
    final KeyPair account2KeyPair,
    final KeyPair account2Signer1KeyPair,
    final KeyPair account2Signer2KeyPair,
    final KeyPair destinationKeyPair,
    final BatchFlags batchFlags
  ) throws JsonRpcClientErrorException, JsonProcessingException {
    Objects.requireNonNull(outerSignerKeyPair);
    Objects.requireNonNull(account1KeyPair);
    Objects.requireNonNull(account1Signer1KeyPair);
    Objects.requireNonNull(account1Signer2KeyPair);
    Objects.requireNonNull(account2KeyPair);
    Objects.requireNonNull(account2Signer1KeyPair);
    Objects.requireNonNull(account2Signer2KeyPair);
    Objects.requireNonNull(destinationKeyPair);
    Objects.requireNonNull(batchFlags);

    final FeeResult feeResult = xrplClient.fee();

    final AccountInfoResult account1Result = setupMultiSigAccount(
      account1KeyPair, account1Signer1KeyPair, account1Signer2KeyPair
    );
    final AccountInfoResult account2Result = setupMultiSigAccount(
      account2KeyPair, account2Signer1KeyPair, account2Signer2KeyPair
    );
    final AccountInfoResult outerSignerInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(outerSignerKeyPair.publicKey().deriveAddress())
    );

    // Create inner payment from account1
    final Payment innerPayment1 = createInnerPayment(
      account1KeyPair.publicKey().deriveAddress(),
      account1Result.accountData().sequence(),
      destinationKeyPair.publicKey().deriveAddress(),
      10000
    );
    // Create inner payment from account2
    final Payment innerPayment2 = createInnerPayment(
      account2KeyPair.publicKey().deriveAddress(),
      account2Result.accountData().sequence(),
      destinationKeyPair.publicKey().deriveAddress(),
      20000
    );

    // Build the Batch transaction - outerSigner is the batch submitter (no inner transactions)
    final Batch unpricedUnsignedBatch = Batch.builder()
      .account(outerSignerKeyPair.publicKey().deriveAddress())
      .signingPublicKey(outerSignerKeyPair.publicKey())
      .sequence(outerSignerInfo.accountData().sequence())
      .flags(batchFlags)
      .addRawTransactions(
        RawTransactionWrapper.of(innerPayment1),
        RawTransactionWrapper.of(innerPayment2)
      )
      .build();


    // ///////////////
    // Inner Multisign - BatchSigner Group 1 (account1Signer1 and account1Signer2 sign for account1)
    // ///////////////

    final Address account1BatchSignerAddress = account1KeyPair.publicKey().deriveAddress();
    final List<SignerWrapper> account1InnerSignerWrappers = Lists.newArrayList(
        account1Signer1KeyPair, account1Signer2KeyPair
      ).stream()
      .map(keyPair -> {
        final PublicKey signingPublicKey = signatureService.derivePublicKey(keyPair.privateKey());
        final Signer signer = Signer.builder()
          .signingPublicKey(signingPublicKey)
          .transactionSignature(
            signatureService.multiSignInner(keyPair.privateKey(), unpricedUnsignedBatch, account1BatchSignerAddress)
          )
          .build();
        return SignerWrapper.of(signer);
      })
      .collect(Collectors.toList());

    // ///////////////
    // Inner Multisign - BatchSigner Group 2 (account2Signer1 and account2Signer2 sign for account2)
    // ///////////////

    final Address account2BatchSignerAddress = account2KeyPair.publicKey().deriveAddress();
    final List<SignerWrapper> account2InnerSignerWrappers = Lists.newArrayList(
        account2Signer1KeyPair, account2Signer2KeyPair
      ).stream()
      .map(keyPair -> {
        final PublicKey signingPublicKey = signatureService.derivePublicKey(keyPair.privateKey());
        final Signer signer = Signer.builder()
          .signingPublicKey(signingPublicKey)
          .transactionSignature(
            signatureService.multiSignInner(keyPair.privateKey(), unpricedUnsignedBatch, account2BatchSignerAddress)
          )
          .build();
        return SignerWrapper.of(signer);
      })
      .collect(Collectors.toList());

    // Build the final batch with both BatchSigner groups
    final Batch batchWithBatchSigners = Batch.builder()
      .from(unpricedUnsignedBatch)
      .batchSigners(Lists.newArrayList(
        BatchSignerWrapper.of(BatchSigner.builder()
          .account(account1BatchSignerAddress)
          .signers(account1InnerSignerWrappers)
          .build()
        ),
        BatchSignerWrapper.of(BatchSigner.builder()
          .account(account2BatchSignerAddress)
          .signers(account2InnerSignerWrappers)
          .build()
        )
      ))
      .build();

    final Batch pricedBatchWithBatchSigners = ImmutableBatch.copyOf(batchWithBatchSigners).withFee(
      // Priced only once the BatchSigners exist: each batch signature costs one base fee. serializeBatch
      // excludes the outer Fee, so the inner signatures taken above remain valid.
      FeeUtils.computeFee(FeeParams.forBatch(feeResult, batchWithBatchSigners).build()).recommendedFee()
    );

    // ///////////////
    // Outer Sign (outerSigner single-signs the full batch with both BatchSigner groups)
    // ///////////////

    final SingleSignedTransaction<Batch> signedBatch = signatureService.sign(
      outerSignerKeyPair.privateKey(), pricedBatchWithBatchSigners
    );

    // Submit and wait for validation
    final SubmitResult<Batch> result = xrplClient.submit(signedBatch);
    assertTesSuccess(result);
    final TransactionResult<Batch> validatedBatch = this.scanForResult(
      () -> this.getValidatedTransaction(result.transactionResult().hash(), Batch.class)
    );
    assertTesSuccess(validatedBatch);

    // Verify metadata
    verifyBatchMetadata(validatedBatch);

    // Verify the destination account received both payments
    final AccountInfoResult destInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(destinationKeyPair.publicKey().deriveAddress())
    );
    assertThat(destInfo.accountData().balance()).isNotNull();
  }

  // //////////////////////
  // 8b. This section tests a Batch transaction whose outer account is also a member of an inner account's SignerList,
  // and therefore appears inside that inner account's multi-signed BatchSigner (as a nested Signer). XLS-56 §2.3
  // (BatchSigners item 2) only forbids the outer account from being a BatchSigner `Account`; xrpld permits it as a
  // nested co-signer of a different BatchSigner. This shape has been validated on Testnet.
  // //////////////////////

  /**
   * Test a batch transaction where the outer account is one of the nested multi-signers of another account's
   * BatchSigner.
   */
  @Test
  void batchWithOuterAccountAsNestedSignerOfInnerBatchSigner()
    throws JsonRpcClientErrorException, JsonProcessingException {
    final KeyPair outerKeyPair = createRandomAccountEd25519();
    final KeyPair innerAccountKeyPair = createRandomAccountEd25519();
    final KeyPair innerAccountOtherSignerKeyPair = createRandomAccountEd25519();
    final KeyPair destinationKeyPair = createRandomAccountEd25519();

    batchWithOuterAccountAsNestedSignerOfInnerBatchSignerHelper(
      outerKeyPair, innerAccountKeyPair, innerAccountOtherSignerKeyPair, destinationKeyPair,
      BatchFlags.ofAllOrNothing()
    );
    batchWithOuterAccountAsNestedSignerOfInnerBatchSignerHelper(
      outerKeyPair, innerAccountKeyPair, innerAccountOtherSignerKeyPair, destinationKeyPair,
      BatchFlags.ofOnlyOne()
    );
    batchWithOuterAccountAsNestedSignerOfInnerBatchSignerHelper(
      outerKeyPair, innerAccountKeyPair, innerAccountOtherSignerKeyPair, destinationKeyPair,
      BatchFlags.ofUntilFailure()
    );
    batchWithOuterAccountAsNestedSignerOfInnerBatchSignerHelper(
      outerKeyPair, innerAccountKeyPair, innerAccountOtherSignerKeyPair, destinationKeyPair,
      BatchFlags.ofIndependent()
    );
  }

  /**
   * Helper for {@link #batchWithOuterAccountAsNestedSignerOfInnerBatchSigner()}: the outer account single-signs the
   * Batch and also contributes one of the two nested signatures on the inner account's BatchSigner.
   */
  private void batchWithOuterAccountAsNestedSignerOfInnerBatchSignerHelper(
    final KeyPair outerKeyPair,
    final KeyPair innerAccountKeyPair,
    final KeyPair innerAccountOtherSignerKeyPair,
    final KeyPair destinationKeyPair,
    final BatchFlags batchFlags
  ) throws JsonRpcClientErrorException, JsonProcessingException {
    Objects.requireNonNull(outerKeyPair);
    Objects.requireNonNull(innerAccountKeyPair);
    Objects.requireNonNull(innerAccountOtherSignerKeyPair);
    Objects.requireNonNull(destinationKeyPair);
    Objects.requireNonNull(batchFlags);

    final FeeResult feeResult = xrplClient.fee();
    final Address outerAddress = outerKeyPair.publicKey().deriveAddress();
    final Address innerAccountAddress = innerAccountKeyPair.publicKey().deriveAddress();

    // The inner account's SignerList is {outer account, other signer} with quorum 2, so the OUTER account is a
    // required co-signer of the inner account's BatchSigner.
    final AccountInfoResult innerAccountInfo = setupMultiSigAccount(
      innerAccountKeyPair, outerKeyPair, innerAccountOtherSignerKeyPair
    );
    final AccountInfoResult outerInfo = this.scanForResult(() -> this.getValidatedAccountInfo(outerAddress));
    final XrpCurrencyAmount destinationBalanceBefore = this.scanForResult(
      () -> this.getValidatedAccountInfo(destinationKeyPair.publicKey().deriveAddress())
    ).accountData().balance();

    final Payment innerPaymentFromOuter = createInnerPayment(
      outerAddress,
      outerInfo.accountData().sequence().plus(UnsignedInteger.ONE),
      destinationKeyPair.publicKey().deriveAddress(),
      10000
    );
    final Payment innerPaymentFromInnerAccount = createInnerPayment(
      innerAccountAddress,
      innerAccountInfo.accountData().sequence(),
      destinationKeyPair.publicKey().deriveAddress(),
      20000
    );

    final Batch unpricedUnsignedBatch = Batch.builder()
      .account(outerAddress)
      .signingPublicKey(outerKeyPair.publicKey())
      .sequence(outerInfo.accountData().sequence())
      .flags(batchFlags)
      .addRawTransactions(
        RawTransactionWrapper.of(innerPaymentFromOuter),
        RawTransactionWrapper.of(innerPaymentFromInnerAccount)
      )
      .build();

    // ///////////////
    // Inner Multisign: the outer account and the other signer both sign for the inner account.
    // ///////////////

    final List<SignerWrapper> innerAccountSignerWrappers = Lists.newArrayList(
        outerKeyPair, innerAccountOtherSignerKeyPair
      ).stream()
      .map(keyPair -> SignerWrapper.of(Signer.builder()
        .signingPublicKey(keyPair.publicKey())
        .transactionSignature(
          signatureService.multiSignInner(keyPair.privateKey(), unpricedUnsignedBatch, innerAccountAddress)
        )
        .build()))
      .collect(Collectors.toList());

    final Batch batchWithBatchSigners = Batch.builder()
      .from(unpricedUnsignedBatch)
      .batchSigners(Lists.newArrayList(
        BatchSignerWrapper.of(BatchSigner.builder()
          .account(innerAccountAddress)
          .signers(innerAccountSignerWrappers)
          .build())
      ))
      .build();

    // The outer account must appear among the nested signers of the inner account's BatchSigner.
    assertThat(batchWithBatchSigners.batchSigners().get(0).batchSigner().signers())
      .extracting(wrapper -> wrapper.signer().account())
      .contains(outerAddress);

    final Batch pricedBatchWithBatchSigners = ImmutableBatch.copyOf(batchWithBatchSigners).withFee(
      // Priced only once the BatchSigners exist: each batch signature costs one base fee. serializeBatch
      // excludes the outer Fee, so the inner signatures taken above remain valid.
      FeeUtils.computeFee(FeeParams.forBatch(feeResult, batchWithBatchSigners).build()).recommendedFee()
    );

    // ///////////////
    // Outer Sign: the outer account single-signs the full Batch.
    // ///////////////

    final SingleSignedTransaction<Batch> signedBatch = signatureService.sign(
      outerKeyPair.privateKey(), pricedBatchWithBatchSigners
    );

    final SubmitResult<Batch> result = xrplClient.submit(signedBatch);
    assertTesSuccess(result);
    final TransactionResult<Batch> validatedBatch = this.scanForResult(
      () -> this.getValidatedTransaction(result.transactionResult().hash(), Batch.class)
    );
    assertTesSuccess(validatedBatch);
    verifyBatchMetadata(validatedBatch);

    // The validated Batch, as read back from the ledger, still carries the outer account as a nested signer.
    assertThat(validatedBatch.transaction().batchSigners()).hasSize(1);
    assertThat(validatedBatch.transaction().batchSigners().get(0).batchSigner().account())
      .isEqualTo(innerAccountAddress);
    assertThat(validatedBatch.transaction().batchSigners().get(0).batchSigner().signers())
      .extracting(wrapper -> wrapper.signer().account())
      .contains(outerAddress);

    // AllOrNothing, UntilFailure and Independent apply both inner payments (10000 + 20000 drops). OnlyOne stops after
    // the first inner transaction that succeeds, so only the first payment (10000 drops) lands.
    final long expectedDropsReceived = batchFlags.tfOnlyOne() ? 10000 : 30000;
    final XrpCurrencyAmount expectedDestinationBalance =
      destinationBalanceBefore.plus(XrpCurrencyAmount.ofDrops(expectedDropsReceived));
    this.scanForResult(
      () -> this.getValidatedAccountInfo(destinationKeyPair.publicKey().deriveAddress()),
      info -> info.accountData().balance().equals(expectedDestinationBalance)
    );
  }

  // //////////////////////
  // 9. This section tests a Batch transaction with an inner signer whose regular key has changed.
  // //////////////////////

  @Test
  void batchWithRegularKeyChange() throws JsonRpcClientErrorException, JsonProcessingException {
    // Create accounts
    KeyPair account1KeyPair = createRandomAccountEd25519();
    KeyPair account1RegularKeyPair = createRandomAccountEd25519();
    KeyPair outerSignerKeyPair = createRandomAccountEd25519();
    KeyPair destinationKeyPair = createRandomAccountEd25519();

    FeeResult feeResult = xrplClient.fee();

    // Set regular key for account1
    AccountInfoResult account1Info = this.scanForResult(
      () -> this.getValidatedAccountInfo(account1KeyPair.publicKey().deriveAddress())
    );

    SetRegularKey setRegularKey = SetRegularKey.builder()
      .account(account1KeyPair.publicKey().deriveAddress())
      .fee(FeeUtils.computeNetworkFees(feeResult).recommendedFee())
      .sequence(account1Info.accountData().sequence())
      .regularKey(account1RegularKeyPair.publicKey().deriveAddress())
      .signingPublicKey(account1KeyPair.publicKey())
      .build();

    SingleSignedTransaction<SetRegularKey> signedSetRegularKey = signatureService.sign(
      account1KeyPair.privateKey(), setRegularKey
    );
    SubmitResult<SetRegularKey> setRegularKeyResult = xrplClient.submit(signedSetRegularKey);
    assertTesSuccess(setRegularKeyResult);

    this.scanForResult(
      () -> this.getValidatedTransaction(setRegularKeyResult.transactionResult().hash(), SetRegularKey.class)
    );

    // Create inner payments from account1
    AccountInfoResult account1InfoFinal = this.scanForResult(
      () -> this.getValidatedAccountInfo(account1KeyPair.publicKey().deriveAddress())
    );
    AccountInfoResult outerSignerInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(outerSignerKeyPair.publicKey().deriveAddress())
    );

    Payment innerPayment1 = createInnerPayment(
      account1KeyPair.publicKey().deriveAddress(),
      account1InfoFinal.accountData().sequence().plus(UnsignedInteger.ONE),
      destinationKeyPair.publicKey().deriveAddress(),
      10000
    );

    Payment innerPayment2 = createInnerPayment(
      outerSignerKeyPair.publicKey().deriveAddress(),
      outerSignerInfo.accountData().sequence(),
      destinationKeyPair.publicKey().deriveAddress(),
      10000
    );

    // Build Batch
    Batch unpricedUnsignedBatch = Batch.builder()
      .account(outerSignerKeyPair.publicKey().deriveAddress())
      .signingPublicKey(outerSignerKeyPair.publicKey())
      .sequence(outerSignerInfo.accountData().sequence())
      .flags(BatchFlags.ofAllOrNothing())
      .addRawTransactions(RawTransactionWrapper.of(innerPayment1), RawTransactionWrapper.of(innerPayment2))
      .build();

    // Sign inner with regular key - BatchSigner.account is account1's real (master-key) address, even though the
    // signature itself is produced using the regular key's private key.
    List<BatchSignerWrapper> signerWrappers = Lists.newArrayList(
      BatchSignerWrapper.of(BatchSigner.builder()
        .account(account1KeyPair.publicKey().deriveAddress()) // Must specify real XRP Address via account1KeyPair
        .signingPublicKey(account1RegularKeyPair.publicKey()) // <-- Must specify regular public key.
        .transactionSignature(
          signatureService.signInner(
            account1RegularKeyPair.privateKey(), unpricedUnsignedBatch,
            account1KeyPair.publicKey().deriveAddress()
          )
        )
        .build()
      )
    );

    // Sign outer
    Batch batchWithSigners = Batch.builder().from(unpricedUnsignedBatch).batchSigners(signerWrappers).build();
    Batch unsignedBatch = ImmutableBatch.copyOf(batchWithSigners).withFee(
      // Priced only once the BatchSigners exist: each batch signature costs one base fee. serializeBatch
      // excludes the outer Fee, so the inner signatures taken above remain valid.
      FeeUtils.computeFee(FeeParams.forBatch(feeResult, batchWithSigners).build()).recommendedFee()
    );

    SingleSignedTransaction<Batch> signedBatch = signatureService.sign(
      outerSignerKeyPair.privateKey(), unsignedBatch
    );

    // Submit and verify
    SubmitResult<Batch> result = xrplClient.submit(signedBatch);
    assertTesSuccess(result);
    TransactionResult<Batch> validatedBatch = this.scanForResult(
      () -> this.getValidatedTransaction(result.transactionResult().hash(), Batch.class)
    );
    assertTesSuccess(validatedBatch);

    final Address account1Address = account1KeyPair.publicKey().deriveAddress();
    final Address account1RegaulrAddress = account1RegularKeyPair.publicKey().deriveAddress();

    // Verify BatchSigner account doesn't match the inner transaction address
    final Address actualBatchSignerAccount = validatedBatch.transaction().batchSigners().get(0).batchSigner().account();
    assertThat(actualBatchSignerAccount).isNotEqualTo(account1RegaulrAddress);
    assertThat(actualBatchSignerAccount).isEqualTo(account1Address);

    // Validate Signing PublicKeys
    assertThat(validatedBatch.transaction().signingPublicKey()).isEqualTo(outerSignerKeyPair.publicKey());
    validatedBatch.transaction().batchSigners().get(0).batchSigner().signingPublicKey()
      .map(publicKey -> {
        assertThat(publicKey).isEqualTo(account1RegularKeyPair.publicKey());
        return publicKey;
      })
      .orElseThrow(() -> new RuntimeException("Signing public key is missing."));

    verifyBatchMetadata(validatedBatch);
  }

  // //////////////////////
  // 10. This section tests the interplay between Batch transactions and Tickets (XLS-0056 V1_1, see
  // https://github.com/XRPLF/XRPL-Standards/pull/563/changes). Sequence and TicketSequence are mutually exclusive
  // on both the outer Batch transaction and each inner transaction (temSEQ_AND_TICKET). Also, when the outer
  // transaction's Sequence is 0 (i.e. it was submitted via a Ticket), the BatchSigner signing payload must bind to
  // the outer transaction's TicketSequence instead (see XrplBinaryCodec#buildBatchSigningPayload).
  // //////////////////////

  /**
   * Test a single-account batch transaction where the outer Batch transaction itself is submitted using a Ticket
   * (TicketSequence) instead of a Sequence number.
   */
  @Test
  void batchWithOuterTicketSequence() throws JsonRpcClientErrorException, JsonProcessingException {
    final KeyPair sourceKeyPair = createRandomAccountEd25519();
    final KeyPair destination1KeyPair = createRandomAccountEd25519();
    final KeyPair destination2KeyPair = createRandomAccountEd25519();

    final FeeResult feeResult = xrplClient.fee();
    final UnsignedInteger ticketSequence = createTicket(sourceKeyPair, feeResult);

    final AccountInfoResult sourceAccountInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(sourceKeyPair.publicKey().deriveAddress())
    );

    // The outer Batch tx doesn't consume a Sequence (it uses a Ticket instead), so the first inner payment can use
    // the account's current (next-available) Sequence.
    final Payment innerPayment1 = createInnerPayment(
      sourceKeyPair.publicKey().deriveAddress(),
      sourceAccountInfo.accountData().sequence(),
      destination1KeyPair.publicKey().deriveAddress(),
      10000
    );
    final Payment innerPayment2 = createInnerPayment(
      sourceKeyPair.publicKey().deriveAddress(),
      sourceAccountInfo.accountData().sequence().plus(UnsignedInteger.ONE),
      destination2KeyPair.publicKey().deriveAddress(),
      20000
    );

    // Build the Batch transaction, submitted via a Ticket instead of a Sequence (Sequence defaults to 0).
    final Batch unpricedUnsignedBatch = Batch.builder()
      .account(sourceKeyPair.publicKey().deriveAddress())
      .signingPublicKey(sourceKeyPair.publicKey())
      .ticketSequence(ticketSequence) // <-- outer Batch tx uses a Ticket, not a Sequence
      .flags(BatchFlags.ofAllOrNothing())
      .addRawTransactions(
        RawTransactionWrapper.of(innerPayment1),
        RawTransactionWrapper.of(innerPayment2)
      )
      .build();

    final Batch unsignedBatch = ImmutableBatch.copyOf(unpricedUnsignedBatch).withFee(
      FeeUtils.computeFee(FeeParams.forBatch(feeResult, unpricedUnsignedBatch).build()).recommendedFee()
    );

    assertThat(unsignedBatch.sequence()).isEqualTo(UnsignedInteger.ZERO);

    // Only outer needs to be signed because the same account authorizes both inner transactions.
    final SingleSignedTransaction<Batch> signedBatch = signatureService.sign(
      sourceKeyPair.privateKey(), unsignedBatch
    );
    final SubmitResult<Batch> submitResult = xrplClient.submit(signedBatch);
    assertTesSuccess(submitResult);

    final TransactionResult<Batch> validatedBatch = this.scanForResult(
      () -> this.getValidatedTransaction(submitResult.transactionResult().hash(), Batch.class)
    );
    assertTesSuccess(validatedBatch);
    assertThat(validatedBatch.transaction().ticketSequence()).hasValue(ticketSequence);
    assertThat(validatedBatch.transaction().sequence()).isEqualTo(UnsignedInteger.ZERO);

    verifyBatchMetadata(validatedBatch);

    final AccountInfoResult dest1Info = this.scanForResult(
      () -> this.getValidatedAccountInfo(destination1KeyPair.publicKey().deriveAddress())
    );
    final AccountInfoResult dest2Info = this.scanForResult(
      () -> this.getValidatedAccountInfo(destination2KeyPair.publicKey().deriveAddress())
    );
    assertThat(dest1Info.accountData().balance()).isNotNull();
    assertThat(dest2Info.accountData().balance()).isNotNull();
  }

  /**
   * Test a multi-account batch transaction where the outer Batch transaction is submitted via a Ticket (so its Sequence
   * is 0), and a second account contributes an inner transaction authorized via a {@link BatchSignerWrapper}. This
   * specifically exercises the requirement that the BatchSigner's signing payload binds to the outer transaction's
   * TicketSequence (instead of its Sequence, which is 0) — see {@code XrplBinaryCodec#buildBatchSigningPayload}.
   */
  @Test
  void batchWithOuterTicketSequenceAndBatchSigner() throws JsonRpcClientErrorException, JsonProcessingException {
    final KeyPair account1KeyPair = createRandomAccountEd25519();
    final KeyPair account2KeyPair = createRandomAccountEd25519();
    final KeyPair destinationKeyPair = createRandomAccountEd25519();

    final FeeResult feeResult = xrplClient.fee();
    final UnsignedInteger account1TicketSequence = createTicket(account1KeyPair, feeResult);

    final AccountInfoResult account1Info = this.scanForResult(
      () -> this.getValidatedAccountInfo(account1KeyPair.publicKey().deriveAddress())
    );
    final AccountInfoResult account2Info = this.scanForResult(
      () -> this.getValidatedAccountInfo(account2KeyPair.publicKey().deriveAddress())
    );

    // Inner payment from account1 (the batch submitter), which still uses a normal Sequence.
    final Payment innerPayment1 = createInnerPayment(
      account1KeyPair.publicKey().deriveAddress(),
      account1Info.accountData().sequence(),
      destinationKeyPair.publicKey().deriveAddress(),
      10000
    );
    // Inner payment from account2, authorized via a BatchSigner.
    final Payment innerPayment2 = createInnerPayment(
      account2KeyPair.publicKey().deriveAddress(),
      account2Info.accountData().sequence(),
      destinationKeyPair.publicKey().deriveAddress(),
      20000
    );

    // Build the Batch transaction - account1 is the batch submitter, using a Ticket instead of a Sequence.
    final Batch unpricedUnsignedBatch = Batch.builder()
      .account(account1KeyPair.publicKey().deriveAddress())
      .signingPublicKey(account1KeyPair.publicKey())
      .ticketSequence(account1TicketSequence) // <-- outer Batch tx uses a Ticket, not a Sequence
      .flags(BatchFlags.ofAllOrNothing())
      .addRawTransactions(
        RawTransactionWrapper.of(innerPayment1),
        RawTransactionWrapper.of(innerPayment2)
      )
      .build();

    // ///////////////
    // Inner Sign (account2 is the inner signer). Because account1's Sequence is 0 on this outer transaction, the
    // signing payload must bind to account1's TicketSequence instead.
    // ///////////////
    final List<BatchSignerWrapper> signerWrappers = Lists.newArrayList(
      BatchSignerWrapper.of(BatchSigner.builder()
        .account(account2KeyPair.publicKey().deriveAddress())
        .signingPublicKey(account2KeyPair.publicKey())
        .transactionSignature(
          signatureService.signInner(
            account2KeyPair.privateKey(), unpricedUnsignedBatch, account2KeyPair.publicKey().deriveAddress()
          )
        )
        .build()
      )
    );

    // ///////////////
    // Outer Sign (account1 is the batch submitter)
    // ///////////////
    final Batch batchWithSigners =
      Batch.builder().from(unpricedUnsignedBatch).batchSigners(signerWrappers).build();
    final Batch unsignedBatch = ImmutableBatch.copyOf(batchWithSigners).withFee(
      // Priced only once the BatchSigners exist: each batch signature costs one base fee. serializeBatch
      // excludes the outer Fee, so the inner signatures taken above remain valid.
      FeeUtils.computeFee(FeeParams.forBatch(feeResult, batchWithSigners).build()).recommendedFee()
    );

    final SingleSignedTransaction<Batch> signedBatch = signatureService.sign(
      account1KeyPair.privateKey(), unsignedBatch
    );

    final SubmitResult<Batch> result = xrplClient.submit(signedBatch);
    assertTesSuccess(result);
    final TransactionResult<Batch> validatedBatch = this.scanForResult(
      () -> this.getValidatedTransaction(result.transactionResult().hash(), Batch.class)
    );
    assertTesSuccess(validatedBatch);
    assertThat(validatedBatch.transaction().ticketSequence()).hasValue(account1TicketSequence);
    assertThat(validatedBatch.transaction().sequence()).isEqualTo(UnsignedInteger.ZERO);

    verifyBatchMetadata(validatedBatch);

    final AccountInfoResult destInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(destinationKeyPair.publicKey().deriveAddress())
    );
    assertThat(destInfo.accountData().balance()).isNotNull();
  }

  /**
   * Test a single-account batch transaction where one inner {@link Payment} is authorized via a Ticket (TicketSequence)
   * instead of a Sequence number, alongside a second inner {@link Payment} that uses a normal Sequence.
   */
  @Test
  void batchWithInnerTicketSequence() throws JsonRpcClientErrorException, JsonProcessingException {
    final KeyPair sourceKeyPair = createRandomAccountEd25519();
    final KeyPair destination1KeyPair = createRandomAccountEd25519();
    final KeyPair destination2KeyPair = createRandomAccountEd25519();

    final FeeResult feeResult = xrplClient.fee();
    final UnsignedInteger ticketSequence = createTicket(sourceKeyPair, feeResult);

    final AccountInfoResult sourceAccountInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(sourceKeyPair.publicKey().deriveAddress())
    );

    // Inner payment1 is authorized via a Ticket instead of a Sequence.
    final Payment innerPayment1 = Payment.builder()
      .account(sourceKeyPair.publicKey().deriveAddress())
      .sequence(UnsignedInteger.ZERO)
      .ticketSequence(ticketSequence) // <-- inner Payment tx uses a Ticket, not a Sequence
      .destination(destination1KeyPair.publicKey().deriveAddress())
      .amount(XrpCurrencyAmount.ofDrops(10000))
      .flags(PaymentFlags.INNER_BATCH_TXN)
      .build();

    // Inner payment2 uses a normal Sequence. The outer Batch tx below consumes the account's current Sequence, so
    // this inner payment must use the next one (the Ticket used by innerPayment1 doesn't consume a Sequence).
    final Payment innerPayment2 = createInnerPayment(
      sourceKeyPair.publicKey().deriveAddress(),
      sourceAccountInfo.accountData().sequence().plus(UnsignedInteger.ONE),
      destination2KeyPair.publicKey().deriveAddress(),
      20000
    );

    // Build the Batch transaction (outer tx uses a normal Sequence).
    final Batch unpricedBatch = Batch.builder()
      .account(sourceKeyPair.publicKey().deriveAddress())
      .signingPublicKey(sourceKeyPair.publicKey())
      .sequence(sourceAccountInfo.accountData().sequence())
      .flags(BatchFlags.ofAllOrNothing())
      .addRawTransactions(
        RawTransactionWrapper.of(innerPayment1),
        RawTransactionWrapper.of(innerPayment2)
      )
      .build();

    final Batch batch = ImmutableBatch.copyOf(unpricedBatch).withFee(
      FeeUtils.computeFee(FeeParams.forBatch(feeResult, unpricedBatch).build()).recommendedFee()
    );

    // Only outer needs to be signed because the same account authorizes both inner transactions.
    final SingleSignedTransaction<Batch> signedBatch = signatureService.sign(sourceKeyPair.privateKey(), batch);
    final SubmitResult<Batch> submitResult = xrplClient.submit(signedBatch);
    assertTesSuccess(submitResult);

    final TransactionResult<Batch> validatedBatch = this.scanForResult(
      () -> this.getValidatedTransaction(submitResult.transactionResult().hash(), Batch.class)
    );
    assertTesSuccess(validatedBatch);
    verifyBatchMetadata(validatedBatch);

    final AccountInfoResult dest1Info = this.scanForResult(
      () -> this.getValidatedAccountInfo(destination1KeyPair.publicKey().deriveAddress())
    );
    final AccountInfoResult dest2Info = this.scanForResult(
      () -> this.getValidatedAccountInfo(destination2KeyPair.publicKey().deriveAddress())
    );
    assertThat(dest1Info.accountData().balance()).isNotNull();
    assertThat(dest2Info.accountData().balance()).isNotNull();
  }

  // //////////////////////
  // Helper methods to reduce code duplication
  // //////////////////////

  /**
   * Helper method to set up a multi-sig account with two signers.
   *
   * @param accountKeyPair The account to convert to multi-sig
   * @param signer1KeyPair First signer
   * @param signer2KeyPair Second signer
   *
   * @return AccountInfoResult after the signer list is set
   */
  private AccountInfoResult setupMultiSigAccount(
    KeyPair accountKeyPair,
    KeyPair signer1KeyPair,
    KeyPair signer2KeyPair
  ) throws JsonRpcClientErrorException, JsonProcessingException {
    FeeResult feeResult = xrplClient.fee();
    AccountInfoResult accountInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(accountKeyPair.publicKey().deriveAddress())
    );

    SignerListSet signerListSet = SignerListSet.builder()
      .account(accountKeyPair.publicKey().deriveAddress())
      .fee(FeeUtils.computeNetworkFees(feeResult).recommendedFee())
      .sequence(accountInfo.accountData().sequence())
      .signerQuorum(UnsignedInteger.valueOf(2))
      .addSignerEntries(
        SignerEntryWrapper.of(
          SignerEntry.builder()
            .account(signer1KeyPair.publicKey().deriveAddress())
            .signerWeight(UnsignedInteger.ONE)
            .build()
        ),
        SignerEntryWrapper.of(
          SignerEntry.builder()
            .account(signer2KeyPair.publicKey().deriveAddress())
            .signerWeight(UnsignedInteger.ONE)
            .build()
        )
      )
      .signingPublicKey(accountKeyPair.publicKey())
      .build();

    SingleSignedTransaction<SignerListSet> signedSignerListSet = signatureService.sign(
      accountKeyPair.privateKey(), signerListSet
    );
    SubmitResult<SignerListSet> signerListSetResult = xrplClient.submit(signedSignerListSet);
    assertTesSuccess(signerListSetResult);

    // Wait for the signer list to be set
    return scanForResult(
      () -> this.getValidatedAccountInfo(accountKeyPair.publicKey().deriveAddress()),
      infoResult -> infoResult.accountData().signerLists().size() == 1
    );
  }

  /**
   * Helper method to create a single Ticket for the given account and return the resulting Ticket's sequence number.
   *
   * @param keyPair   The {@link KeyPair} of the account that will own the Ticket.
   * @param feeResult The {@link FeeResult} used to determine the appropriate transaction fee for the TicketCreate.
   *
   * @return The {@link UnsignedInteger} ticket sequence number of the newly-created Ticket.
   */
  private UnsignedInteger createTicket(
    final KeyPair keyPair,
    final FeeResult feeResult
  ) throws JsonRpcClientErrorException, JsonProcessingException {
    final AccountInfoResult accountInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(keyPair.publicKey().deriveAddress())
    );

    final TicketCreate ticketCreate = TicketCreate.builder()
      .account(keyPair.publicKey().deriveAddress())
      .sequence(accountInfo.accountData().sequence())
      .fee(FeeUtils.computeNetworkFees(feeResult).recommendedFee())
      .ticketCount(UnsignedInteger.ONE)
      .signingPublicKey(keyPair.publicKey())
      .build();

    final SingleSignedTransaction<TicketCreate> signedTicketCreate = signatureService.sign(
      keyPair.privateKey(), ticketCreate
    );
    final SubmitResult<TicketCreate> ticketCreateResult = xrplClient.submit(signedTicketCreate);
    assertThat(ticketCreateResult.engineResult()).isEqualTo(TransactionResultCodes.TES_SUCCESS);

    this.scanForResult(
      () -> this.getValidatedTransaction(ticketCreateResult.transactionResult().hash(), TicketCreate.class)
    );

    final List<TicketObject> tickets = this.scanForResult(
      () -> this.getValidatedAccountObjects(keyPair.publicKey().deriveAddress(), TicketObject.class),
      result -> !result.isEmpty()
    );

    return tickets.get(0).ticketSequence();
  }

  /**
   * Helper method to create an inner payment for a batch transaction.
   *
   * @param sourceAddress      The source account address
   * @param sequence           The sequence number for the payment
   * @param destinationAddress The destination address
   * @param amount             The amount in drops
   *
   * @return The Payment transaction
   */
  private Payment createInnerPayment(
    Address sourceAddress,
    UnsignedInteger sequence,
    Address destinationAddress,
    long amount
  ) {
    return Payment.builder()
      .account(sourceAddress)
      .sequence(sequence)
      .destination(destinationAddress)
      .amount(XrpCurrencyAmount.ofDrops(amount))
      .flags(PaymentFlags.INNER_BATCH_TXN)
      .build();
  }

  /**
   * Asserts that the specified batch transaction result indicates a successful TES_SUCCESS outcome.
   *
   * @param validatedBatch The result of a batch transaction, represented as a {@link TransactionResult}. This object
   *                       must contain metadata with a transaction result code. Throws an exception if the metadata is
   *                       missing or if the transaction result does not match TES_SUCCESS.
   */
  private void assertTesSuccess(TransactionResult<Batch> validatedBatch) {
    assertThat(validatedBatch.metadata()
      .orElseThrow(() -> new RuntimeException("Metadata is missing."))
      .transactionResult()
    ).isEqualTo(TransactionResultCodes.TES_SUCCESS);
  }

  /**
   * Asserts that the specified batch transaction result indicates a successful TES_SUCCESS outcome.
   *
   * @param validatedBatch The result of a batch transaction, represented as a {@link SubmitResult} of type
   *                       {@link Batch}. This object must contain metadata with a transaction result code. Throws an
   *                       exception if the metadata is missing or if the transaction result does not match
   *                       TES_SUCCESS.
   */
  private void assertTesSuccess(SubmitResult<?> validatedBatch) {
    assertThat(validatedBatch.engineResult()).isEqualTo(TransactionResultCodes.TES_SUCCESS);
  }

  /**
   * Asserts that the given multi-signed batch transaction result indicates a successful TES_SUCCESS outcome.
   *
   * @param validatedBatch The result of a multi-signed batch transaction, represented as a
   *                       {@link SubmitMultiSignedResult} of type {@link Batch}. This object must contain metadata with
   *                       a transaction result code. An exception will be thrown if the metadata is missing or if the
   *                       transaction result code does not match TES_SUCCESS.
   */
  private void assertTesSuccess(SubmitMultiSignedResult<?> validatedBatch) {
    assertThat(validatedBatch.engineResult()).isEqualTo(TransactionResultCodes.TES_SUCCESS);
  }

  /**
   * Creates a batch transaction composed of two inner payment transactions.
   *
   * @param sourceKeyPair   The {@link KeyPair} of the source account initiating the batch transaction.
   * @param feeResult       The {@link FeeResult} used to determine the appropriate transaction fee for the batch.
   * @param accountSequence The sequence number of the source account used for the batch transaction.
   * @param innerPayment1   The first {@link Payment} transaction to be included in the batch.
   * @param innerPayment2   The second {@link Payment} transaction to be included in the batch.
   * @param batchFlags      The {@link BatchFlags} specifying additional settings or behaviors for the batch
   *                        transaction.
   *
   * @return A {@link Batch} object representing the created batch transaction.
   */
  private Batch createBatchTransaction(
    final KeyPair sourceKeyPair, final FeeResult feeResult, final UnsignedInteger accountSequence,
    final Payment innerPayment1, final Payment innerPayment2, final BatchFlags batchFlags
  ) {
    final Batch unpricedBatch = Batch.builder()
      .account(sourceKeyPair.publicKey().deriveAddress())
      .sequence(accountSequence)
      .signingPublicKey(sourceKeyPair.publicKey())
      .flags(batchFlags)
      .addRawTransactions(
        RawTransactionWrapper.of(innerPayment1),
        RawTransactionWrapper.of(innerPayment2)
      )
      .build();

    return ImmutableBatch.copyOf(unpricedBatch).withFee(
      FeeUtils.computeFee(FeeParams.forBatch(feeResult, unpricedBatch).build()).recommendedFee()
    );
  }

  /**
   * Verifies that the batch transaction metadata is properly populated and contains expected data.
   *
   * @param validatedBatch The validated batch transaction result
   */
  private void verifyBatchMetadata(TransactionResult<Batch> validatedBatch) {
    // Verify metadata is present
    assertThat(validatedBatch.metadata()).isPresent();

    TransactionMetadata metadata = validatedBatch.metadata()
      .orElseThrow(() -> new RuntimeException("Metadata is missing."));

    // Verify the transaction result is success
    assertThat(metadata.transactionResult()).isEqualTo(TransactionResultCodes.TES_SUCCESS);

    // Verify the transaction index is set (should be >= 0)
    assertThat(metadata.transactionIndex()).isNotNull();

    // Verify affected nodes are present
    // A batch transaction should affect multiple nodes:
    // - The outer account's AccountRoot (for fee and sequence)
    // - Each inner transaction's source AccountRoot (for sequence)
    // - Each destination AccountRoot (for balance changes)
    assertThat(metadata.affectedNodes()).isNotEmpty();

    // Log metadata details for debugging
    logger.info("Batch transaction metadata - TransactionIndex: {}, AffectedNodes count: {}, TransactionResult: {}",
      metadata.transactionIndex(),
      metadata.affectedNodes().size(),
      metadata.transactionResult()
    );
  }
}
