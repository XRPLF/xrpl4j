package org.xrpl.xrpl4j.tests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.given;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.google.common.collect.Lists;
import com.google.common.primitives.UnsignedInteger;
import com.google.common.primitives.UnsignedLong;
import org.awaitility.Durations;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledIf;
import org.xrpl.xrpl4j.client.JsonRpcClientErrorException;
import org.xrpl.xrpl4j.crypto.keys.KeyPair;
import org.xrpl.xrpl4j.crypto.signing.MultiSignedTransaction;
import org.xrpl.xrpl4j.crypto.signing.Signature;
import org.xrpl.xrpl4j.crypto.signing.SingleSignedTransaction;
import org.xrpl.xrpl4j.model.client.accounts.AccountInfoResult;
import org.xrpl.xrpl4j.model.client.accounts.AccountObjectsRequestParams;
import org.xrpl.xrpl4j.model.client.accounts.AccountObjectsRequestParams.AccountObjectType;
import org.xrpl.xrpl4j.model.client.common.LedgerSpecifier;
import org.xrpl.xrpl4j.model.client.fees.FeeParams;
import org.xrpl.xrpl4j.model.client.fees.FeeResult;
import org.xrpl.xrpl4j.model.client.fees.FeeUtils;
import org.xrpl.xrpl4j.model.client.ledger.LedgerEntryRequestParams;
import org.xrpl.xrpl4j.model.client.ledger.LedgerEntryResult;
import org.xrpl.xrpl4j.model.client.ledger.LoanBrokerLedgerEntryParams;
import org.xrpl.xrpl4j.model.client.ledger.LoanLedgerEntryParams;
import org.xrpl.xrpl4j.model.client.ledger.VaultLedgerEntryParams;
import org.xrpl.xrpl4j.model.client.transactions.SubmitMultiSignedResult;
import org.xrpl.xrpl4j.model.client.transactions.SubmitResult;
import org.xrpl.xrpl4j.model.client.transactions.TransactionResult;
import org.xrpl.xrpl4j.model.flags.LoanManageFlags;
import org.xrpl.xrpl4j.model.flags.LoanPayFlags;
import org.xrpl.xrpl4j.model.immutables.FluentCompareTo;
import org.xrpl.xrpl4j.model.ledger.IouIssue;
import org.xrpl.xrpl4j.model.ledger.Issue;
import org.xrpl.xrpl4j.model.ledger.LedgerObject;
import org.xrpl.xrpl4j.model.ledger.LoanBrokerObject;
import org.xrpl.xrpl4j.model.ledger.LoanObject;
import org.xrpl.xrpl4j.model.ledger.SignerEntry;
import org.xrpl.xrpl4j.model.ledger.SignerEntryWrapper;
import org.xrpl.xrpl4j.model.ledger.VaultObject;
import org.xrpl.xrpl4j.model.transactions.AccountSet;
import org.xrpl.xrpl4j.model.transactions.AccountSet.AccountSetFlag;
import org.xrpl.xrpl4j.model.transactions.Address;
import org.xrpl.xrpl4j.model.transactions.Amount;
import org.xrpl.xrpl4j.model.transactions.CounterpartySignature;
import org.xrpl.xrpl4j.model.transactions.Hash256;
import org.xrpl.xrpl4j.model.transactions.ImmutableLoanSet;
import org.xrpl.xrpl4j.model.transactions.IssuedCurrencyAmount;
import org.xrpl.xrpl4j.model.transactions.LoanBrokerCoverClawback;
import org.xrpl.xrpl4j.model.transactions.LoanBrokerCoverDeposit;
import org.xrpl.xrpl4j.model.transactions.LoanBrokerCoverWithdraw;
import org.xrpl.xrpl4j.model.transactions.LoanBrokerData;
import org.xrpl.xrpl4j.model.transactions.LoanBrokerDelete;
import org.xrpl.xrpl4j.model.transactions.LoanBrokerSet;
import org.xrpl.xrpl4j.model.transactions.LoanData;
import org.xrpl.xrpl4j.model.transactions.LoanDelete;
import org.xrpl.xrpl4j.model.transactions.LoanManage;
import org.xrpl.xrpl4j.model.transactions.LoanPay;
import org.xrpl.xrpl4j.model.transactions.LoanSet;
import org.xrpl.xrpl4j.model.transactions.SetRegularKey;
import org.xrpl.xrpl4j.model.transactions.Signer;
import org.xrpl.xrpl4j.model.transactions.SignerListSet;
import org.xrpl.xrpl4j.model.transactions.TransactionResultCodes;
import org.xrpl.xrpl4j.model.transactions.VaultCreate;
import org.xrpl.xrpl4j.model.transactions.VaultDeposit;
import org.xrpl.xrpl4j.model.transactions.VaultKind;
import org.xrpl.xrpl4j.model.transactions.WithdrawalPolicy;
import org.xrpl.xrpl4j.model.transactions.XrpCurrencyAmount;

import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Integration tests for the Lending Protocol (XLS-66) transactions and ledger objects.
 *
 * <p>Tests exercise the full lifecycle: Vault creation, LoanBroker management,
 * Loan creation (with dual-signing), and payments.</p>
 */
@DisabledIf(value = "shouldNotRun", disabledReason = "LendingProtocolIT only runs on local rippled node and Devnet")
public class LendingProtocolIT extends AbstractIT {

  static boolean shouldNotRun() {
    return System.getProperty("useTestnet") != null ||
      System.getProperty("useClioTestnet") != null;
  }

  // //////////////////////
  // LoanSet counterparty signing tests (XRP vault, broker initiates, borrower is counterparty)
  // //////////////////////

  // //////////////////////
  // Test 1: Broker single-signs, Borrower (counterparty) single-signs
  // //////////////////////

  @Test
  void loanSetWithSingleSignBrokerAndSingleSignCounterparty()
    throws JsonRpcClientErrorException, JsonProcessingException {

    final KeyPair brokerKeyPair = createRandomAccountEd25519();
    final KeyPair borrowerKeyPair = createRandomAccountEd25519();

    final FeeResult feeResult = xrplClient.fee();
    final XrpCurrencyAmount fee = FeeUtils.computeNetworkFees(feeResult).recommendedFee();

    final Hash256 loanBrokerId = setupLoanBrokerAndXrpVault(brokerKeyPair, fee);

    // Build the unsigned base LoanSet transaction
    final AccountInfoResult brokerAccountInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(brokerKeyPair.publicKey().deriveAddress())
    );
    final LoanSet unpricedLoanSet = LoanSet.builder()
      .account(brokerKeyPair.publicKey().deriveAddress())
      .sequence(brokerAccountInfo.accountData().sequence())
      .loanBrokerId(loanBrokerId)
      .principalRequested(Amount.of("1000000"))
      .counterparty(borrowerKeyPair.publicKey().deriveAddress())
      .paymentTotal(UnsignedInteger.valueOf(3))
      .paymentInterval(UnsignedInteger.valueOf(60))
      .signingPublicKey(brokerKeyPair.publicKey())
      .build();

    final LoanSet unsignedLoanSet = ImmutableLoanSet.copyOf(unpricedLoanSet).withFee(
      FeeUtils.computeFee(FeeParams.forLoanSet(feeResult, unpricedLoanSet).build()).recommendedFee()
    );

    // Broker (first-party) single-signs the unsigned transaction
    final SingleSignedTransaction<LoanSet> brokerSigned = signatureService.sign(
      brokerKeyPair.privateKey(), unsignedLoanSet
    );

    // Borrower (counterparty) single-signs the same unsigned transaction
    final Signature counterpartySig = signatureService.counterpartySign(
      borrowerKeyPair.privateKey(), unsignedLoanSet
    );
    final CounterpartySignature counterpartySignature = CounterpartySignature.of(
      borrowerKeyPair.publicKey(), counterpartySig
    );

    // Assemble the final transaction with both signatures
    final LoanSet signedLoanSet = LoanSet.builder().from(unsignedLoanSet)
      .counterpartySignature(counterpartySignature)
      .transactionSignature(brokerSigned.signature())
      .build();

    final LoanSet unsignedWithCounterparty = LoanSet.builder().from(unsignedLoanSet)
      .counterpartySignature(counterpartySignature)
      .build();

    final SingleSignedTransaction<LoanSet> finalTx = SingleSignedTransaction.<LoanSet>builder()
      .unsignedTransaction(unsignedWithCounterparty)
      .signature(brokerSigned.signature())
      .signedTransaction(signedLoanSet)
      .build();

