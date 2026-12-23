package org.xrpl.xrpl4j.model.ledger;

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

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.google.common.annotations.Beta;
import com.google.common.primitives.UnsignedInteger;
import com.google.common.primitives.UnsignedLong;
import com.ripple.cryptoconditions.Condition;
import org.immutables.value.Value;
import org.xrpl.xrpl4j.model.flags.Flags;
import org.xrpl.xrpl4j.model.transactions.Address;
import org.xrpl.xrpl4j.model.transactions.CurrencyAmount;
import org.xrpl.xrpl4j.model.transactions.EscrowCancel;
import org.xrpl.xrpl4j.model.transactions.EscrowConditionNormalizer;
import org.xrpl.xrpl4j.model.transactions.EscrowCreate;
import org.xrpl.xrpl4j.model.transactions.EscrowFinish;
import org.xrpl.xrpl4j.model.transactions.Hash256;

import java.util.Optional;

/**
 * Represents a held payment of XRP, IOU tokens, or MPT tokens waiting to be executed or canceled. An
 * {@link EscrowCreate} transaction creates an {@link EscrowObject} in the ledger. A successful {@link EscrowFinish} or
 * {@link EscrowCancel} transaction deletes the object.
 *
 * <p>If the {@link EscrowObject} has a crypto-condition, the payment can only succeed if an {@link EscrowFinish}
 * transaction provides the corresponding fulfillment that satisfies the condition (the only supported crypto-condition
 * type is PREIMAGE-SHA-256). If the {@link EscrowObject} has a {@link EscrowObject#finishAfter()} time, the held
 * payment can only execute after that time.
 *
 * <p>With the TokenEscrow amendment, escrows can hold IOU tokens (trustline-based) or MPT tokens (Multi-Purpose
 * Tokens) in addition to XRP. The transfer rate or transfer fee is locked at escrow creation time.
 */
@Value.Immutable
@JsonSerialize(as = ImmutableEscrowObject.class)
@JsonDeserialize(as = ImmutableEscrowObject.class)
public interface EscrowObject extends LedgerObject {

  /**
   * Construct a builder for this class.
   *
   * @return An {@link ImmutableEscrowObject.Builder}.
   */
  static ImmutableEscrowObject.Builder builder() {
    return ImmutableEscrowObject.builder();
  }

  /**
   * The type of ledger object, which is always "Escrow".
   *
   * @return Always {@link org.xrpl.xrpl4j.model.ledger.LedgerObject.LedgerEntryType#ESCROW}.
   */
  @JsonProperty("LedgerEntryType")
  @Value.Derived
  default LedgerEntryType ledgerEntryType() {
    return LedgerEntryType.ESCROW;
  }

  /**
   * The {@link Address} of the owner (sender) of this held payment. This is the account that provided the tokens, and
   * gets them back if the held payment is canceled.
   *
   * @return The {@link Address} of the owner of this escrow.
   */
  @JsonProperty("Account")
  Address account();

  /**
   * The destination {@link Address} where the tokens are paid if the held payment is successful.
   *
   * @return The {@link Address} of the destination of this escrow.
   */
  @JsonProperty("Destination")
  Address destination();

  /**
   * The number of tokens to be delivered by the held payment.
   *
   * <p>Can be one of:
   * <ul>
   *   <li>{@link org.xrpl.xrpl4j.model.transactions.XrpCurrencyAmount} - XRP in drops</li>
   *   <li>{@link org.xrpl.xrpl4j.model.transactions.IssuedCurrencyAmount} - IOU tokens</li>
   *   <li>{@link org.xrpl.xrpl4j.model.transactions.MptCurrencyAmount} - MPT tokens</li>
   * </ul>
   *
   * @return A {@link CurrencyAmount} denoting the amount.
   */
  @JsonProperty("Amount")
  CurrencyAmount amount();

