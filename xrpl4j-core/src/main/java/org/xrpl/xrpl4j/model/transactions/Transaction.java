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

import com.fasterxml.jackson.annotation.JsonAnyGetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.google.common.annotations.Beta;
import com.google.common.base.Preconditions;
import com.google.common.collect.BiMap;
import com.google.common.collect.ImmutableBiMap.Builder;
import com.google.common.collect.ImmutableSet;
import com.google.common.primitives.UnsignedInteger;
import com.google.common.primitives.UnsignedLong;
import org.immutables.value.Value;
import org.immutables.value.Value.Default;
import org.slf4j.LoggerFactory;
import org.xrpl.xrpl4j.crypto.keys.PublicKey;
import org.xrpl.xrpl4j.crypto.signing.Signature;
import org.xrpl.xrpl4j.model.flags.SponsorFlags;
import org.xrpl.xrpl4j.model.flags.TransactionFlags;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Provides an abstract interface for all concrete XRPL transactions.
 */
public interface Transaction {

  /**
   * A bidirectional map of immutable transaction types to their corresponding {@link TransactionType}.
   *
   * <p>This is useful for polymorphic Jackson deserialization.
   */
  BiMap<Class<? extends Transaction>, TransactionType> typeMap =
    new Builder<Class<? extends Transaction>, TransactionType>()
      .put(ImmutableAccountSet.class, TransactionType.ACCOUNT_SET)
      .put(ImmutableAccountDelete.class, TransactionType.ACCOUNT_DELETE)
      .put(ImmutableCheckCancel.class, TransactionType.CHECK_CANCEL)
      .put(ImmutableCheckCash.class, TransactionType.CHECK_CASH)
      .put(ImmutableCheckCreate.class, TransactionType.CHECK_CREATE)
      .put(ImmutableCredentialAccept.class, TransactionType.CREDENTIAL_ACCEPT)
      .put(ImmutableCredentialCreate.class, TransactionType.CREDENTIAL_CREATE)
      .put(ImmutableCredentialDelete.class, TransactionType.CREDENTIAL_DELETE)
      .put(ImmutableDelegateSet.class, TransactionType.DELEGATE_SET)
      .put(ImmutableDepositPreAuth.class, TransactionType.DEPOSIT_PRE_AUTH)
      .put(ImmutableEnableAmendment.class, TransactionType.ENABLE_AMENDMENT)
      .put(ImmutableEscrowCancel.class, TransactionType.ESCROW_CANCEL)
      .put(ImmutableEscrowCreate.class, TransactionType.ESCROW_CREATE)
      .put(ImmutableEscrowFinish.class, TransactionType.ESCROW_FINISH)
      .put(ImmutableNfTokenBurn.class, TransactionType.NFTOKEN_BURN)
      .put(ImmutableNfTokenMint.class, TransactionType.NFTOKEN_MINT)
      .put(ImmutableNfTokenAcceptOffer.class, TransactionType.NFTOKEN_ACCEPT_OFFER)
      .put(ImmutableNfTokenCancelOffer.class, TransactionType.NFTOKEN_CANCEL_OFFER)
      .put(ImmutableNfTokenCreateOffer.class, TransactionType.NFTOKEN_CREATE_OFFER)
      .put(ImmutableNfTokenModify.class, TransactionType.NFTOKEN_MODIFY)
      .put(ImmutableOfferCancel.class, TransactionType.OFFER_CANCEL)
      .put(ImmutableOfferCreate.class, TransactionType.OFFER_CREATE)
      .put(ImmutablePayment.class, TransactionType.PAYMENT)
      .put(ImmutablePaymentChannelClaim.class, TransactionType.PAYMENT_CHANNEL_CLAIM)
      .put(ImmutablePaymentChannelCreate.class, TransactionType.PAYMENT_CHANNEL_CREATE)
      .put(ImmutablePaymentChannelFund.class, TransactionType.PAYMENT_CHANNEL_FUND)
      .put(ImmutablePermissionedDomainSet.class, TransactionType.PERMISSIONED_DOMAIN_SET)
      .put(ImmutablePermissionedDomainDelete.class, TransactionType.PERMISSIONED_DOMAIN_DELETE)
      .put(ImmutableSetFee.class, TransactionType.SET_FEE)
      .put(ImmutableSetRegularKey.class, TransactionType.SET_REGULAR_KEY)
      .put(ImmutableSignerListSet.class, TransactionType.SIGNER_LIST_SET)
      .put(ImmutableTrustSet.class, TransactionType.TRUST_SET)
      .put(ImmutableTicketCreate.class, TransactionType.TICKET_CREATE)
      .put(ImmutableUnlModify.class, TransactionType.UNL_MODIFY)
      .put(ImmutableAmmBid.class, TransactionType.AMM_BID)
      .put(ImmutableAmmCreate.class, TransactionType.AMM_CREATE)
      .put(ImmutableAmmDeposit.class, TransactionType.AMM_DEPOSIT)
      .put(ImmutableAmmVote.class, TransactionType.AMM_VOTE)
      .put(ImmutableAmmWithdraw.class, TransactionType.AMM_WITHDRAW)
      .put(ImmutableAmmDelete.class, TransactionType.AMM_DELETE)
      .put(ImmutableClawback.class, TransactionType.CLAWBACK)
      .put(ImmutableXChainAccountCreateCommit.class, TransactionType.XCHAIN_ACCOUNT_CREATE_COMMIT)
      .put(ImmutableXChainAddAccountCreateAttestation.class, TransactionType.XCHAIN_ADD_ACCOUNT_CREATE_ATTESTATION)
      .put(ImmutableXChainAddClaimAttestation.class, TransactionType.XCHAIN_ADD_CLAIM_ATTESTATION)
      .put(ImmutableXChainClaim.class, TransactionType.XCHAIN_CLAIM)
      .put(ImmutableXChainCommit.class, TransactionType.XCHAIN_COMMIT)
      .put(ImmutableXChainCreateBridge.class, TransactionType.XCHAIN_CREATE_BRIDGE)
      .put(ImmutableXChainCreateClaimId.class, TransactionType.XCHAIN_CREATE_CLAIM_ID)
      .put(ImmutableXChainModifyBridge.class, TransactionType.XCHAIN_MODIFY_BRIDGE)
      .put(ImmutableDidSet.class, TransactionType.DID_SET)
      .put(ImmutableDidDelete.class, TransactionType.DID_DELETE)
      .put(ImmutableOracleSet.class, TransactionType.ORACLE_SET)
      .put(ImmutableOracleDelete.class, TransactionType.ORACLE_DELETE)
      .put(ImmutableMpTokenAuthorize.class, TransactionType.MPT_AUTHORIZE)
      .put(ImmutableMpTokenIssuanceCreate.class, TransactionType.MPT_ISSUANCE_CREATE)
      .put(ImmutableMpTokenIssuanceDestroy.class, TransactionType.MPT_ISSUANCE_DESTROY)
      .put(ImmutableMpTokenIssuanceSet.class, TransactionType.MPT_ISSUANCE_SET)
      .put(ImmutableConfidentialMptConvert.class, TransactionType.CONFIDENTIAL_MPT_CONVERT)
      .put(ImmutableConfidentialMptSend.class, TransactionType.CONFIDENTIAL_MPT_SEND)
      .put(ImmutableConfidentialMptMergeInbox.class, TransactionType.CONFIDENTIAL_MPT_MERGE_INBOX)
      .put(ImmutableConfidentialMptConvertBack.class, TransactionType.CONFIDENTIAL_MPT_CONVERT_BACK)
      .put(ImmutableConfidentialMptClawback.class, TransactionType.CONFIDENTIAL_MPT_CLAWBACK)
      .put(ImmutableUnknownTransaction.class, TransactionType.UNKNOWN)
      .put(ImmutableAmmClawback.class, TransactionType.AMM_CLAWBACK)
      .put(ImmutableVaultCreate.class, TransactionType.VAULT_CREATE)
      .put(ImmutableVaultSet.class, TransactionType.VAULT_SET)
      .put(ImmutableVaultDelete.class, TransactionType.VAULT_DELETE)
      .put(ImmutableVaultDeposit.class, TransactionType.VAULT_DEPOSIT)
      .put(ImmutableVaultWithdraw.class, TransactionType.VAULT_WITHDRAW)
      .put(ImmutableVaultClawback.class, TransactionType.VAULT_CLAWBACK)
      .put(ImmutableBatch.class, TransactionType.BATCH)
      .put(ImmutableLoanBrokerSet.class, TransactionType.LOAN_BROKER_SET)
      .put(ImmutableLoanBrokerDelete.class, TransactionType.LOAN_BROKER_DELETE)
      .put(ImmutableLoanBrokerCoverDeposit.class, TransactionType.LOAN_BROKER_COVER_DEPOSIT)
      .put(ImmutableLoanBrokerCoverWithdraw.class, TransactionType.LOAN_BROKER_COVER_WITHDRAW)
      .put(ImmutableLoanBrokerCoverClawback.class, TransactionType.LOAN_BROKER_COVER_CLAWBACK)
      .put(ImmutableLoanSet.class, TransactionType.LOAN_SET)
      .put(ImmutableLoanDelete.class, TransactionType.LOAN_DELETE)
      .put(ImmutableLoanManage.class, TransactionType.LOAN_MANAGE)
      .put(ImmutableLoanPay.class, TransactionType.LOAN_PAY)
      .put(ImmutableSponsorshipTransfer.class, TransactionType.SPONSORSHIP_TRANSFER)
      .put(ImmutableSponsorshipSet.class, TransactionType.SPONSORSHIP_SET)
      .build();

