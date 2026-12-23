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

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.google.common.base.Preconditions;
import com.google.common.primitives.UnsignedInteger;
import com.google.common.primitives.UnsignedLong;
import com.ripple.cryptoconditions.Condition;
import org.immutables.value.Value;
import org.xrpl.xrpl4j.model.flags.TransactionFlags;

import java.util.Optional;

/**
 * Sequester XRP, IOU tokens, or MPT tokens until the escrow process either finishes or is canceled.
 *
 * <p>With the TokenEscrow amendment enabled, escrows can hold:
 * <ul>
 *   <li>XRP (as before)</li>
 *   <li>IOU tokens (trustline-based tokens) - requires issuer to enable {@code lsfAllowTrustLineLocking} flag</li>
 *   <li>MPT tokens (Multi-Purpose Tokens) - requires {@code lsfMPTCanEscrow} and {@code lsfMPTCanTransfer} flags</li>
 * </ul>
 */
@Value.Immutable
@JsonSerialize(as = ImmutableEscrowCreate.class)
@JsonDeserialize(as = ImmutableEscrowCreate.class)
public interface EscrowCreate extends Transaction {

  /**
   * Construct a builder for this class.
   *
   * @return An {@link ImmutableEscrowCreate.Builder}.
   */
  static ImmutableEscrowCreate.Builder builder() {
    return ImmutableEscrowCreate.builder();
  }

  /**
   * Set of {@link TransactionFlags}s for this {@link EscrowCreate}, which only allows the {@code tfFullyCanonicalSig}
   * flag, which is deprecated.
   *
   * <p>The value of the flags cannot be set manually, but exists for JSON serialization/deserialization only and for
   * proper signature computation in rippled.
   *
   * @return Always {@link TransactionFlags#EMPTY}.
   */
  @JsonProperty("Flags")
  @Value.Default
  default TransactionFlags flags() {
    return TransactionFlags.EMPTY;
  }

  /**
   * Amount of tokens to deduct from the sender's balance and escrow. Once escrowed, the tokens can either go to the
   * {@link EscrowCreate#destination()} address (after the {@link EscrowCreate#finishAfter()} time) or returned to the
   * sender (after the {@link EscrowCreate#cancelAfter()} time).
   *
   * <p>Can be one of:
   * <ul>
   *   <li>{@link XrpCurrencyAmount} - XRP in drops</li>
   *   <li>{@link IssuedCurrencyAmount} - IOU tokens (requires issuer's {@code lsfAllowTrustLineLocking} flag)</li>
   *   <li>{@link MptCurrencyAmount} - MPT tokens (requires {@code lsfMPTCanEscrow} and {@code lsfMPTCanTransfer}
   *   flags)</li>
   * </ul>
   *
   * @return A {@link CurrencyAmount} representing the amount of the escrow.
   */
  @JsonProperty("Amount")
  CurrencyAmount amount();

  /**
   * Address to receive escrowed tokens.
   *
   * @return The {@link Address} of the destination account.
   */
  @JsonProperty("Destination")
  Address destination();

  /**
   * Arbitrary tag to further specify the destination for this escrowed payment, such as a hosted recipient at the
   * destination address.
   *
   * @return An {@link Optional} of type {@link UnsignedInteger} representing the tag of the destination account.
   */
  @JsonProperty("DestinationTag")
  Optional<UnsignedInteger> destinationTag();

  /**
   * The time, in seconds since the Ripple Epoch, when this escrow expires.
   *
   * <p>This value is immutable - the tokens can only be returned to the sender after this time.
   *
   * @return An {@link Optional} of type {@link UnsignedLong} representing the cancel after time.
   */
  @JsonProperty("CancelAfter")
  Optional<UnsignedLong> cancelAfter();

  /**
   * The time, in seconds since the Ripple Epoch, when the escrowed tokens can be released to the recipient.
   *
   * <p>This value is immutable - the tokens cannot move until this time is reached.
   *
   * @return An {@link Optional} of type {@link UnsignedLong} representing the finish after time.
   */
  @JsonProperty("FinishAfter")
  Optional<UnsignedLong> finishAfter();

  /**
   * Hex value representing a PREIMAGE-SHA-256 crypto-condition. The tokens can only be delivered to the recipient if
   * this condition is fulfilled.
   *
   * <p>If this field is empty, developers should check if {@link #conditionRawValue()} is also empty. If
   * {@link #conditionRawValue()} is present, it means that the ledger contains a condition that a {@link Condition}
   * cannot represent exactly.</p>
   *
   * @return An {@link Optional} of type {@link Condition} containing the escrow condition.
   */
  @JsonIgnore
  Optional<Condition> condition();

  /**
   * The raw, hex-encoded crypto-condition of the escrow, exactly as it appears in the ledger. This field is only
   * present if a {@link Condition} cannot represent that value exactly, in which case {@link #condition()} is empty.
   *
   * <p>xrpld accepts some conditions that a {@link Condition} cannot represent exactly, such as conditions with a DER
   * length field that is padded with leading zeros. Developers should set {@link #condition()} and leave this field
   * empty when constructing a new {@link EscrowCreate}. If this field is set to a value that a {@link Condition} can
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
   * Validate cancelAfter, finishAfter, and condition fields.
   */
  @Value.Check
  default void check() {
    if (cancelAfter().isPresent() && finishAfter().isPresent()) {
      Preconditions.checkState(
        finishAfter().get().compareTo(cancelAfter().get()) < 0,
        "If both CancelAfter and FinishAfter are specified, the FinishAfter time must be before the CancelAfter time."
      );
    }
  }

  /**
   * Normalization method to ensure that at most one of {@link #condition()} and {@link #conditionRawValue()} is
   * present.
   *
   * <p>Storing only one of them means that clearing or replacing {@link #condition()} on a copy of this object cannot
   * leave a stale raw value behind. If both fields are set, they must be equivalent.</p>
   *
   * @return A normalized {@link EscrowCreate}.
   */
  @Value.Check
  default EscrowCreate normalizeCondition() {
    return EscrowConditionNormalizer.normalizeToOne(
      this,
      condition(),
      conditionRawValue(),
      condition -> EscrowCreate.builder().from(this)
        .condition(condition)
        .conditionRawValue(Optional.empty())
        .build()
    );
  }
}
