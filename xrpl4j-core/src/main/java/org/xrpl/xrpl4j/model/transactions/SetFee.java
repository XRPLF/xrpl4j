package org.xrpl.xrpl4j.model.transactions;

/*-
 * ========================LICENSE_START=================================
 * xrpl4j :: core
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

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.google.common.primitives.UnsignedInteger;
import org.immutables.value.Value;
import org.xrpl.xrpl4j.model.client.common.LedgerIndex;
import org.xrpl.xrpl4j.model.flags.TransactionFlags;
import org.xrpl.xrpl4j.model.jackson.modules.BaseFeeDropsDeserializer;

import java.util.Optional;

/**
 * A {@link SetFee} pseudo-transaction marks a change in transaction cost or reserve requirements as a result of Fee
 * Voting.
 *
 * <p>This pseudo-transaction has two JSON forms. Before the {@code XRPFees} amendment it carried {@code BaseFee} (a
 * hex string), {@code ReferenceFeeUnits}, {@code ReserveBase} and {@code ReserveIncrement}; that form now exists only
 * in historical ledgers. Since {@code XRPFees} it carries {@code BaseFeeDrops}, {@code ReserveBaseDrops} and
 * {@code ReserveIncrementDrops} instead. So that both forms populate the same accessors, {@link #baseFeeDrops()},
 * {@link #reserveBaseDrops()} and {@link #reserveIncrementDrops()} each intentionally declare the older name as a
 * {@link JsonAlias}.</p>
 *
 * <p>xrpld never emits both spellings of a field in one {@link SetFee}: it now requires the three {@code *Drops}
 * fields and rejects any of {@code BaseFee}, {@code ReferenceFeeUnits}, {@code ReserveBase} and
 * {@code ReserveIncrement}, and before {@code XRPFees} was enabled it required the reverse. This class does not
 * enforce that. If a JSON document carries both spellings of a field, the duplication itself raises no error and the
 * key that appears later in the document wins. Each value is still parsed as it is read, so a malformed value under
 * either spelling (for example, a {@code BaseFee} that is not a hex string or that exceeds the maximum number of
 * drops) is rejected even when the other spelling appears later and would otherwise win.</p>
 *
 * <p>Serialization always writes the {@code *Drops} names, so a pre-{@code XRPFees} {@link SetFee} does not serialize
 * back to its original JSON: {@code BaseFee}, {@code ReserveBase} and {@code ReserveIncrement} are written as
 * {@code BaseFeeDrops}, {@code ReserveBaseDrops} and {@code ReserveIncrementDrops}, as decimal drops strings.
 * {@code ReferenceFeeUnits} is still written when present, so the result is a mix of the two forms that xrpld would
 * not accept and that does not reproduce the original transaction.</p>
 *
 * @see "https://xrpl.org/setfee.html"
 */
@Value.Immutable
@JsonSerialize(as = ImmutableSetFee.class)
@JsonDeserialize(as = ImmutableSetFee.class)
public interface SetFee extends Transaction {

  /**
   * Construct a builder for this class.
   *
   * @return An {@link ImmutableSetFee.Builder}.
   */
  static ImmutableSetFee.Builder builder() {
    return ImmutableSetFee.builder();
  }

  /**
   * The charge, in drops of XRP, for the reference transaction, as hex. (This is the transaction cost before scaling
   * for load.)
   *
   * <p>This method only exists for historical purposes. When deserialized from a {@link SetFee} transaction from
   * ledgers prior to the {@code XRPFees} amendment, this field will still be set based on {@link #baseFeeDrops()}.
   *
   * @return A hex {@link String} baseFee value.
   */
  @Value.Derived
  @JsonIgnore
  default String baseFee() {
    return baseFeeDrops().value().toString(16);
  }

  /**
   * The charge, in drops of XRP, for the reference transaction (This is the transaction cost before scaling for load).
   *
   * <p>This field will also be populated with the {@code BaseFee} value from any {@link SetFee} transactions
   * that occurred before the XRPFees amendment took effect.</p>
   *
   * <p>The {@code BaseFee} alias is intentional. {@code BaseFee} is parsed as a hex string, whereas
   * {@code BaseFeeDrops} is parsed as decimal drops. If a JSON document carries both {@code BaseFeeDrops} and
   * {@code BaseFee}, the key that appears later in the document wins, but {@link BaseFeeDropsDeserializer} still
   * parses each value as it is read, so a malformed value under either key is rejected even when the other key would
   * win. This field is always serialized as {@code BaseFeeDrops}.</p>
   *
   * @return An {@link XrpCurrencyAmount}.
   */
  @JsonProperty("BaseFeeDrops")
  @JsonAlias("BaseFee")
  @JsonDeserialize(using = BaseFeeDropsDeserializer.class)
  XrpCurrencyAmount baseFeeDrops();