  /**
   * The unique {@link Address} of the account that initiated this transaction.
   *
   * @return The {@link Address} of the account submitting this transaction.
   */
  @JsonProperty("Account")
  Address account();

  /**
   * The type of transaction.
   *
   * @return A {@link TransactionType}.
   */
  @JsonProperty("TransactionType")
  @Value.Default // must be Default rather than Derived, otherwise Jackson treats "TransactionType" as an unknownField
  default TransactionType transactionType() {
    return typeMap.get(this.getClass());
  }

  /**
   * The {@link String} representation of an integer amount of XRP, in drops, to be destroyed as a cost for distributing
   * this Payment transaction to the network.
   *
   * <p>This field is auto-fillable
   *
   * <p>Defaults to zero when not supplied, so a transaction can be built before its fee is known and priced
   * afterward (e.g., via {@code FeeUtils.computeFee(FeeParams)}). {@code TransactionSigner.sign()} and
   * {@code TransactionSigner.sponsorSign()} reject a zero fee, so compute a real one before signing.
   *
   * @return An {@link XrpCurrencyAmount} representing the transaction cost.
   *
   * @see "https://xrpl.org/transaction-common-fields.html#auto-fillable-fields"
   */
  @JsonProperty("Fee")
  @Default
  default XrpCurrencyAmount fee() {
    return XrpCurrencyAmount.of(UnsignedLong.ZERO);
  }