    submitSingleSignedLoanSet(finalTx);
  }

  // //////////////////////
  // Test 1a: Broker single-signs, Borrower (counterparty) single-signs using regular key
  // //////////////////////

  @Test
  void loanSetWithSingleSignBrokerAndRegularKeyCounterparty()
    throws JsonRpcClientErrorException, JsonProcessingException {

    final KeyPair brokerKeyPair = createRandomAccountEd25519();
    final KeyPair borrowerKeyPair = createRandomAccountEd25519();
    final KeyPair borrowerRegularKeyPair = createRandomAccountEd25519();

    final FeeResult feeResult = xrplClient.fee();
    final XrpCurrencyAmount fee = FeeUtils.computeNetworkFees(feeResult).recommendedFee();

    // Set the regular key on the borrower's account
    final AccountInfoResult borrowerAccountInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(borrowerKeyPair.publicKey().deriveAddress())
    );
    final SetRegularKey setRegularKey = SetRegularKey.builder()
      .account(borrowerKeyPair.publicKey().deriveAddress())
      .fee(fee)
      .sequence(borrowerAccountInfo.accountData().sequence())
      .regularKey(borrowerRegularKeyPair.publicKey().deriveAddress())
      .signingPublicKey(borrowerKeyPair.publicKey())
      .build();

    final SingleSignedTransaction<SetRegularKey> signedSetRegularKey = signatureService.sign(
      borrowerKeyPair.privateKey(), setRegularKey
    );
    final SubmitResult<SetRegularKey> setRegularKeyResult = xrplClient.submit(signedSetRegularKey);
    assertThat(setRegularKeyResult.engineResult()).isEqualTo(SUCCESS_STATUS);
    this.scanForResult(
      () -> this.getValidatedAccountInfo(borrowerKeyPair.publicKey().deriveAddress()),
      info -> info.accountData().regularKey()
        .filter(borrowerRegularKeyPair.publicKey().deriveAddress()::equals)
        .isPresent()
    );

    final Hash256 loanBrokerId = setupLoanBrokerAndXrpVault(brokerKeyPair, fee);

    // Build the unsigned base LoanSet transaction
    final AccountInfoResult brokerAccountInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(brokerKeyPair.publicKey().deriveAddress())
    );
    final LoanSet unpricedLoanSet = LoanSet.builder()
      .account(brokerKeyPair.publicKey().deriveAddress())
      .sequence(brokerAccountInfo.accountData().sequence())
      .loanBrokerId(loanBrokerId)
      .principalRequested(Amount.of("1000000"))
      .counterparty(borrowerKeyPair.publicKey().deriveAddress())
      .paymentTotal(UnsignedInteger.valueOf(3))
      .paymentInterval(UnsignedInteger.valueOf(60))
      .signingPublicKey(brokerKeyPair.publicKey())
      .build();

    final LoanSet unsignedLoanSet = ImmutableLoanSet.copyOf(unpricedLoanSet).withFee(
      FeeUtils.computeFee(FeeParams.forLoanSet(feeResult, unpricedLoanSet).build()).recommendedFee()
    );

    // Broker (first-party) single-signs the unsigned transaction
    final SingleSignedTransaction<LoanSet> brokerSigned = signatureService.sign(
      brokerKeyPair.privateKey(), unsignedLoanSet
    );

    // Borrower (counterparty) signs using their regular key
    final Signature counterpartySig = signatureService.counterpartySign(
      borrowerRegularKeyPair.privateKey(), unsignedLoanSet
    );
    final CounterpartySignature counterpartySignature = CounterpartySignature.of(
      borrowerRegularKeyPair.publicKey(), counterpartySig
    );

    // Assemble the final transaction with both signatures
    final LoanSet signedLoanSet = LoanSet.builder().from(unsignedLoanSet)
      .counterpartySignature(counterpartySignature)
      .transactionSignature(brokerSigned.signature())
      .build();

    final LoanSet unsignedWithCounterparty = LoanSet.builder().from(unsignedLoanSet)
      .counterpartySignature(counterpartySignature)
      .build();

    final SingleSignedTransaction<LoanSet> finalTx = SingleSignedTransaction.<LoanSet>builder()
      .unsignedTransaction(unsignedWithCounterparty)
      .signature(brokerSigned.signature())
      .signedTransaction(signedLoanSet)
      .build();

    submitSingleSignedLoanSet(finalTx);
  }

  // //////////////////////
  // Test 2: Broker single-signs, Borrower (counterparty) multi-signs
  // //////////////////////

  @Test
  void loanSetWithSingleSignBrokerAndMultiSignCounterparty()
    throws JsonRpcClientErrorException, JsonProcessingException {

    final KeyPair brokerKeyPair = createRandomAccountEd25519();
    final KeyPair borrowerKeyPair = createRandomAccountEd25519();
    final KeyPair borrowerSigner1KeyPair = createRandomAccountEd25519();
    final KeyPair borrowerSigner2KeyPair = createRandomAccountEd25519();

    final FeeResult feeResult = xrplClient.fee();
    final XrpCurrencyAmount fee = FeeUtils.computeNetworkFees(feeResult).recommendedFee();

    final Hash256 loanBrokerId = setupLoanBrokerAndXrpVault(brokerKeyPair, fee);
    setupSignerList(borrowerKeyPair, borrowerSigner1KeyPair, borrowerSigner2KeyPair, fee);

    // Build the unsigned base LoanSet transaction
    final AccountInfoResult brokerAccountInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(brokerKeyPair.publicKey().deriveAddress())
    );
    final LoanSet unpricedLoanSet = LoanSet.builder()
      .account(brokerKeyPair.publicKey().deriveAddress())
      .sequence(brokerAccountInfo.accountData().sequence())
      .loanBrokerId(loanBrokerId)
      .principalRequested(Amount.of("1000000"))
      .counterparty(borrowerKeyPair.publicKey().deriveAddress())
      .paymentTotal(UnsignedInteger.valueOf(3))
      .paymentInterval(UnsignedInteger.valueOf(60))
      .signingPublicKey(brokerKeyPair.publicKey())
      .build();

    final LoanSet unsignedLoanSet = ImmutableLoanSet.copyOf(unpricedLoanSet).withFee(
      FeeUtils.computeFee(FeeParams.forLoanSet(feeResult, unpricedLoanSet)
        .counterpartySignatureCount(UnsignedInteger.valueOf(2))
        .build()).recommendedFee()
    );

    // Broker (first-party) single-signs the unsigned transaction
    final SingleSignedTransaction<LoanSet> brokerSigned = signatureService.sign(
      brokerKeyPair.privateKey(), unsignedLoanSet
    );

    // Borrower (counterparty) multi-signs the same unsigned transaction
    final Set<Signer> counterpartySigners = Lists.newArrayList(
      borrowerSigner1KeyPair, borrowerSigner2KeyPair
    ).stream().map(signerKeyPair -> Signer.builder()
      .signingPublicKey(signerKeyPair.publicKey())
      .transactionSignature(signatureService.counterpartyMultiSign(signerKeyPair.privateKey(), unsignedLoanSet))
      .build()
    ).collect(Collectors.toSet());

    final CounterpartySignature counterpartySignature = CounterpartySignature.of(counterpartySigners);

    // Assemble the final transaction with both signatures
    final LoanSet signedLoanSet = LoanSet.builder().from(unsignedLoanSet)
      .counterpartySignature(counterpartySignature)
      .transactionSignature(brokerSigned.signature())
      .build();

    final LoanSet unsignedWithCounterparty = LoanSet.builder().from(unsignedLoanSet)
      .counterpartySignature(counterpartySignature)
      .build();

    final SingleSignedTransaction<LoanSet> finalTx = SingleSignedTransaction.<LoanSet>builder()
      .unsignedTransaction(unsignedWithCounterparty)
      .signature(brokerSigned.signature())
      .signedTransaction(signedLoanSet)
      .build();

    submitSingleSignedLoanSet(finalTx);
  }

  // //////////////////////
  // Test 3: Broker multi-signs, Borrower (counterparty) single-signs
  // //////////////////////

  @Test
  void loanSetWithMultiSignBrokerAndSingleSignCounterparty()
    throws JsonRpcClientErrorException, JsonProcessingException {

    final KeyPair brokerKeyPair = createRandomAccountEd25519();
    final KeyPair brokerSigner1KeyPair = createRandomAccountEd25519();
    final KeyPair brokerSigner2KeyPair = createRandomAccountEd25519();
    final KeyPair borrowerKeyPair = createRandomAccountEd25519();

    final FeeResult feeResult = xrplClient.fee();
    final XrpCurrencyAmount fee = FeeUtils.computeNetworkFees(feeResult).recommendedFee();

    final Hash256 loanBrokerId = setupLoanBrokerAndXrpVault(brokerKeyPair, fee);
    setupSignerList(brokerKeyPair, brokerSigner1KeyPair, brokerSigner2KeyPair, fee);

    final AccountInfoResult brokerAccountInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(brokerKeyPair.publicKey().deriveAddress())
    );
    final LoanSet unpricedLoanSet = LoanSet.builder()
      .account(brokerKeyPair.publicKey().deriveAddress())
      .sequence(brokerAccountInfo.accountData().sequence())
      .loanBrokerId(loanBrokerId)
      .principalRequested(Amount.of("1000000"))
      .counterparty(borrowerKeyPair.publicKey().deriveAddress())
      .paymentTotal(UnsignedInteger.valueOf(3))
      .paymentInterval(UnsignedInteger.valueOf(60))
      .build();

    final LoanSet unsignedLoanSet = ImmutableLoanSet.copyOf(unpricedLoanSet).withFee(
      FeeUtils.computeFee(FeeParams.forLoanSet(feeResult, unpricedLoanSet)
        .signersCount(UnsignedInteger.valueOf(2))
        .build()).recommendedFee()
    );

    // Broker (first-party) multi-signs the unsigned transaction
    final Set<Signer> brokerSigners = Lists.newArrayList(
      brokerSigner1KeyPair, brokerSigner2KeyPair
    ).stream().map(signerKeyPair -> Signer.builder()
      .signingPublicKey(signerKeyPair.publicKey())
      .transactionSignature(signatureService.multiSign(signerKeyPair.privateKey(), unsignedLoanSet))
      .build()
    ).collect(Collectors.toSet());

    // Borrower (counterparty) single-signs the same unsigned transaction
    final Signature counterpartySig = signatureService.counterpartySign(
      borrowerKeyPair.privateKey(), unsignedLoanSet
    );
    final CounterpartySignature counterpartySignature = CounterpartySignature.of(
      borrowerKeyPair.publicKey(), counterpartySig
    );

    // Assemble the final multi-signed transaction with counterparty signature
    final LoanSet unsignedWithCounterparty = LoanSet.builder().from(unsignedLoanSet)
      .counterpartySignature(counterpartySignature)
      .build();

    final MultiSignedTransaction<LoanSet> finalTx = MultiSignedTransaction.<LoanSet>builder()
      .unsignedTransaction(unsignedWithCounterparty)
      .signerSet(brokerSigners)
      .build();

    submitMultiSignedLoanSet(finalTx);
  }

  // //////////////////////
  // Test 4: Broker multi-signs, Borrower (counterparty) multi-signs
  // //////////////////////

  @Test
  void loanSetWithMultiSignBrokerAndMultiSignCounterparty()
    throws JsonRpcClientErrorException, JsonProcessingException {

    final KeyPair brokerKeyPair = createRandomAccountEd25519();
    final KeyPair brokerSigner1KeyPair = createRandomAccountEd25519();
    final KeyPair brokerSigner2KeyPair = createRandomAccountEd25519();
    final KeyPair borrowerKeyPair = createRandomAccountEd25519();
    final KeyPair borrowerSigner1KeyPair = createRandomAccountEd25519();
    final KeyPair borrowerSigner2KeyPair = createRandomAccountEd25519();

    final FeeResult feeResult = xrplClient.fee();
    final XrpCurrencyAmount fee = FeeUtils.computeNetworkFees(feeResult).recommendedFee();

    final Hash256 loanBrokerId = setupLoanBrokerAndXrpVault(brokerKeyPair, fee);
    setupSignerList(brokerKeyPair, brokerSigner1KeyPair, brokerSigner2KeyPair, fee);
    setupSignerList(borrowerKeyPair, borrowerSigner1KeyPair, borrowerSigner2KeyPair, fee);

    // Build the unsigned base LoanSet transaction
    final AccountInfoResult brokerAccountInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(brokerKeyPair.publicKey().deriveAddress())
    );
    final LoanSet unpricedLoanSet = LoanSet.builder()
      .account(brokerKeyPair.publicKey().deriveAddress())
      .sequence(brokerAccountInfo.accountData().sequence())
      .loanBrokerId(loanBrokerId)
      .principalRequested(Amount.of("1000000"))
      .counterparty(borrowerKeyPair.publicKey().deriveAddress())
      .paymentTotal(UnsignedInteger.valueOf(3))
      .paymentInterval(UnsignedInteger.valueOf(60))
      .build();

    final LoanSet unsignedLoanSet = ImmutableLoanSet.copyOf(unpricedLoanSet).withFee(
      FeeUtils.computeFee(FeeParams.forLoanSet(feeResult, unpricedLoanSet)
        .signersCount(UnsignedInteger.valueOf(2))
        .counterpartySignatureCount(UnsignedInteger.valueOf(2))
        .build()).recommendedFee()
    );

    // Broker (first-party) multi-signs the unsigned transaction
    final Set<Signer> brokerSigners = Lists.newArrayList(
      brokerSigner1KeyPair, brokerSigner2KeyPair
    ).stream().map(signerKeyPair -> Signer.builder()
      .signingPublicKey(signerKeyPair.publicKey())
      .transactionSignature(signatureService.multiSign(signerKeyPair.privateKey(), unsignedLoanSet))
      .build()
    ).collect(Collectors.toSet());

    // Borrower (counterparty) multi-signs the same unsigned transaction
    final Set<Signer> counterpartySigners = Lists.newArrayList(
      borrowerSigner1KeyPair, borrowerSigner2KeyPair
    ).stream().map(signerKeyPair -> Signer.builder()
      .signingPublicKey(signerKeyPair.publicKey())
      .transactionSignature(signatureService.counterpartyMultiSign(signerKeyPair.privateKey(), unsignedLoanSet))
      .build()
    ).collect(Collectors.toSet());

    final CounterpartySignature counterpartySignature = CounterpartySignature.of(counterpartySigners);

    // Assemble the final multi-signed transaction with counterparty signature
    final LoanSet unsignedWithCounterparty = LoanSet.builder().from(unsignedLoanSet)
      .counterpartySignature(counterpartySignature)
      .build();

    final MultiSignedTransaction<LoanSet> finalTx = MultiSignedTransaction.<LoanSet>builder()
      .unsignedTransaction(unsignedWithCounterparty)
      .signerSet(brokerSigners)
      .build();

    submitMultiSignedLoanSet(finalTx);
  }

  // //////////////////////
  // Full lending lifecycle test
  // //////////////////////

  /**
   * Full lending lifecycle with IOU asset: create vault, create loan broker, deposit cover,
   * create loan (dual-signed), make payments, default, delete loan, withdraw cover, delete broker.
   */
  @Test
  void lendingProtocolLifecycle() throws Exception {
    // Step 1: Create accounts
    KeyPair issuerKeyPair = createRandomAccountEd25519();

    FeeResult feeResult = xrplClient.fee();
    XrpCurrencyAmount fee = FeeUtils.computeNetworkFees(feeResult).recommendedFee();

    // Step 2: Enable clawback on issuer account
    AccountInfoResult issuerAccountInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(issuerKeyPair.publicKey().deriveAddress())
    );

    AccountSet enableClawback = AccountSet.builder()
      .account(issuerKeyPair.publicKey().deriveAddress())
      .fee(fee)
      .sequence(issuerAccountInfo.accountData().sequence())
      .setFlag(AccountSetFlag.ALLOW_TRUSTLINE_CLAWBACK)
      .signingPublicKey(issuerKeyPair.publicKey())
      .build();

    SingleSignedTransaction<AccountSet> signedEnableClawback = signatureService.sign(
      issuerKeyPair.privateKey(), enableClawback
    );
    SubmitResult<AccountSet> enableClawbackResult = xrplClient.submit(signedEnableClawback);
    assertThat(enableClawbackResult.engineResult()).isEqualTo(SUCCESS_STATUS);
    this.scanForResult(
      () -> this.getValidatedTransaction(signedEnableClawback.hash(), AccountSet.class)
    );

    // Enable default ripple on issuer account
    setDefaultRipple(issuerKeyPair, feeResult);

    // Step 3: Define IOU asset
    final IouIssue usdIssue = IouIssue.builder()
      .currency("USD")
      .issuer(issuerKeyPair.publicKey().deriveAddress())
      .build();

    IssuedCurrencyAmount usdAmount = IssuedCurrencyAmount.builder()
      .currency("USD")
      .issuer(issuerKeyPair.publicKey().deriveAddress())
      .value("1000000")
      .build();

    KeyPair loanBrokerKeyPair = createRandomAccountEd25519();
    KeyPair depositorKeyPair = createRandomAccountEd25519();
    KeyPair borrowerKeyPair = createRandomAccountEd25519();

    // Step 4: Set up trust lines for depositor and borrower
    createTrustLine(depositorKeyPair, usdAmount, fee);
    createTrustLine(borrowerKeyPair, usdAmount, fee);

    // Also set up trust line for the vault owner/loan broker (for cover deposit)
    createTrustLine(loanBrokerKeyPair, usdAmount, fee);

    // Step 5: Fund accounts with IOU
    sendIssuedCurrency(issuerKeyPair, depositorKeyPair,
      IssuedCurrencyAmount.builder().currency("USD")
        .issuer(issuerKeyPair.publicKey().deriveAddress()).value("500000").build(), fee);
    sendIssuedCurrency(issuerKeyPair, borrowerKeyPair,
      IssuedCurrencyAmount.builder().currency("USD")
        .issuer(issuerKeyPair.publicKey().deriveAddress()).value("100000").build(), fee);
    sendIssuedCurrency(issuerKeyPair, loanBrokerKeyPair,
      IssuedCurrencyAmount.builder().currency("USD")
        .issuer(issuerKeyPair.publicKey().deriveAddress()).value("200000").build(), fee);

    // ========== VAULT CREATION ==========
    AccountInfoResult loanBrokerAccountInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(loanBrokerKeyPair.publicKey().deriveAddress())
    );

    // LoanBrokerSet requires a closed-ended Vault once LendingProtocolV1_1 is enabled, so this Vault must define a
    // SubscriptionDate/RedemptionDate pair, and this method must wait for the ledger to pass SubscriptionDate before
    // attaching a LoanBroker to it, below. See setupLoanBrokerAndXrpVault() for why SubscriptionDate and
    // RedemptionDate are padded well past their minimums.
    final UnsignedLong subscriptionDate = instantToXrpTimestamp(getMinExpirationTime().plus(Duration.ofSeconds(60)));
    final UnsignedLong redemptionDate = subscriptionDate.plus(
      VaultCreate.MIN_INVESTMENT_PERIOD_SECONDS.plus(UnsignedLong.valueOf(3600))
    );

    VaultCreate vaultCreate = VaultCreate.builder()
      .account(loanBrokerKeyPair.publicKey().deriveAddress())
      .fee(fee)
      .sequence(loanBrokerAccountInfo.accountData().sequence())
      .asset(usdIssue)
      .assetsMaximum(Amount.of("500000"))
      .withdrawalPolicy(WithdrawalPolicy.FIRST_COME_FIRST_SERVE)
      .vaultKind(VaultKind.CLOSED_ENDED)
      .subscriptionDate(subscriptionDate)
      .redemptionDate(redemptionDate)
      .signingPublicKey(loanBrokerKeyPair.publicKey())
      .build();

    SingleSignedTransaction<VaultCreate> signedVaultCreate = signatureService.sign(
      loanBrokerKeyPair.privateKey(), vaultCreate
    );
    SubmitResult<VaultCreate> vaultCreateResult = xrplClient.submit(signedVaultCreate);
    assertThat(vaultCreateResult.engineResult()).isEqualTo(SUCCESS_STATUS);
    this.scanForResult(
      () -> this.getValidatedTransaction(signedVaultCreate.hash(), VaultCreate.class)
    );

    // Get vault ID
    LedgerEntryResult<VaultObject> vaultLedgerEntry = xrplClient.ledgerEntry(
      LedgerEntryRequestParams.vault(
        VaultLedgerEntryParams.builder()
          .owner(loanBrokerKeyPair.publicKey().deriveAddress())
          .seq(vaultCreate.sequence())
          .build(),
        LedgerSpecifier.VALIDATED
      )
    );
    assertThat(vaultLedgerEntry.node().vaultKind()).isEqualTo(VaultKind.CLOSED_ENDED);
    assertThat(vaultLedgerEntry.node().subscriptionDate()).hasValue(subscriptionDate);
    assertThat(vaultLedgerEntry.node().redemptionDate()).hasValue(redemptionDate);
    // LEVersion is 1 under LendingProtocolV1_1 and 2 once LendingProtocolV1_2 is enabled on the network under
    // test, so assert the floor rather than pinning the exact version.
    assertThat(vaultLedgerEntry.node().leVersion().longValue()).isGreaterThanOrEqualTo(1L);
    Hash256 vaultId = vaultLedgerEntry.node().index();
    logger.info("Vault created: {}", vaultId);

    // Deposit into vault
    AccountInfoResult depositorAccountInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(depositorKeyPair.publicKey().deriveAddress())
    );

    VaultDeposit vaultDeposit = VaultDeposit.builder()
      .account(depositorKeyPair.publicKey().deriveAddress())
      .fee(fee)
      .sequence(depositorAccountInfo.accountData().sequence())
      .vaultId(vaultId)
      .amount(IssuedCurrencyAmount.builder().currency("USD")
        .issuer(issuerKeyPair.publicKey().deriveAddress()).value("100000").build())
      .signingPublicKey(depositorKeyPair.publicKey())
      .build();

    SingleSignedTransaction<VaultDeposit> signedDeposit = signatureService.sign(
      depositorKeyPair.privateKey(), vaultDeposit
    );
    xrplClient.submit(signedDeposit);
    this.scanForResult(
      () -> this.getValidatedTransaction(signedDeposit.hash(), VaultDeposit.class)
    );

    // LoanBrokerSet requires the Vault to be past its SubscriptionDate once it is closed-ended.
    awaitSubscriptionDatePassed(subscriptionDate);

    // ========== LOAN BROKER SET ==========
    loanBrokerAccountInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(loanBrokerKeyPair.publicKey().deriveAddress())
    );

    LoanBrokerSet loanBrokerSet = LoanBrokerSet.builder()
      .account(loanBrokerKeyPair.publicKey().deriveAddress())
      .fee(fee)
      .sequence(loanBrokerAccountInfo.accountData().sequence())
      .vaultId(vaultId)
      .debtMaximum(Amount.of("250000"))
      .managementFeeRate(UnsignedInteger.valueOf(10000))
      .data(LoanBrokerData.of("010203"))
      .signingPublicKey(loanBrokerKeyPair.publicKey())
      .build();

    SingleSignedTransaction<LoanBrokerSet> signedLoanBrokerSet = signatureService.sign(
      loanBrokerKeyPair.privateKey(), loanBrokerSet
    );
    SubmitResult<LoanBrokerSet> loanBrokerSetResult =
      xrplClient.submit(signedLoanBrokerSet);
    assertThat(loanBrokerSetResult.engineResult()).isEqualTo(SUCCESS_STATUS);
    this.scanForResult(
      () -> this.getValidatedTransaction(signedLoanBrokerSet.hash(), LoanBrokerSet.class)
    );

    // Get LoanBroker ID via ledger_entry
    LedgerEntryResult<LoanBrokerObject> loanBrokerEntry = xrplClient.ledgerEntry(
      LedgerEntryRequestParams.loanBroker(
        LoanBrokerLedgerEntryParams.builder()
          .owner(loanBrokerKeyPair.publicKey().deriveAddress())
          .seq(loanBrokerSet.sequence())
          .build(),
        LedgerSpecifier.VALIDATED
      )
    );
    Hash256 loanBrokerId = loanBrokerEntry.node().index();
    LoanBrokerObject loanBrokerObject = loanBrokerEntry.node();
    logger.info("LoanBroker created: {}", loanBrokerId);

    // Verify LoanBroker fields
    assertThat(loanBrokerObject.owner()).isEqualTo(loanBrokerKeyPair.publicKey().deriveAddress());
    assertThat(loanBrokerObject.vaultId()).isEqualTo(vaultId);
    assertThat(loanBrokerObject.debtMaximum()).isEqualTo(Amount.of("250000"));
    assertThat(loanBrokerObject.managementFeeRate()).isEqualTo(UnsignedInteger.valueOf(10000));
    assertThat(loanBrokerObject.data()).isNotEmpty().get().isEqualTo(LoanBrokerData.of("010203"));

    // Verify via helper
    assertLoanBrokerEntryEqualsObjectFromAccountObjects(
      loanBrokerKeyPair.publicKey().deriveAddress(), loanBrokerSet.sequence()
    );

    // ========== LOAN BROKER SET - Update ==========
    loanBrokerAccountInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(loanBrokerKeyPair.publicKey().deriveAddress())
    );

    LoanBrokerSet loanBrokerUpdate = LoanBrokerSet.builder()
      .account(loanBrokerKeyPair.publicKey().deriveAddress())
      .fee(fee)
      .sequence(loanBrokerAccountInfo.accountData().sequence())
      .vaultId(vaultId)
      .loanBrokerId(loanBrokerId)
      .debtMaximum(Amount.of("500000"))
      .data(LoanBrokerData.of("AABB"))
      .signingPublicKey(loanBrokerKeyPair.publicKey())
      .build();

    SingleSignedTransaction<LoanBrokerSet> signedLoanBrokerUpdate = signatureService.sign(
      loanBrokerKeyPair.privateKey(), loanBrokerUpdate
    );
    SubmitResult<LoanBrokerSet> loanBrokerUpdateResult = xrplClient.submit(signedLoanBrokerUpdate);
    assertThat(loanBrokerUpdateResult.engineResult()).isEqualTo(SUCCESS_STATUS);
    this.scanForResult(
      () -> this.getValidatedTransaction(signedLoanBrokerUpdate.hash(), LoanBrokerSet.class)
    );

    // Verify updated fields
    loanBrokerEntry = xrplClient.ledgerEntry(
      LedgerEntryRequestParams.index(loanBrokerId, LoanBrokerObject.class, LedgerSpecifier.VALIDATED)
    );
    assertThat(loanBrokerEntry.node().debtMaximum()).isEqualTo(Amount.of("500000"));
    assertThat(loanBrokerEntry.node().data()).isNotEmpty().get().isEqualTo(LoanBrokerData.of("AABB"));
    // Fixed fields should remain unchanged
    assertThat(loanBrokerEntry.node().managementFeeRate()).isEqualTo(UnsignedInteger.valueOf(10000));

    // ========== LOAN BROKER COVER DEPOSIT ==========
    loanBrokerAccountInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(loanBrokerKeyPair.publicKey().deriveAddress())
    );

    LoanBrokerCoverDeposit coverDeposit = LoanBrokerCoverDeposit.builder()
      .account(loanBrokerKeyPair.publicKey().deriveAddress())
      .fee(fee)
      .sequence(loanBrokerAccountInfo.accountData().sequence())
      .loanBrokerId(loanBrokerId)
      .amount(IssuedCurrencyAmount.builder().currency("USD")
        .issuer(issuerKeyPair.publicKey().deriveAddress()).value("50000").build())
      .signingPublicKey(loanBrokerKeyPair.publicKey())
      .build();

    SingleSignedTransaction<LoanBrokerCoverDeposit> signedCoverDeposit = signatureService.sign(
      loanBrokerKeyPair.privateKey(), coverDeposit
    );
    SubmitResult<LoanBrokerCoverDeposit> coverDepositResult =
      xrplClient.submit(signedCoverDeposit);
    assertThat(coverDepositResult.engineResult()).isEqualTo(SUCCESS_STATUS);
    this.scanForResult(
      () -> this.getValidatedTransaction(signedCoverDeposit.hash(), LoanBrokerCoverDeposit.class)
    );

    // Verify CoverAvailable updated
    loanBrokerEntry = xrplClient.ledgerEntry(
      LedgerEntryRequestParams.index(loanBrokerId, LoanBrokerObject.class, LedgerSpecifier.VALIDATED)
    );
    assertThat(loanBrokerEntry.node().coverAvailable()).isEqualTo(Amount.of("50000"));

    // ========== LOAN SET (Dual-Signed) ==========
    loanBrokerAccountInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(loanBrokerKeyPair.publicKey().deriveAddress())
    );

    // Build the LoanSet transaction with broker's signing key
    LoanSet unpricedLoanSetBase = LoanSet.builder()
      .account(loanBrokerKeyPair.publicKey().deriveAddress())
      .sequence(loanBrokerAccountInfo.accountData().sequence())
      .loanBrokerId(loanBrokerId)
      .principalRequested(Amount.of("50000"))
      .counterparty(borrowerKeyPair.publicKey().deriveAddress())
      .paymentTotal(UnsignedInteger.valueOf(3))
      .paymentInterval(UnsignedInteger.valueOf(60))
      .data(LoanData.of("AABBCC"))
      .signingPublicKey(loanBrokerKeyPair.publicKey())
      .build();

    LoanSet loanSetBase = ImmutableLoanSet.copyOf(unpricedLoanSetBase).withFee(
      FeeUtils.computeFee(FeeParams.forLoanSet(feeResult, unpricedLoanSetBase).build()).recommendedFee()
    );

    // Borrower counterparty-signs the transaction
    Signature borrowerCounterpartySig = signatureService.counterpartySign(
      borrowerKeyPair.privateKey(), loanSetBase
    );
    CounterpartySignature counterpartySig = CounterpartySignature.of(
      borrowerKeyPair.publicKey(), borrowerCounterpartySig
    );

    // Build final LoanSet with CounterpartySignature
    LoanSet loanSetFinal = LoanSet.builder().from(loanSetBase)
      .counterpartySignature(counterpartySig)
      .build();

    // Broker signs the final transaction. CounterpartySignature is excluded from the signing fields, so attaching
    // it above does not change what the broker signs. The two signatures still cover different bytes, though: the
    // broker signs under the STX prefix and the counterparty under the role-bound CPT prefix (fixCleanup3_4_0).
    SingleSignedTransaction<LoanSet> signedLoanSet = signatureService.sign(
      loanBrokerKeyPair.privateKey(), loanSetFinal
    );
    SubmitResult<LoanSet> loanSetResult =
      xrplClient.submit(signedLoanSet);
    assertThat(loanSetResult.engineResult()).isEqualTo(SUCCESS_STATUS);
    this.scanForResult(
      () -> this.getValidatedTransaction(signedLoanSet.hash(), LoanSet.class)
    );

    // Get Loan ID via ledger_entry
    LedgerEntryResult<LoanObject> loanEntry = xrplClient.ledgerEntry(
      LedgerEntryRequestParams.loan(
        LoanLedgerEntryParams.builder()
          .loanBrokerId(loanBrokerId)
          .loanSeq(loanBrokerObject.loanSequence())
          .build(),
        LedgerSpecifier.VALIDATED
      )
    );
    Hash256 loanId = loanEntry.node().index();
    LoanObject loanObject = loanEntry.node();
    logger.info("Loan created: {}", loanId);

    // Verify Loan fields
    assertThat(loanObject.borrower()).isEqualTo(borrowerKeyPair.publicKey().deriveAddress());
    assertThat(loanObject.loanBrokerId()).isEqualTo(loanBrokerId);
    assertThat(loanObject.principalOutstanding()).isNotEqualTo(Amount.ZERO);
    assertThat(loanObject.paymentRemaining()).isEqualTo(UnsignedInteger.valueOf(3));

    // Verify via helper
    assertLoanEntryEqualsObjectFromAccountObjects(borrowerKeyPair.publicKey().deriveAddress(), loanBrokerId,
      loanBrokerObject.loanSequence());

    // ========== LOAN PAY ==========
    AccountInfoResult borrowerAccountInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(borrowerKeyPair.publicKey().deriveAddress())
    );

    LoanPay loanPay = LoanPay.builder()
      .account(borrowerKeyPair.publicKey().deriveAddress())
      .fee(fee)
      .sequence(borrowerAccountInfo.accountData().sequence())
      .loanId(loanId)
      .amount(IssuedCurrencyAmount.builder().currency("USD")
        .issuer(issuerKeyPair.publicKey().deriveAddress()).value("25000").build())
      .signingPublicKey(borrowerKeyPair.publicKey())
      .build();

    SingleSignedTransaction<LoanPay> signedLoanPay = signatureService.sign(
      borrowerKeyPair.privateKey(), loanPay
    );
    SubmitResult<LoanPay> loanPayResult =
      xrplClient.submit(signedLoanPay);
    assertThat(loanPayResult.engineResult()).isEqualTo(SUCCESS_STATUS);
    this.scanForResult(
      () -> this.getValidatedTransaction(signedLoanPay.hash(), LoanPay.class)
    );

    // Verify loan state after payment
    loanEntry = xrplClient.ledgerEntry(
      LedgerEntryRequestParams.index(loanId, LoanObject.class, LedgerSpecifier.VALIDATED)
    );
    LoanObject paidLoan = loanEntry.node();
    assertThat(paidLoan.paymentRemaining()).isEqualTo(UnsignedInteger.valueOf(2));

    // ========== LOAN PAY - Full payment ==========
    borrowerAccountInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(borrowerKeyPair.publicKey().deriveAddress())
    );

    // Get remaining outstanding to pay in full
    String remainingOutstanding = loanEntry.node().totalValueOutstanding().value();

    LoanPay fullPayment = LoanPay.builder()
      .account(borrowerKeyPair.publicKey().deriveAddress())
      .fee(fee)
      .sequence(borrowerAccountInfo.accountData().sequence())
      .loanId(loanId)
      .amount(IssuedCurrencyAmount.builder().currency("USD")
        .issuer(issuerKeyPair.publicKey().deriveAddress()).value(remainingOutstanding).build())
      .flags(LoanPayFlags.of(LoanPayFlags.LOAN_FULL_PAYMENT.getValue()))
      .signingPublicKey(borrowerKeyPair.publicKey())
      .build();

    SingleSignedTransaction<LoanPay> signedFullPayment = signatureService.sign(
      borrowerKeyPair.privateKey(), fullPayment
    );
    SubmitResult<LoanPay> fullPayResult =
      xrplClient.submit(signedFullPayment);
    assertThat(fullPayResult.engineResult()).isEqualTo(SUCCESS_STATUS);
    this.scanForResult(
      () -> this.getValidatedTransaction(signedFullPayment.hash(), LoanPay.class)
    );

    // ========== LOAN DELETE ==========
    borrowerAccountInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(borrowerKeyPair.publicKey().deriveAddress())
    );

    LoanDelete loanDelete = LoanDelete.builder()
      .account(borrowerKeyPair.publicKey().deriveAddress())
      .fee(fee)
      .sequence(borrowerAccountInfo.accountData().sequence())
      .loanId(loanId)
      .signingPublicKey(borrowerKeyPair.publicKey())
      .build();

    SingleSignedTransaction<LoanDelete> signedLoanDelete = signatureService.sign(
      borrowerKeyPair.privateKey(), loanDelete
    );
    SubmitResult<LoanDelete> loanDeleteResult =
      xrplClient.submit(signedLoanDelete);
    assertThat(loanDeleteResult.engineResult()).isEqualTo(SUCCESS_STATUS);
    this.scanForResult(
      () -> this.getValidatedTransaction(signedLoanDelete.hash(), LoanDelete.class)
    );

    // Verify loan is deleted
    assertThat(this.scanForResult(
      () -> {
        try {
          return xrplClient.accountObjects(AccountObjectsRequestParams.builder()
            .type(AccountObjectType.LOAN)
            .account(borrowerKeyPair.publicKey().deriveAddress())
            .ledgerSpecifier(LedgerSpecifier.VALIDATED)
            .build()
          ).accountObjects();
        } catch (JsonRpcClientErrorException e) {
          throw new RuntimeException(e);
        }
      },
      result -> true
    )).isEmpty();

    // ========== LOAN BROKER COVER WITHDRAW ==========
    loanBrokerAccountInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(loanBrokerKeyPair.publicKey().deriveAddress())
    );

    LoanBrokerCoverWithdraw coverWithdraw = LoanBrokerCoverWithdraw.builder()
      .account(loanBrokerKeyPair.publicKey().deriveAddress())
      .fee(fee)
      .sequence(loanBrokerAccountInfo.accountData().sequence())
      .loanBrokerId(loanBrokerId)
      .amount(IssuedCurrencyAmount.builder().currency("USD")
        .issuer(issuerKeyPair.publicKey().deriveAddress()).value("25000").build())
      .destination(loanBrokerKeyPair.publicKey().deriveAddress())
      .signingPublicKey(loanBrokerKeyPair.publicKey())
      .build();

    SingleSignedTransaction<LoanBrokerCoverWithdraw> signedCoverWithdraw = signatureService.sign(
      loanBrokerKeyPair.privateKey(), coverWithdraw
    );
    SubmitResult<LoanBrokerCoverWithdraw> coverWithdrawResult =
      xrplClient.submit(signedCoverWithdraw);
    assertThat(coverWithdrawResult.engineResult()).isEqualTo(SUCCESS_STATUS);
    this.scanForResult(
      () -> this.getValidatedTransaction(signedCoverWithdraw.hash(), LoanBrokerCoverWithdraw.class)
    );

    // ========== LOAN BROKER COVER CLAWBACK (issuer claws back remaining cover) ==========
    issuerAccountInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(issuerKeyPair.publicKey().deriveAddress())
    );

    LoanBrokerCoverClawback coverClawback = LoanBrokerCoverClawback.builder()
      .account(issuerKeyPair.publicKey().deriveAddress())
      .fee(fee)
      .sequence(issuerAccountInfo.accountData().sequence())
      .loanBrokerId(loanBrokerId)
      .amount(IssuedCurrencyAmount.builder().currency("USD")
        .issuer(issuerKeyPair.publicKey().deriveAddress()).value("25000").build())
      .signingPublicKey(issuerKeyPair.publicKey())
      .build();

    SingleSignedTransaction<LoanBrokerCoverClawback> signedCoverClawback = signatureService.sign(
      issuerKeyPair.privateKey(), coverClawback
    );
    SubmitResult<LoanBrokerCoverClawback> coverClawbackResult =
      xrplClient.submit(signedCoverClawback);
    assertThat(coverClawbackResult.engineResult()).isEqualTo(SUCCESS_STATUS);
    this.scanForResult(
      () -> this.getValidatedTransaction(signedCoverClawback.hash(), LoanBrokerCoverClawback.class)
    );

    // ========== LOAN BROKER DELETE ==========
    loanBrokerAccountInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(loanBrokerKeyPair.publicKey().deriveAddress())
    );

    LoanBrokerDelete loanBrokerDelete = LoanBrokerDelete.builder()
      .account(loanBrokerKeyPair.publicKey().deriveAddress())
      .fee(fee)
      .sequence(loanBrokerAccountInfo.accountData().sequence())
      .loanBrokerId(loanBrokerId)
      .signingPublicKey(loanBrokerKeyPair.publicKey())
      .build();

    SingleSignedTransaction<LoanBrokerDelete> signedLoanBrokerDelete = signatureService.sign(
      loanBrokerKeyPair.privateKey(), loanBrokerDelete
    );
    SubmitResult<LoanBrokerDelete> loanBrokerDeleteResult =
      xrplClient.submit(signedLoanBrokerDelete);
    assertThat(loanBrokerDeleteResult.engineResult()).isEqualTo(SUCCESS_STATUS);
    this.scanForResult(
      () -> this.getValidatedTransaction(signedLoanBrokerDelete.hash(), LoanBrokerDelete.class)
    );

    // Verify loan broker is deleted
    assertThat(this.scanForResult(
      () -> {
        try {
          return xrplClient.accountObjects(AccountObjectsRequestParams.builder()
            .type(AccountObjectType.LOAN_BROKER)
            .account(loanBrokerKeyPair.publicKey().deriveAddress())
            .ledgerSpecifier(LedgerSpecifier.VALIDATED)
            .build()
          ).accountObjects();
        } catch (JsonRpcClientErrorException e) {
          throw new RuntimeException(e);
        }
      },
      result -> true
    )).isEmpty();
  }

  /**
   * Helper method to verify that the LoanBroker from ledger_entry matches account_objects.
   */
  // //////////////////////
  // LoanManage impair/unimpair (kept separate from the lifecycle test because it requires an overdue loan)
  // //////////////////////

  @Test
  void loanManageImpairAndUnimpair() throws JsonRpcClientErrorException, JsonProcessingException {
    final KeyPair brokerKeyPair = createRandomAccountEd25519();
    final KeyPair borrowerKeyPair = createRandomAccountEd25519();

    final FeeResult feeResult = xrplClient.fee();
    final XrpCurrencyAmount fee = FeeUtils.computeNetworkFees(feeResult).recommendedFee();

    final Hash256 loanBrokerId = setupLoanBrokerAndXrpVault(brokerKeyPair, fee);
    final UnsignedInteger loanSequence = xrplClient.ledgerEntry(
      LedgerEntryRequestParams.index(loanBrokerId, LoanBrokerObject.class, LedgerSpecifier.VALIDATED)
    ).node().loanSequence();

    // PaymentInterval is pinned to rippled's 60-second minimum so the loan falls overdue almost immediately. That is
    // safe here only because this test makes no payments after impairing — see awaitLoanPaymentLate().
    final AccountInfoResult brokerAccountInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(brokerKeyPair.publicKey().deriveAddress())
    );
    final LoanSet unpricedLoanSet = LoanSet.builder()
      .account(brokerKeyPair.publicKey().deriveAddress())
      .sequence(brokerAccountInfo.accountData().sequence())
      .loanBrokerId(loanBrokerId)
      .principalRequested(Amount.of("1000000"))
      .counterparty(borrowerKeyPair.publicKey().deriveAddress())
      .paymentTotal(UnsignedInteger.valueOf(3))
      .paymentInterval(UnsignedInteger.valueOf(60))
      .signingPublicKey(brokerKeyPair.publicKey())
      .build();

    final LoanSet unsignedLoanSet = ImmutableLoanSet.copyOf(unpricedLoanSet).withFee(
      FeeUtils.computeFee(FeeParams.forLoanSet(feeResult, unpricedLoanSet).build()).recommendedFee()
    );

    final SingleSignedTransaction<LoanSet> brokerSigned = signatureService.sign(
      brokerKeyPair.privateKey(), unsignedLoanSet
    );
    final Signature counterpartySig = signatureService.counterpartySign(
      borrowerKeyPair.privateKey(), unsignedLoanSet
    );
    final CounterpartySignature counterpartySignature = CounterpartySignature.of(
      borrowerKeyPair.publicKey(), counterpartySig
    );
    final LoanSet unsignedWithCounterparty = LoanSet.builder().from(unsignedLoanSet)
      .counterpartySignature(counterpartySignature)
      .build();
    submitSingleSignedLoanSet(
      SingleSignedTransaction.<LoanSet>builder()
        .unsignedTransaction(unsignedWithCounterparty)
        .signature(brokerSigned.signature())
        .signedTransaction(
          LoanSet.builder().from(unsignedWithCounterparty)
            .transactionSignature(brokerSigned.signature())
            .build()
        )
        .build()
    );

    final Hash256 loanId = xrplClient.ledgerEntry(
      LedgerEntryRequestParams.loan(
        LoanLedgerEntryParams.builder().loanBrokerId(loanBrokerId).loanSeq(loanSequence).build(),
        LedgerSpecifier.VALIDATED
      )
    ).node().index();

    // ========== LOAN MANAGE - Impair ==========
    // Under fixCleanup3_4_0 a loan can only be impaired once its payment is actually late; impairing a current loan
    // returns tecTOO_SOON (see rippled's LoanManage::impairLoan).
    awaitLoanPaymentLate(loanId);

    final LoanManage impair = LoanManage.builder()
      .account(brokerKeyPair.publicKey().deriveAddress())
      .fee(fee)
      .sequence(this.scanForResult(
        () -> this.getValidatedAccountInfo(brokerKeyPair.publicKey().deriveAddress())
      ).accountData().sequence())
      .loanId(loanId)
      .flags(LoanManageFlags.of(LoanManageFlags.LOAN_IMPAIR.getValue()))
      .signingPublicKey(brokerKeyPair.publicKey())
      .build();

    final SingleSignedTransaction<LoanManage> signedImpair = signatureService.sign(
      brokerKeyPair.privateKey(), impair
    );
    assertThat(xrplClient.submit(signedImpair).engineResult()).isEqualTo(SUCCESS_STATUS);
    this.scanForResult(() -> this.getValidatedTransaction(signedImpair.hash(), LoanManage.class));

    assertThat(
      xrplClient.ledgerEntry(
        LedgerEntryRequestParams.index(loanId, LoanObject.class, LedgerSpecifier.VALIDATED)
      ).node().flags().lsfLoanImpaired()
    ).isTrue();

    // ========== LOAN MANAGE - Unimpair ==========
    final LoanManage unimpair = LoanManage.builder()
      .account(brokerKeyPair.publicKey().deriveAddress())
      .fee(fee)
      .sequence(this.scanForResult(
        () -> this.getValidatedAccountInfo(brokerKeyPair.publicKey().deriveAddress())
      ).accountData().sequence())
      .loanId(loanId)
      .flags(LoanManageFlags.of(LoanManageFlags.LOAN_UNIMPAIR.getValue()))
      .signingPublicKey(brokerKeyPair.publicKey())
      .build();

    final SingleSignedTransaction<LoanManage> signedUnimpair = signatureService.sign(
      brokerKeyPair.privateKey(), unimpair
    );
    assertThat(xrplClient.submit(signedUnimpair).engineResult()).isEqualTo(SUCCESS_STATUS);
    this.scanForResult(() -> this.getValidatedTransaction(signedUnimpair.hash(), LoanManage.class));

    assertThat(
      xrplClient.ledgerEntry(
        LedgerEntryRequestParams.index(loanId, LoanObject.class, LedgerSpecifier.VALIDATED)
      ).node().flags().lsfLoanImpaired()
    ).isFalse();
  }

  /**
   * Asserts the main behavioural rule that {@link VaultKind} encodes: once LendingProtocolV1_1 is enabled, a
   * {@link LoanBrokerSet} may only attach a LoanBroker to a <em>closed-ended</em> Vault. Every other test in this
   * class takes the positive path, so without this one nothing would catch xrpl4j happily building and submitting a
   * LoanBrokerSet against an open-ended Vault.
   *
   * <p>This does not pin a specific {@code tec}/{@code tem} code, because the code xrpld returns for this case is
   * not fixed by the XLS-66 spec text and has no corresponding constant to assert against in xrpl4j today. If a
   * stable code is confirmed against an LP1.1-enabled xrpld, tighten this to an equality assertion.</p>
   *
   * <p>It does explicitly rule out {@code temDISABLED}, however. Without that, this test would pass on a node
   * where the LendingProtocol amendments are not enabled -- the transaction would be rejected for the wrong
   * reason, and nothing about the VaultKind rule would have been exercised.</p>
   */
  @Test
  void loanBrokerSetRejectedForOpenEndedVault() throws JsonRpcClientErrorException, JsonProcessingException {
    final KeyPair brokerKeyPair = createRandomAccountEd25519();

    final FeeResult feeResult = xrplClient.fee();
    final XrpCurrencyAmount fee = FeeUtils.computeNetworkFees(feeResult).recommendedFee();

    final AccountInfoResult brokerAccountInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(brokerKeyPair.publicKey().deriveAddress())
    );

    // An open-ended Vault: no VaultKind, and therefore no SubscriptionDate/RedemptionDate.
    final VaultCreate vaultCreate = VaultCreate.builder()
      .account(brokerKeyPair.publicKey().deriveAddress())
      .fee(fee)
      .sequence(brokerAccountInfo.accountData().sequence())
      .asset(Issue.XRP)
      .assetsMaximum(Amount.of("10000000000"))
      .withdrawalPolicy(WithdrawalPolicy.FIRST_COME_FIRST_SERVE)
      .signingPublicKey(brokerKeyPair.publicKey())
      .build();

    final SingleSignedTransaction<VaultCreate> signedVaultCreate = signatureService.sign(
      brokerKeyPair.privateKey(), vaultCreate
    );
    final SubmitResult<VaultCreate> vaultCreateResult = xrplClient.submit(signedVaultCreate);
    assertThat(vaultCreateResult.engineResult()).isEqualTo(SUCCESS_STATUS);
    this.scanForResult(() -> this.getValidatedTransaction(signedVaultCreate.hash(), VaultCreate.class));

    final LedgerEntryResult<VaultObject> vaultEntry = xrplClient.ledgerEntry(
      LedgerEntryRequestParams.vault(
        VaultLedgerEntryParams.builder()
          .owner(brokerKeyPair.publicKey().deriveAddress())
          .seq(vaultCreate.sequence())
          .build(),
        LedgerSpecifier.VALIDATED
      )
    );
    assertThat(vaultEntry.node().vaultKind()).isEqualTo(VaultKind.OPEN_ENDED);
    assertThat(vaultEntry.node().subscriptionDate()).isEmpty();
    assertThat(vaultEntry.node().redemptionDate()).isEmpty();
    final Hash256 vaultId = vaultEntry.node().index();

    final AccountInfoResult brokerInfoAfterVault = this.scanForResult(
      () -> this.getValidatedAccountInfo(brokerKeyPair.publicKey().deriveAddress())
    );

    final LoanBrokerSet loanBrokerSet = LoanBrokerSet.builder()
      .account(brokerKeyPair.publicKey().deriveAddress())
      .fee(fee)
      .sequence(brokerInfoAfterVault.accountData().sequence())
      .vaultId(vaultId)
      // Denominated in drops, matching the XRP vault in setupLoanBrokerAndXrpVault().
      .debtMaximum(Amount.of("5000000000"))
      .managementFeeRate(UnsignedInteger.valueOf(10000))
      .signingPublicKey(brokerKeyPair.publicKey())
      .build();

    final SingleSignedTransaction<LoanBrokerSet> signedLoanBrokerSet = signatureService.sign(
      brokerKeyPair.privateKey(), loanBrokerSet
    );
    final SubmitResult<LoanBrokerSet> loanBrokerSetResult = xrplClient.submit(signedLoanBrokerSet);

    final String engineResult = loanBrokerSetResult.engineResult();
    logger.info("LoanBrokerSet against an open-ended Vault was rejected with: {}", engineResult);
    assertThat(engineResult)
      .isNotEqualTo(SUCCESS_STATUS)
      .isNotEqualTo(TransactionResultCodes.TEM_DISABLED);

    // tem/tef/tel results are terminal: the transaction never reaches a ledger, so there is nothing to wait for.
    // Anything else (a tec, or a ter such as terQUEUED) can still be applied in a later ledger, so wait for the
    // transaction to validate and assert that its final result is a rejection too.
    if (!engineResult.startsWith("tem") && !engineResult.startsWith("tef") && !engineResult.startsWith("tel")) {
      final TransactionResult<LoanBrokerSet> validatedResult = this.scanForResult(
        () -> this.getValidatedTransaction(signedLoanBrokerSet.hash(), LoanBrokerSet.class)
      );
      assertThat(validatedResult.metadata()
        .orElseThrow(() -> new RuntimeException("Metadata is missing."))
        .transactionResult()
      ).isNotEqualTo(SUCCESS_STATUS);
    }
  }

  /**
   * Waits until the given loan's next payment is overdue, i.e. until the validated ledger's close time has advanced
   * strictly past the loan's {@code NextPaymentDueDate}.
   *
   * <p>Under the {@code fixCleanup3_4_0} amendment, rippled only permits impairing a loan whose payment is actually
   * late (see rippled's {@code LoanManage::impairLoan}, which otherwise returns {@code tecTOO_SOON}). A standalone,
   * local rippled's close time can advance much faster than wall-clock time, so pinning the loan to the 60-second
   * minimum {@code PaymentInterval} keeps this wait well under a second there. Against a real network (e.g. Devnet),
   * though, ledger close time tracks wall-clock time roughly 1:1, so this genuinely takes close to a full
   * {@code PaymentInterval} of real time to resolve; the timeout below is sized for that case.</p>
   *
   * <p>Note that rippled evaluates lateness against the <em>applying</em> ledger's {@code parentCloseTime}, whereas
   * this polls the <em>validated</em> ledger's {@code closeTime}. Waiting on the latter is sufficient because close
   * times are monotonic: for any ledger {@code M} later than the validated ledger {@code N} observed here,
   * {@code parentCloseTime(M) == closeTime(M-1) >= closeTime(N)}. So once {@code closeTime(N)} has passed the due
   * date, every subsequent ledger that could apply the impair has too, and no overshoot margin is required.</p>
   *
   * @param loanId The {@link Hash256} identifying the loan to wait on.
   *
   * @throws JsonRpcClientErrorException If the loan cannot be read from the ledger.
   */
  private void awaitLoanPaymentLate(final Hash256 loanId) throws JsonRpcClientErrorException {
    final UnsignedLong nextPaymentDueDate = UnsignedLong.valueOf(
      xrplClient.ledgerEntry(
        LedgerEntryRequestParams.index(loanId, LoanObject.class, LedgerSpecifier.VALIDATED)
      ).node().nextPaymentDueDate()
        .orElseThrow(() -> new IllegalStateException("Loan must have a NextPaymentDueDate in order to become late."))
        .longValue()
    );

    given()
      .pollInterval(Durations.ONE_HUNDRED_MILLISECONDS)
      .atMost(Duration.of(3, ChronoUnit.MINUTES))
      .await()
      .until(() -> getValidatedLedger().ledger().closeTime()
        .orElseThrow(() -> new IllegalStateException("Validated ledger must have a closeTime."))
        .compareTo(nextPaymentDueDate) > 0
      );
  }

  private void assertLoanBrokerEntryEqualsObjectFromAccountObjects(
    Address owner,
    UnsignedInteger ownerSequence
  ) throws JsonRpcClientErrorException {
    LedgerEntryResult<LoanBrokerObject> loanBrokerLedgerEntry = xrplClient.ledgerEntry(
      LedgerEntryRequestParams.loanBroker(
        LoanBrokerLedgerEntryParams.builder()
          .owner(owner)
          .seq(ownerSequence)
          .build(),
        LedgerSpecifier.VALIDATED
      )
    );

    LoanBrokerObject expectedBroker = loanBrokerLedgerEntry.node();

    LoanBrokerObject brokerFromAccountObjects = this.scanForResult(
      () -> {
        try {
          return xrplClient.accountObjects(AccountObjectsRequestParams.builder()
            .type(AccountObjectType.LOAN_BROKER)
            .account(owner)
            .ledgerSpecifier(LedgerSpecifier.VALIDATED)
            .build()
          ).accountObjects();
        } catch (JsonRpcClientErrorException e) {
          throw new RuntimeException(e);
        }
      },
      result -> !result.isEmpty()
    ).stream()
      .filter(obj -> obj instanceof LoanBrokerObject)
      .map(obj -> (LoanBrokerObject) obj)
      .filter(broker -> broker.index().equals(expectedBroker.index()))
      .findFirst()
      .orElseThrow(() -> new AssertionError("LoanBroker not found in account_objects"));

    assertThat(brokerFromAccountObjects).isEqualTo(expectedBroker);

    // Verify by index
    LedgerEntryResult<LoanBrokerObject> entryByIndex = xrplClient.ledgerEntry(
      LedgerEntryRequestParams.index(expectedBroker.index(), LoanBrokerObject.class, LedgerSpecifier.VALIDATED)
    );
    assertThat(entryByIndex.node()).isEqualTo(expectedBroker);

    // Verify untyped
    LedgerEntryResult<LedgerObject> entryByIndexUntyped = xrplClient.ledgerEntry(
      LedgerEntryRequestParams.index(expectedBroker.index(), LedgerSpecifier.VALIDATED)
    );
    assertThat(entryByIndexUntyped.node()).isEqualTo(expectedBroker);
  }

  /**
   * Helper method to verify that the Loan from ledger_entry matches account_objects.
   */
  private void assertLoanEntryEqualsObjectFromAccountObjects(
    Address borrower,
    Hash256 loanBrokerId,
    UnsignedInteger loanSeq
  ) throws JsonRpcClientErrorException {
    LedgerEntryResult<LoanObject> loanLedgerEntry = xrplClient.ledgerEntry(
      LedgerEntryRequestParams.loan(
        LoanLedgerEntryParams.builder()
          .loanBrokerId(loanBrokerId)
          .loanSeq(loanSeq)
          .build(),
        LedgerSpecifier.VALIDATED
      )
    );

    LoanObject expectedLoan = loanLedgerEntry.node();

    LoanObject loanFromAccountObjects = this.scanForResult(
      () -> {
        try {
          return xrplClient.accountObjects(AccountObjectsRequestParams.builder()
            .type(AccountObjectType.LOAN)
            .account(borrower)
            .ledgerSpecifier(LedgerSpecifier.VALIDATED)
            .build()
          ).accountObjects();
        } catch (JsonRpcClientErrorException e) {
          throw new RuntimeException(e);
        }
      },
      result -> !result.isEmpty()
    ).stream()
      .filter(obj -> obj instanceof LoanObject)
      .map(obj -> (LoanObject) obj)
      .filter(loan -> loan.index().equals(expectedLoan.index()))
      .findFirst()
      .orElseThrow(() -> new AssertionError("Loan not found in account_objects"));

    assertThat(loanFromAccountObjects).isEqualTo(expectedLoan);

    // Verify by index
    LedgerEntryResult<LoanObject> entryByIndex = xrplClient.ledgerEntry(
      LedgerEntryRequestParams.index(expectedLoan.index(), LoanObject.class, LedgerSpecifier.VALIDATED)
    );
    assertThat(entryByIndex.node()).isEqualTo(expectedLoan);

    // Verify untyped
    LedgerEntryResult<LedgerObject> entryByIndexUntyped = xrplClient.ledgerEntry(
      LedgerEntryRequestParams.index(expectedLoan.index(), LedgerSpecifier.VALIDATED)
    );
    assertThat(entryByIndexUntyped.node()).isEqualTo(expectedLoan);
  }

  // //////////////////////
  // Counterparty signing helpers
  // //////////////////////

  private void submitSingleSignedLoanSet(SingleSignedTransaction<LoanSet> signedTx)
    throws JsonRpcClientErrorException, JsonProcessingException {
    final SubmitResult<LoanSet> submitResult = xrplClient.submit(signedTx);
    assertThat(submitResult.engineResult()).isEqualTo(SUCCESS_STATUS);

    final TransactionResult<LoanSet> validatedResult = this.scanForResult(
      () -> this.getValidatedTransaction(signedTx.hash(), LoanSet.class)
    );
    assertThat(validatedResult.metadata()
      .orElseThrow(() -> new RuntimeException("Metadata is missing."))
      .transactionResult()
    ).isEqualTo(SUCCESS_STATUS);
  }

  private void submitMultiSignedLoanSet(MultiSignedTransaction<LoanSet> multiSignedTx)
    throws JsonRpcClientErrorException, JsonProcessingException {
    final SubmitMultiSignedResult<LoanSet> submitResult = xrplClient.submitMultisigned(multiSignedTx);
    assertThat(submitResult.engineResult()).isEqualTo(SUCCESS_STATUS);

    final TransactionResult<LoanSet> validatedResult = this.scanForResult(
      () -> this.getValidatedTransaction(multiSignedTx.hash(), LoanSet.class)
    );
    assertThat(validatedResult.metadata()
      .orElseThrow(() -> new RuntimeException("Metadata is missing."))
      .transactionResult()
    ).isEqualTo(SUCCESS_STATUS);
  }

  /**
   * Creates an XRP vault, deposits funds, creates a loan broker, and deposits cover. Returns the LoanBroker ID.
   */
  private Hash256 setupLoanBrokerAndXrpVault(KeyPair brokerKeyPair, XrpCurrencyAmount fee)
    throws JsonRpcClientErrorException, JsonProcessingException {
    final KeyPair depositorKeyPair = createRandomAccountEd25519();

    AccountInfoResult brokerAccountInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(brokerKeyPair.publicKey().deriveAddress())
    );

    // LoanBrokerSet requires a closed-ended Vault once LendingProtocolV1_1 is enabled, so this Vault must
    // define a SubscriptionDate/RedemptionDate pair and this method must wait for the ledger to pass
    // SubscriptionDate before attaching a LoanBroker to it, below.
    //
    // SubscriptionDate must also leave enough real time for the VaultDeposit below to land before it -- deposits
    // into a closed-ended Vault are only accepted before SubscriptionDate. A 5-second buffer is enough on a local
    // rippled node with near-instant round trips, but against a real network (e.g. Devnet, ~4-5s ledger closes plus
    // RPC latency for every call between VaultCreate and VaultDeposit) that window routinely closes before the
    // deposit is submitted, and rippled rejects it with tecEXPIRED.
    //
    // RedemptionDate must also clear the Loan's own finalPayment date (StartDate + PaymentTotal * PaymentInterval,
    // plus rippled's kLoanRedemptionBuffer), or the LoanSet submitted after this setup returns tecNO_PERMISSION.
    // StartDate is whenever LoanSet actually validates, which is after this method already waited past
    // SubscriptionDate and closed ledgers for LoanBrokerSet and LoanBrokerCoverDeposit, so a window sized to just
    // the loan term leaves no slack for that setup latency. Pad it generously; xrpld allows an investment period
    // of up to VaultCreate.MAX_INVESTMENT_PERIOD_SECONDS (~30 years), so there is ample room.
    final UnsignedLong subscriptionDate = instantToXrpTimestamp(getMinExpirationTime().plus(Duration.ofSeconds(60)));
    final UnsignedLong redemptionDate = subscriptionDate.plus(
      VaultCreate.MIN_INVESTMENT_PERIOD_SECONDS.plus(UnsignedLong.valueOf(3600))
    );

    final VaultCreate vaultCreate = VaultCreate.builder()
      .account(brokerKeyPair.publicKey().deriveAddress())
      .fee(fee)
      .sequence(brokerAccountInfo.accountData().sequence())
      .asset(Issue.XRP)
      .assetsMaximum(Amount.of("10000000000"))
      .withdrawalPolicy(WithdrawalPolicy.FIRST_COME_FIRST_SERVE)
      .vaultKind(VaultKind.CLOSED_ENDED)
      .subscriptionDate(subscriptionDate)
      .redemptionDate(redemptionDate)
      .signingPublicKey(brokerKeyPair.publicKey())
      .build();

    final SingleSignedTransaction<VaultCreate> signedVaultCreate = signatureService.sign(
      brokerKeyPair.privateKey(), vaultCreate
    );
    final SubmitResult<VaultCreate> vaultResult = xrplClient.submit(signedVaultCreate);
    assertThat(vaultResult.engineResult()).isEqualTo(SUCCESS_STATUS);
    this.scanForResult(() -> this.getValidatedTransaction(signedVaultCreate.hash(), VaultCreate.class));

    final LedgerEntryResult<VaultObject> vaultEntry = xrplClient.ledgerEntry(
      LedgerEntryRequestParams.vault(
        VaultLedgerEntryParams.builder()
          .owner(brokerKeyPair.publicKey().deriveAddress())
          .seq(vaultCreate.sequence())
          .build(),
        LedgerSpecifier.VALIDATED
      )
    );
    final VaultObject vault = vaultEntry.node();
    assertThat(vault.vaultKind()).isEqualTo(VaultKind.CLOSED_ENDED);
    assertThat(vault.subscriptionDate()).hasValue(subscriptionDate);
    assertThat(vault.redemptionDate()).hasValue(redemptionDate);
    // See lendingProtocolLifecycle() for why this asserts a floor rather than an exact LEVersion.
    assertThat(vault.leVersion().longValue()).isGreaterThanOrEqualTo(1L);
    final Hash256 vaultId = vault.index();

    final AccountInfoResult depositorAccountInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(depositorKeyPair.publicKey().deriveAddress())
    );

    final VaultDeposit vaultDeposit = VaultDeposit.builder()
      .account(depositorKeyPair.publicKey().deriveAddress())
      .fee(fee)
      .sequence(depositorAccountInfo.accountData().sequence())
      .vaultId(vaultId)
      .amount(XrpCurrencyAmount.ofDrops(5000000))
      .signingPublicKey(depositorKeyPair.publicKey())
      .build();

    final SingleSignedTransaction<VaultDeposit> signedDeposit = signatureService.sign(
      depositorKeyPair.privateKey(), vaultDeposit
    );
    final SubmitResult<VaultDeposit> depositResult = xrplClient.submit(signedDeposit);
    assertThat(depositResult.engineResult()).isEqualTo(SUCCESS_STATUS);
    this.scanForResult(() -> this.getValidatedTransaction(signedDeposit.hash(), VaultDeposit.class));

    // LoanBrokerSet requires the Vault to be past its SubscriptionDate once it is closed-ended.
    awaitSubscriptionDatePassed(subscriptionDate);

    brokerAccountInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(brokerKeyPair.publicKey().deriveAddress())
    );

    final LoanBrokerSet loanBrokerSet = LoanBrokerSet.builder()
      .account(brokerKeyPair.publicKey().deriveAddress())
      .fee(fee)
      .sequence(brokerAccountInfo.accountData().sequence())
      .vaultId(vaultId)
      .debtMaximum(Amount.of("5000000000"))
      .signingPublicKey(brokerKeyPair.publicKey())
      .build();

    final SingleSignedTransaction<LoanBrokerSet> signedBrokerSet = signatureService.sign(
      brokerKeyPair.privateKey(), loanBrokerSet
    );
    final SubmitResult<LoanBrokerSet> brokerSetResult = xrplClient.submit(signedBrokerSet);
    assertThat(brokerSetResult.engineResult()).isEqualTo(SUCCESS_STATUS);
    this.scanForResult(() -> this.getValidatedTransaction(signedBrokerSet.hash(), LoanBrokerSet.class));

    final LedgerEntryResult<LoanBrokerObject> brokerEntry = xrplClient.ledgerEntry(
      LedgerEntryRequestParams.loanBroker(
        LoanBrokerLedgerEntryParams.builder()
          .owner(brokerKeyPair.publicKey().deriveAddress())
          .seq(loanBrokerSet.sequence())
          .build(),
        LedgerSpecifier.VALIDATED
      )
    );
    final Hash256 loanBrokerId = brokerEntry.node().index();

    brokerAccountInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(brokerKeyPair.publicKey().deriveAddress())
    );

    final LoanBrokerCoverDeposit coverDeposit = LoanBrokerCoverDeposit.builder()
      .account(brokerKeyPair.publicKey().deriveAddress())
      .fee(fee)
      .sequence(brokerAccountInfo.accountData().sequence())
      .loanBrokerId(loanBrokerId)
      .amount(XrpCurrencyAmount.ofDrops(5000000))
      .signingPublicKey(brokerKeyPair.publicKey())
      .build();

    final SingleSignedTransaction<LoanBrokerCoverDeposit> signedCoverDeposit = signatureService.sign(
      brokerKeyPair.privateKey(), coverDeposit
    );
    final SubmitResult<LoanBrokerCoverDeposit> coverResult = xrplClient.submit(signedCoverDeposit);
    assertThat(coverResult.engineResult()).isEqualTo(SUCCESS_STATUS);
    this.scanForResult(() -> this.getValidatedTransaction(signedCoverDeposit.hash(), LoanBrokerCoverDeposit.class));

    return loanBrokerId;
  }

  /**
   * Waits for the ledger's close time to pass {@code subscriptionDate}. {@link AbstractIT#scanForResult} caps its
   * wait at {@link AbstractIT#AT_MOST_INTERVAL} (30 seconds), which is too short once SubscriptionDate is padded out
   * far enough to survive real network latency (see setupLoanBrokerAndXrpVault()), so this polls with its own,
   * longer timeout instead.
   */
  private void awaitSubscriptionDatePassed(UnsignedLong subscriptionDate) {
    given()
      .pollInterval(POLL_INTERVAL)
      .atMost(Duration.ofSeconds(120))
      .await()
      .until(
        this::getValidatedLedger,
        ledgerResult -> FluentCompareTo.is(ledgerResult.ledger().closeTime().orElse(UnsignedLong.ZERO))
          .greaterThan(subscriptionDate)
      );
  }

  /**
   * Sets up a signer list with two signers on the given account (quorum=2, each weight=1).
   */
  private void setupSignerList(
    KeyPair accountKeyPair,
    KeyPair signer1KeyPair,
    KeyPair signer2KeyPair,
    XrpCurrencyAmount fee
  ) throws JsonRpcClientErrorException, JsonProcessingException {
    final AccountInfoResult accountInfo = this.scanForResult(
      () -> this.getValidatedAccountInfo(accountKeyPair.publicKey().deriveAddress())
    );

    final SignerListSet signerListSet = SignerListSet.builder()
      .account(accountKeyPair.publicKey().deriveAddress())
      .fee(fee)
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

    final SingleSignedTransaction<SignerListSet> signedSignerListSet = signatureService.sign(
      accountKeyPair.privateKey(), signerListSet
    );
    final SubmitResult<SignerListSet> submitResult = xrplClient.submit(signedSignerListSet);
    assertThat(submitResult.engineResult()).isEqualTo(SUCCESS_STATUS);

    this.scanForResult(
      () -> this.getValidatedAccountInfo(accountKeyPair.publicKey().deriveAddress()),
      infoResult -> infoResult.accountData().signerLists().size() == 1
    );
  }
}
