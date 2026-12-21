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

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.google.common.primitives.UnsignedInteger;
import org.immutables.value.Value.Immutable;
import org.xrpl.xrpl4j.model.transactions.metadata.AffectedNode;

import java.util.List;
import java.util.Optional;

/**
 * Transaction metadata is a section of data that gets added to a transaction after it is processed. Any transaction
 * that gets included in a ledger has metadata, regardless of whether it is successful. The transaction metadata
 * describes the outcome of the transaction in detail.
 *
 * @see "https://xrpl.org/transaction-metadata.html"
 */
@Immutable
@JsonSerialize(as = ImmutableTransactionMetadata.class)
@JsonDeserialize(as = ImmutableTransactionMetadata.class)
public interface TransactionMetadata {

  /**
   * Construct a builder for this class.
   *
   * @return An {@link ImmutableTransactionMetadata.Builder}.
   */
  static ImmutableTransactionMetadata.Builder builder() {
    return ImmutableTransactionMetadata.builder();
  }

  /**
   * The transaction's position within the ledger that included it. This is zero-indexed. For example, the value 2 means
   * it was the 3rd transaction in that ledger.
   *
   * @return index of transaction within ledger.
   */
  @JsonProperty("TransactionIndex")
  UnsignedInteger transactionIndex();

  /**
   * A result code indicating whether the transaction succeeded or how it failed.
   *
   * @return transaction result code.
   */
  @JsonProperty("TransactionResult")
  String transactionResult();

  /**
   * The Currency Amount actually received by the Destination account. Use this field to determine how much was
   * delivered, regardless of whether the transaction is a partial payment. Omitted for non-Payment transactions.
   *
   * <p>Also empty when xrpld reports this field as the literal string {@code "unavailable"}. xrpld does that for a
   * successful Payment, CheckCash or AccountDelete whose metadata has no {@code DeliveredAmount}, when the
   * transaction has no {@code Amount} field or the ledger is too old for its {@code Amount} to be trusted as the
   * delivered amount (ledger index below 4594095 and closed no later than February 2014). An empty
   * {@link Optional} therefore means either that the delivered amount is unavailable or that xrpld did not report one
   * for this transaction.
   *
   * @return delivered amount for payments, otherwise empty for non-payments.
   */
  @JsonProperty("delivered_amount")
  Optional<CurrencyAmount> deliveredAmount();

  /**
   * The {@link NfTokenId} of the {@link org.xrpl.xrpl4j.model.ledger.NfToken} that was changed as a result of this
   * transaction. Only present in metadata for {@link NfTokenMint} and {@link NfTokenAcceptOffer} transactions.
   *
   * @return An optionally-present {@link NfTokenId}.
   */
  @JsonProperty("nftoken_id")
  Optional<NfTokenId> nfTokenId();

  /**
   * The {@link NfTokenId}s of the {@link org.xrpl.xrpl4j.model.ledger.NfToken}s changed by a {@link NfTokenCancelOffer}
   * transaction. Only present in metadata for {@link NfTokenCancelOffer} transactions.
   *
   * @return A {@link List} of {@link NfTokenId}s.
   */
  @JsonProperty("nftoken_ids")
  List<NfTokenId> nfTokenIds();

  /**
   * The {@link MpTokenIssuanceId} of the {@link org.xrpl.xrpl4j.model.ledger.MpTokenIssuanceObject} created
   * via an {@link MpTokenIssuanceCreate} transaction.
   *
   * @return An {@link Optional} {@link MpTokenIssuanceId}.
   */
  @JsonProperty("mpt_issuance_id")
  Optional<MpTokenIssuanceId> mpTokenIssuanceId();

  /**
   * The ID of the offer created by {@link NfTokenCreateOffer} transactions. Only present in metadata for
   * {@link NfTokenCreateOffer} transactions.
   *
   * @return An optionally-present {@link Hash256} denoting the offer ID.
   */
  @JsonProperty("offer_id")
  Optional<Hash256> offerId();

  /**
   * The transaction ID (hash) of the outer {@code Batch} transaction that contains this transaction. Only present
   * in metadata for a transaction that was applied as an inner transaction of a {@code Batch}.
   *
   * @return An optionally-present {@link Hash256} denoting the hash of the outer {@code Batch} transaction.
   */
  @JsonProperty("ParentBatchID")
  Optional<Hash256> parentBatchId();

  /**
   * For a partial payment, this field records the amount of currency actually delivered to the destination. To avoid
   * errors when reading transactions, instead use {@link #deliveredAmount()} (the {@code delivered_amount} field),
   * which is provided for all Payment transactions, partial or not.
   *
   * @return An optionally-present {@link CurrencyAmount} denoting the amount recorded in the metadata itself.
   */
  @JsonProperty("DeliveredAmount")
  Optional<CurrencyAmount> metadataDeliveredAmount();

  @JsonProperty("AffectedNodes")
  List<AffectedNode> affectedNodes();
}