  /**
   * The sequence number of the account submitting the {@link Transaction}. A {@link Transaction} is only valid if the
   * Sequence number is exactly 1 greater than the previous transaction from the same account.
   *
   * <p>This field is auto-fillable
   *
   * @return An {@link UnsignedInteger} representing the sequence of the transaction.
   *
   * @see "https://xrpl.org/transaction-common-fields.html#auto-fillable-fields"
   */
  @Value.Default
  @JsonProperty("Sequence")
  default UnsignedInteger sequence() {
    return UnsignedInteger.ZERO;
  }

  /**
   * The sequence number of the {@link org.xrpl.xrpl4j.model.ledger.TicketObject} to use in place of a
   * {@link #sequence()} number. If this is provided, {@link #sequence()} must be 0. Cannot be used with
   * {@link #accountTransactionId()}.
   *
   * @return An {@link UnsignedInteger} representing the ticket sequence of the transaction.
   */
  @JsonProperty("TicketSequence")
  Optional<UnsignedInteger> ticketSequence();

  /**
   * Hash value identifying another transaction. If provided, this {@link Transaction} is only valid if the sending
   * account's previously-sent transaction matches the provided hash.
   *
   * @return An {@link Optional} of type {@link Hash256} containing the account transaction ID.
   */
  @JsonProperty("AccountTxnID")
  Optional<Hash256> accountTransactionId();