  /**
   * The transfer rate or transfer fee locked at escrow creation time. This field is present only for IOU or MPT escrows
   * (not XRP escrows).
   *
   * <p>For IOU tokens, this represents the transfer rate (in billionths of a unit) from the issuer's
   * {@code TransferRate} setting at the time of escrow creation. For MPT tokens, this represents the transfer fee (in
   * ten-thousandths of a basis point) from the MPT issuance's {@code TransferFee} setting at the time of escrow
   * creation.
   *
   * <p>This value is used during {@link org.xrpl.xrpl4j.model.transactions.EscrowFinish} to apply the correct fee,
   * even if the issuer changes their transfer rate/fee after the escrow was created.
   *
   * @return An {@link Optional} of type {@link UnsignedInteger} representing the locked transfer rate or fee.
   */
  @JsonProperty("TransferRate")
  Optional<UnsignedInteger> transferRate();

  /**
   * A hint indicating which page of the issuer's owner directory links to this object, in case the directory consists
   * of multiple pages. This field is present only when the issuer is neither the source nor the destination of the
   * escrow (i.e., for IOU or MPT escrows where a third-party issuer is involved).
   *
   * @return An {@link Optional} of type {@link String} containing the issuer node hint.
   */
  @JsonProperty("IssuerNode")
  Optional<String> issuerNode();


  /**
   * A PREIMAGE-SHA-256 crypto-condition in DER hexadecimal encoding. If present, the
   * {@link org.xrpl.xrpl4j.model.transactions.EscrowFinish} transaction must contain a fulfillment that satisfies this
   * condition.
   *
   * <p>If this field is empty, developers should check if {@link #conditionRawValue()} is also empty. If
   * {@link #conditionRawValue()} is present, it means that the ledger contains a condition that a {@link Condition}
   * cannot represent exactly.</p>
   *
   * @return An {@link Optional} of type {@link Condition} containing the escrow condition.
   *
   * @see "https://tools.ietf.org/html/draft-thomas-crypto-conditions-04#section-8.1"
   */
  @JsonIgnore
  Optional<Condition> condition();

  /**
   * The raw, hex-encoded crypto-condition of the escrow, exactly as it appears in the ledger. This field is only
   * present if a {@link Condition} cannot represent that value exactly, in which case {@link #condition()} is empty.
   *
   * <p>xrpld accepts some conditions that a {@link Condition} cannot represent exactly, such as conditions with a DER
   * length field that is padded with leading zeros. Developers should set {@link #condition()} and leave this field
   * empty when constructing a new {@link EscrowObject}. If this field is set to a value that a {@link Condition} can
   * represent, the value is moved to {@link #condition()}. Use {@link #conditionHex()} to read the hex-encoded
   * condition in either case.</p>
   *
   * <p>The {@code "Condition"} JSON field is read into this field through a {@link JsonAlias}, and is written from
   * {@link #conditionHex()}.</p>
   *
   * @return An {@link Optional} {@link String} containing the hex-encoded condition.
   */
  @JsonProperty(value = "conditionRawValue", access = JsonProperty.Access.WRITE_ONLY)
  @JsonAlias("Condition")
  Optional<String> conditionRawValue();

  /**
   * The hex-encoded value of the {@code "Condition"} field, taken from whichever of {@link #condition()} and
   * {@link #conditionRawValue()} is present.
   *
   * @return An {@link Optional} {@link String} that is empty only if the escrow has no condition.
   */
  @JsonProperty("Condition")
  default Optional<String> conditionHex() {
    return EscrowConditionNormalizer.toHex(condition(), conditionRawValue());
  }

  /**
   * The held payment can be canceled if and only if this field is present and the time it specifies has passed.
   * Specifically, this is specified as
   * <a href="https://xrpl.org/basic-data-types.html#specifying-time">seconds since the Ripple Epoch</a> and
   * it "has passed" if it's earlier than the close time of the previous validated ledger.
   *
   * @return An {@link Optional} of type {@link UnsignedLong} representing the cancel after time.
   */
  @JsonProperty("CancelAfter")
  Optional<UnsignedLong> cancelAfter();