  /**
   * The cost, in fee units, of the reference transaction. {@link SetFee} transactions deserialized from ledgers prior
   * to the {@code XRPFees} amendment will always have this field, but transactions deserialized from ledgers post
   * {@code XRPFees} activation will never have this field.
   *
   * @return An {@link UnsignedInteger} cost of ref transaction.
   */
  @JsonProperty("ReferenceFeeUnits")
  Optional<UnsignedInteger> referenceFeeUnits();

  /**
   * The base reserve, in drops.
   *
   * <p>This method only exists for historical purposes. When deserialized from a {@link SetFee} transaction from
   * ledgers prior to the {@code XRPFees} amendment, this field will still be set based on {@link #reserveBaseDrops()}}.
   *
   * @return An {@link UnsignedInteger} base reserve value in {@link org.xrpl.xrpl4j.model.client.fees.FeeDrops}.
   */
  @Value.Derived
  @JsonIgnore
  default UnsignedInteger reserveBase() {
    return UnsignedInteger.valueOf(reserveBaseDrops().value().longValue());
  }

  /**
   * The base reserve, as an {@link XrpCurrencyAmount}.
   *
   * <p>This field will also be populated with the {@code ReserveBase} value from any {@link SetFee} transactions
   * that occurred before the XRPFees amendment took effect.</p>
   *
   * <p>The {@code ReserveBase} alias is intentional. If a JSON document carries both
   * {@code ReserveBaseDrops} and {@code ReserveBase}, the key that appears later in the document wins.
   * This field is always serialized as {@code ReserveBaseDrops}.</p>
   *
   * @return An {@link XrpCurrencyAmount}.
   */
  @JsonProperty("ReserveBaseDrops")
  @JsonAlias("ReserveBase")
  XrpCurrencyAmount reserveBaseDrops();

  /**
   * The incremental reserve, in drops.
   *
   * <p>This method only exists for historical purposes. When deserialized from a {@link SetFee} transaction from
   * ledgers prior to the {@code XRPFees} amendment, this field will still be set based on
   * {@link #reserveIncrementDrops()}.
   *
   * @return An {@link UnsignedInteger} incremental reserve in {@link org.xrpl.xrpl4j.model.client.fees.FeeDrops}.
   */
  @Value.Derived
  @JsonIgnore
  default UnsignedInteger reserveIncrement() {
    return UnsignedInteger.valueOf(reserveIncrementDrops().value().longValue());
  }

  /**
   * The incremental reserve, as an {@link XrpCurrencyAmount}.
   *
   * <p>This field will also be populated with the {@code ReserveIncrement} value from any {@link SetFee} transactions
   * that occurred before the XRPFees amendment took effect.</p>
   *
   * <p>The {@code ReserveIncrement} alias is intentional. If a JSON document carries both
   * {@code ReserveIncrementDrops} and {@code ReserveIncrement}, the key that appears later in the document wins.
   * This field is always serialized as {@code ReserveIncrementDrops}.</p>
   *
   * @return An {@link XrpCurrencyAmount}.
   */
  @JsonProperty("ReserveIncrementDrops")
  @JsonAlias("ReserveIncrement")
  XrpCurrencyAmount reserveIncrementDrops();

  /**
   * The index of the ledger version where this pseudo-transaction appears. This distinguishes the pseudo-transaction
   * from other occurrences of the same change. Omitted for some historical SetFee pseudo-transactions hence making it
   * optional.
   *
   * @return A {@link LedgerIndex} to indicates where the tx appears.
   */
  @JsonProperty("LedgerSequence")
  Optional<LedgerIndex> ledgerSequence();

  /**
   * The {@link TransactionFlags} for this {@link SetFee}. xrpld defines no type-specific flags for this
   * pseudo-transaction, so this defaults to {@link TransactionFlags#EMPTY}; a value present in a deserialized
   * transaction is preserved.
   *
   * <p>Every {@link Transaction} subtype declares {@code flags()} so that {@link Transaction#transactionFlags()} can
   * resolve it reflectively.</p>
   *
   * @return The {@link TransactionFlags} for this transaction.
   */
  @JsonProperty("Flags")
  @Value.Default
  default TransactionFlags flags() {
    return TransactionFlags.EMPTY;
  }
}