  /**
   * Highest ledger index this transaction can appear in. Specifying this field places a strict upper limit on how long
   * the transaction can wait to be validated or rejected.
   *
   * @return An {@link Optional} of type {@link UnsignedInteger} representing the last ledger sequence.
   */
  @JsonProperty("LastLedgerSequence")
  Optional<UnsignedInteger> lastLedgerSequence();

  /**
   * Additional arbitrary information used to identify this {@link Transaction}.
   *
   * @return A {@link List} of {@link MemoWrapper}s.
   */
  @JsonProperty("Memos")
  @JsonInclude(JsonInclude.Include.NON_EMPTY)
  List<MemoWrapper> memos();

  /**
   * Array of {@link SignerWrapper}s that represent a multi-signature which authorizes this {@link Transaction}.
   *
   * @return A {@link List} of {@link SignerWrapper}s.
   */
  @JsonProperty("Signers")
  @JsonInclude(JsonInclude.Include.NON_EMPTY)
  List<SignerWrapper> signers();

  /**
   * Arbitrary {@link UnsignedInteger} used to identify the reason for this {@link Transaction}, or a sender on whose
   * behalf this {@link Transaction} is made.
   *
   * @return An {@link Optional} {@link UnsignedInteger} representing the source account's tag.
   */
  @JsonProperty("SourceTag")
  Optional<UnsignedInteger> sourceTag();

  /**
   * The {@link PublicKey} that corresponds to the private key used to sign this transaction. If an empty string, ie
   * {@link PublicKey#MULTI_SIGN_PUBLIC_KEY}, indicates a multi-signature is present in the
   * {@link Transaction#signers()} field instead.
   *
   * @return A {@link PublicKey} containing the public key of the account submitting the transaction, or
   *   {@link PublicKey#MULTI_SIGN_PUBLIC_KEY} if the transaction is multi-signed.
   */
  @JsonInclude(JsonInclude.Include.NON_ABSENT)
  @JsonProperty("SigningPubKey")
  @Value.Default
  default PublicKey signingPublicKey() {
    return PublicKey.MULTI_SIGN_PUBLIC_KEY;
  }

  /**
   * The signature that verifies this transaction as originating from the account it says it is from.
   *
   * <p>This field is automatically added when signing this {@link Transaction}.
   *
   * @return An {@link Optional} {@link String} containing the transaction signature.
   */
  @JsonProperty("TxnSignature")
  Optional<Signature> transactionSignature();

  @JsonProperty("NetworkID")
  Optional<NetworkId> networkId();

  /**
   * The account that is sponsoring the transaction fee and/or reserve requirements. If specified, the sponsor will pay
   * the transaction fee and/or cover reserve requirements instead of the transaction sender.
   *
   * <p>This field will be marked {@link com.google.common.annotations.Beta} until the featureSponsorship amendment
   * is enabled on mainnet. Its API is subject to change.</p>
   *
   * @return An {@link Optional} {@link Address} of the sponsoring account.
   */
  @Beta
  @JsonProperty("Sponsor")
  Optional<Address> sponsor();

  /**
   * Flags indicating what type of sponsorship this transaction uses. The flags are:
   * <ul>
   *   <li>tfSponsorFee (1) - The sponsor is paying the transaction fee</li>
   *   <li>tfSponsorReserve (2) - The sponsor is covering reserve requirements</li>
   * </ul>
   *
   * <p>This field will be marked {@link com.google.common.annotations.Beta} until the featureSponsorship amendment
   * is enabled on mainnet. Its API is subject to change.</p>
   *
   * @return An {@link Optional} {@link SponsorFlags} containing the sponsor flags.
   */
  @Beta
  @JsonProperty("SponsorFlags")
  Optional<SponsorFlags> sponsorFlags();

  /**
   * Contains the signing information for the sponsor. This field is required if the transaction is sponsored and the
   * sponsor is not using a pre-funded Sponsorship object. The sponsor can sign with either a single signature or
   * multi-signature.
   *
   * <p>This field will be marked {@link com.google.common.annotations.Beta} until the featureSponsorship amendment
   * is enabled on mainnet. Its API is subject to change.</p>
   *
   * @return An {@link Optional} {@link SponsorSignature} containing the sponsor's signature information.
   */
  @Beta
  @JsonProperty("SponsorSignature")
  Optional<SponsorSignature> sponsorSignature();