  /**
   * The time, in <a href="https://xrpl.org/basic-data-types.html#specifying-time">seconds since the Ripple Epoch</a>,
   * after which this held payment can be finished. Any {@link org.xrpl.xrpl4j.model.transactions.EscrowFinish}
   * transaction before this time fails. (Specifically, this is compared with the close time of the previous validated
   * ledger.)
   *
   * @return An {@link Optional} of type {@link UnsignedLong} representing the finish after time.
   */
  @JsonProperty("FinishAfter")
  Optional<UnsignedLong> finishAfter();

  /**
   * A bit-map of boolean flags. No flags are defined for the {@link EscrowObject} type, so this value is always 0.
   *
   * @return Always {@link Flags#UNSET}.
   */
  @JsonProperty("Flags")
  @Value.Derived
  default Flags flags() {
    return Flags.UNSET;
  }

  /**
   * An arbitrary tag to further specify the source for this held payment, such as a hosted recipient at the owner's
   * address.
   *
   * @return An {@link Optional} of type {@link UnsignedInteger} representing the tag of the owner account.
   */
  @JsonProperty("SourceTag")
  Optional<UnsignedInteger> sourceTag();

  /**
   * An arbitrary tag to further specify the destination for this held payment, such as a hosted recipient at the
   * destination address.
   *
   * @return An {@link Optional} of type {@link UnsignedInteger} representing the tag of the destination account.
   */
  @JsonProperty("DestinationTag")
  Optional<UnsignedInteger> destinationTag();

  /**
   * A hint indicating which page of the owner directory links to this object, in case the directory consists of
   * multiple pages.
   *
   *
   * <p>Note: The object does not contain a direct link to the owner directory containing it, since that value can be
   * derived from the Account.</p>
   *
   * @return An {@link Optional} of type {@link String} containing the owner node hint.
   */
  @JsonProperty("OwnerNode")
  Optional<String> ownerNode();

  /**
   * A hint indicating which page of the destination's owner directory links to this object, in case the directory
   * consists of multiple pages. Omitted on escrows created before enabling the
   * <a href="https://xrpl.org/known-amendments.html#fix1523">fix1523 amendment</a>.
   *
   * @return An {@link Optional} of type {@link String} containing the destination node hint.
   */
  @JsonProperty("DestinationNode")
  Optional<String> destinationNode();

  /**
   * The identifying hash of the transaction that most recently modified this object.
   *
   * @return A {@link Hash256} containing the previous transaction hash.
   */
  @JsonProperty("PreviousTxnID")
  Optional<Hash256> previousTransactionId();

  /**
   * The index of the ledger that contains the transaction that most recently modified this object.
   *
   * @return An {@link Optional} of type {@link UnsignedInteger} representing the previous transaction ledger sequence.
   */
  @JsonProperty("PreviousTxnLgrSeq")
  Optional<UnsignedInteger> previousTransactionLedgerSequence();

  /**
   * The account that is sponsoring the reserve for this Escrow object. If present, the sponsor is responsible
   * for the reserve requirement of this object instead of the owner.
   *
   * <p>This field will be marked {@link com.google.common.annotations.Beta} until the featureSponsorship
   * amendment is enabled on mainnet. Its API is subject to change.</p>
   *
   * @return An optionally-present {@link Address} of the sponsoring account.
   */
  @Beta
  @JsonProperty("Sponsor")
  Optional<Address> sponsor();

  /**
   * The unique ID of this {@link EscrowObject}.
   *
   * @return A {@link Hash256} containing the ID.
   */
  Hash256 index();

  /**
   * Normalization method to ensure that at most one of {@link #condition()} and {@link #conditionRawValue()} is
   * present.
   *
   * <p>Storing only one of them means that clearing or replacing {@link #condition()} on a copy of this object cannot
   * leave a stale raw value behind. If both fields are set, they must be equivalent.</p>
   *
   * @return A normalized {@link EscrowObject}.
   */
  @Value.Check
  default EscrowObject normalizeCondition() {
    return EscrowConditionNormalizer.normalizeToOne(
      this,
      condition(),
      conditionRawValue(),
      condition -> EscrowObject.builder().from(this)
        .condition(condition)
        .conditionRawValue(Optional.empty())
        .build()
    );
  }
}