  /**
   * The set of {@link TransactionType}s that are pseudo-transactions: emitted by the ledger itself during consensus
   * and never signed or submitted by an account. xrpld rejects any pseudo-transaction that arrives from a user, so
   * these types are also never valid as inner transactions of a {@link Batch}.
   */
  Set<TransactionType> PSEUDO_TRANSACTION_TYPES = ImmutableSet.of(
    TransactionType.ENABLE_AMENDMENT,
    TransactionType.SET_FEE,
    TransactionType.UNL_MODIFY
  );

  /**
   * The set of {@link TransactionType}s for which reserve sponsorship ({@code spfSponsorReserve}) is allowed, per
   * rippled's {@code isReserveSponsorAllowed} allow-list.
   */
  Set<TransactionType> RESERVE_SPONSOR_ALLOWED_TYPES = ImmutableSet.of(
    TransactionType.DELEGATE_SET,
    TransactionType.DEPOSIT_PRE_AUTH,
    TransactionType.PAYMENT,
    TransactionType.SIGNER_LIST_SET,
    TransactionType.CHECK_CANCEL,
    TransactionType.CHECK_CASH,
    TransactionType.CHECK_CREATE,
    TransactionType.ESCROW_CANCEL,
    TransactionType.ESCROW_CREATE,
    TransactionType.ESCROW_FINISH,
    TransactionType.PAYMENT_CHANNEL_CLAIM,
    TransactionType.PAYMENT_CHANNEL_CREATE,
    TransactionType.PAYMENT_CHANNEL_FUND,
    TransactionType.CLAWBACK,
    TransactionType.MPT_AUTHORIZE,
    TransactionType.MPT_ISSUANCE_CREATE,
    TransactionType.MPT_ISSUANCE_DESTROY,
    TransactionType.MPT_ISSUANCE_SET,
    TransactionType.TRUST_SET,
    TransactionType.CREDENTIAL_ACCEPT,
    TransactionType.CREDENTIAL_CREATE,
    TransactionType.CREDENTIAL_DELETE,
    TransactionType.ACCOUNT_SET,
    TransactionType.SET_REGULAR_KEY,
    TransactionType.SPONSORSHIP_TRANSFER
  );

  /**
   * Validates the sponsorship fields ({@link #sponsor()} and {@link #sponsorFlags()}) on this transaction per XLS-0068.
   * This runs on every concrete {@link Transaction} construction (including JSON deserialization).
   *
   * <p>{@link SponsorshipSet} and {@link SponsorshipTransfer} transactions are exempt from this validation
   * because they use the {@code Sponsor} field differently - to specify the new sponsor in a sponsorship management
   * operation, not to indicate who is sponsoring this transaction's fee/reserve.</p>
   *
   * <p>Per the spec:</p>
   * <ul>
   *   <li>If {@code Sponsor} is present, {@code SponsorFlags} MUST also be present</li>
   *   <li>If {@code SponsorFlags} is present, at least one of {@code spfSponsorFee} or
   *       {@code spfSponsorReserve} MUST be set</li>
   *   <li>{@code SponsorFlags} MUST NOT be present if {@code Sponsor} is not present</li>
   *   <li>{@code spfSponsorReserve} is only permitted for the allow-listed transaction types in
   *       {@link #RESERVE_SPONSOR_ALLOWED_TYPES}, consistent with rippled's {@code isReserveSponsorAllowed}</li>
   *   <li>{@code spfSponsorReserve} MUST NOT be combined with {@link #delegate()}, consistent with rippled's
   *       {@code Transactor::checkSponsor} rejection of reserve sponsorship under permissioned delegation</li>
   * </ul>
   *
   * <p>Additionally, per rippled's {@code Batch::preflight}, when this transaction is an inner transaction of a
   * {@link Batch} transaction (i.e. {@code tfInnerBatchTxn} is set):</p>
   * <ul>
   *   <li>Fee sponsorship ({@code spfSponsorFee}) is not allowed.</li>
   *   <li>An embedded {@link #sponsorSignature()}, if present, must be the "empty" placeholder form (no
   *       {@code TxnSignature}, {@code Signers}, or {@code SigningPubKey}) — inner transactions never carry a
   *       real sponsor signature.</li>
   * </ul>
   * <p>Conversely, outside of an inner Batch transaction, an empty {@link #sponsorSignature()} placeholder is not
   * meaningful and is rejected.</p>
   *
   * @throws IllegalStateException if the sponsorship fields are invalid.
   */
  @Value.Check
  default void checkSponsorshipFields() {
    if (this instanceof SponsorshipSet || this instanceof SponsorshipTransfer) {
      return;
    }

    Optional<Address> sponsor = sponsor();
    Optional<SponsorFlags> sponsorFlags = sponsorFlags();
    boolean isInnerBatchTxn = transactionFlags().tfInnerBatchTxn();

    if (sponsorFlags.isPresent() && !sponsor.isPresent()) {
      throw new IllegalStateException(
        "SponsorFlags must not be present without Sponsor field. " +
          "Per XLS-0068, SponsorFlags requires Sponsor to be set."
      );
    }

    if (sponsor.isPresent() && !sponsorFlags.isPresent()) {
      throw new IllegalStateException(
        "Sponsor field requires SponsorFlags to be set. " +
          "Per XLS-0068, at least one of spfSponsorFee or spfSponsorReserve must be specified."
      );
    }

    if (sponsorFlags.isPresent()) {
      SponsorFlags flags = sponsorFlags.get();
      if (!flags.isValid()) {
        throw new IllegalStateException(
          "SponsorFlags must have at least one flag set (spfSponsorFee=0x01 or spfSponsorReserve=0x02) and " +
            "no other flags. Per XLS-0068, at least one sponsorship type must be specified and any other flag is " +
            "invalid. Current value: " + flags.getValue()
        );
      }

      if (isInnerBatchTxn && flags.spfSponsorFee()) {
        throw new IllegalStateException(
          "Fee sponsorship (spfSponsorFee) is not allowed on an inner Batch transaction (tfInnerBatchTxn is set)."
        );
      }

      if (flags.spfSponsorReserve() && !RESERVE_SPONSOR_ALLOWED_TYPES.contains(transactionType())) {
        throw new IllegalStateException(
          "Reserve sponsorship (spfSponsorReserve) is not allowed for transaction type " + transactionType() + ". " +
            "Per rippled's isReserveSponsorAllowed, only a specific allow-list of transaction types may use " +
            "spfSponsorReserve."
        );
      }

      if (flags.spfSponsorReserve() && delegate().isPresent()) {
        throw new IllegalStateException(
          "Reserve sponsorship (spfSponsorReserve) must not be combined with the Delegate field. " +
            "Per rippled's Transactor::checkSponsor, reserve sponsorship with permissioned delegation is disallowed."
        );
      }
    }

    sponsorSignature().ifPresent(sig -> {
      boolean isEmptySponsorSignature = !sig.transactionSignature().isPresent() && !sig.signers().isPresent();
      if (isInnerBatchTxn) {
        if (!isEmptySponsorSignature) {
          throw new IllegalStateException(
            "SponsorSignature must omit TxnSignature and Signers on an inner Batch transaction " +
              "(tfInnerBatchTxn is set); inner transactions never carry a real sponsor signature."
          );
        }
      } else if (isEmptySponsorSignature) {
        throw new IllegalStateException(
          "SponsorSignature must include either TxnSignature or Signers unless this is an inner Batch " +
            "transaction (tfInnerBatchTxn)."
        );
      } else if (!sponsor.isPresent()) {
        // Per XLS-0068 section 8.3.1, a real (non-placeholder) SponsorSignature may only be present when the
        // transaction is sponsored, i.e. Sponsor (and therefore SponsorFlags) must also be present. It is never
        // valid to supply a SponsorSignature on its own.
        throw new IllegalStateException(
          "SponsorSignature must not be present without Sponsor and SponsorFlags. " +
            "Per XLS-0068, a sponsored transaction must include Sponsor and SponsorFlags alongside " +
            "SponsorSignature (SponsorSignature may only be omitted when using a pre-funded Sponsorship object)."
        );
      }
    });
  }

  /**
   * The delegate account that is sending the transaction on behalf of the {@link #account()}.
   *
   * <p>The way the {@code Delegate} field works is somewhat akin to {@code RegularKey}. The {@link #account()} field
   * is the delegating account, the {@code Delegate} field is the delegate, and the {@link #signingPublicKey()} and
   * {@link #transactionSignature()} are based on the delegate's keys.</p>
   *
   * <p>If a {@code Delegate} has multisign enabled, they can also use that multisign setup on their delegated
   * transactions.</p>
   *
   * <p>The delegate will pay the fees on the transaction, to prevent a delegate from draining an account's XRP via
   * fees. Only the {@link #account()}'s sequence number is incremented, not the {@code Delegate}'s.</p>
   *
   * <p>This field is part of the Permission Delegation feature (XLS-75).</p>
   *
   * @return An {@link Optional} {@link Address} of the delegate account.
   *
   * @see "https://github.com/XRPLF/XRPL-Standards/tree/master/XLS-0075-permission-delegation"
   */
  @JsonProperty("Delegate")
  Optional<Address> delegate();

  /**
   * Validate that the {@link #delegate()} field is not the same as the {@link #account()} field.
   */
  @Value.Check
  default void validateDelegateNotSameAsAccount() {
    delegate().ifPresent(delegateAddress -> {
      Preconditions.checkArgument(
        !delegateAddress.equals(account()),
        "Transaction: Delegate and Account must be different."
      );
    });
  }

  @JsonAnyGetter
  @JsonInclude(Include.NON_ABSENT)
  Map<String, Object> unknownFields();

  /**
   * Get the transaction flags polymorphically. Each transaction type implements its own flags() method with a specific
   * return type.
   *
   * @return The {@link TransactionFlags} for this transaction type.
   */
  @Value.Auxiliary
  @JsonIgnore
  default TransactionFlags transactionFlags() {
    // Design Note: Ideally, `Transaction` would declare a flags() method returning TransactionFlags, with each concrete
    // transaction type overriding it to return a more specific type (e.g., PaymentFlags for Payment).
    // While this pattern compiles in Java using covariant return types, the Immutables annotation processor
    // cannot handle it. Immutables generates a warning that the builder's .from() method will not properly
    // copy flags between instances, creating a subtle source of bugs.
    //
    // Two alternatives were considered:
    // 1. Make Transaction generic: Transaction<T extends TransactionFlags>
    // 2. Use reflection to invoke flags() on the concrete type (current approach)
    //
    // We chose option 2 because:
    // - Making Transaction generic would require changes across the entire codebase (breaking change)
    // - Even with generics, code working with Transaction references would still see TransactionFlags
    //   (not the specific subtype), providing no practical benefit despite the refactoring cost
    // - Reflection is contained to this single helper method and works transparently
    try {
      return (TransactionFlags) this.getClass().getMethod("flags").invoke(this);
    } catch (Exception e) {
      LoggerFactory.getLogger(Transaction.class).error("Failed to invoke flags() method", e);
      return TransactionFlags.EMPTY;
    }
  }

  /**
   * Used to prompt Immutables to add a `withTransactionSignature` builder helper to each Transaction subclass.
   *
   * @param signature The {@link Signature} to associate with this transaction.
   *
   * @return A new {@link Transaction} instance with the provided signature applied.
   */
  @JsonIgnore
  Transaction withTransactionSignature(Signature signature);

  /**
   * Used to prompt Immutables to add a `withSigners` builder helper to each Transaction subclass. Note: For this to
   * work, the input type must be {@link Iterable} and not a concrete collection (to avoid conflicts with other
   * generated builder methods related to collections).
   *
   * @param signers An {@link Iterable} of {@link SignerWrapper}s to be set for this transaction. Each
   *                {@link SignerWrapper} wraps a {@link Signer} conforming to the XRPL transaction JSON structure.
   *
   * @return A new {@link Transaction} instance with the specified signers applied.
   */
  @JsonIgnore
  Transaction withSigners(Iterable<? extends SignerWrapper> signers);
}
