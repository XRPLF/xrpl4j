package org.xrpl.xrpl4j.model.transactions.metadata;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import org.immutables.value.Value.Immutable;
import org.xrpl.xrpl4j.model.client.common.LedgerIndex;
import org.xrpl.xrpl4j.model.flags.Flags;
import org.xrpl.xrpl4j.model.transactions.Address;
import org.xrpl.xrpl4j.model.transactions.Hash256;
import org.xrpl.xrpl4j.model.transactions.MpTokenIssuanceId;
import org.xrpl.xrpl4j.model.transactions.NfTokenId;

import java.util.Optional;

/**
 * Represents one page of a directory, which is a list of the IDs of other ledger objects: the objects that an account
 * owns, the offers in an order book at one exchange rate, or the buy or sell offers for an NFT.
 *
 * <p>The {@code Indexes} field, which contains the IDs, is not modeled because xrpld never includes it in transaction
 * metadata.</p>
 *
 * @see "https://xrpl.org/directorynode.html"
 */
@Immutable
@JsonSerialize(as = ImmutableMetaDirectoryNodeObject.class)
@JsonDeserialize(as = ImmutableMetaDirectoryNodeObject.class)
public interface MetaDirectoryNodeObject extends MetaLedgerObject {

  /**
   * A bit-map of boolean flags. For a directory of NFT offers, {@code 0x00000001} ({@code lsfNFTokenBuyOffers}) marks
   * buy offers and {@code 0x00000002} ({@code lsfNFTokenSellOffers}) marks sell offers.
   *
   * @return An optionally-present {@link Flags}.
   */
  @JsonProperty("Flags")
  Optional<Flags> flags();

  /**
   * The account that owns the objects in this directory. Only present in owner directories.
   *
   * @return An optionally-present {@link Address}.
   */
  @JsonProperty("Owner")
  Optional<Address> owner();

  /**
   * The ID of the root page of this directory.
   *
   * @return An optionally-present {@link Hash256}.
   */
  @JsonProperty("RootIndex")
  Optional<Hash256> rootIndex();

  /**
   * The number of the next page of this directory, in hexadecimal.
   *
   * @return An optionally-present {@link String} containing the page number.
   */
  @JsonProperty("IndexNext")
  Optional<String> indexNext();

  /**
   * The number of the previous page of this directory, in hexadecimal.
   *
   * @return An optionally-present {@link String} containing the page number.
   */
  @JsonProperty("IndexPrevious")
  Optional<String> indexPrevious();

  /**
   * The quality of the offers in this directory, as a 64-bit number in hexadecimal. Only present in offer directories.
   *
   * @return An optionally-present {@link String} containing the exchange rate.
   */
  @JsonProperty("ExchangeRate")
  Optional<String> exchangeRate();

  /**
   * The currency of the {@code TakerPays} amount of the offers in this directory, as a 160-bit currency code in
   * hexadecimal. All zeros for XRP. Only present in offer directories.
   *
   * @return An optionally-present {@link String} containing the currency code.
   */
  @JsonProperty("TakerPaysCurrency")
  Optional<String> takerPaysCurrency();

  /**
   * The issuer of the {@code TakerPays} amount of the offers in this directory, as a 160-bit account ID in hexadecimal.
   * All zeros for XRP. Only present in offer directories.
   *
   * @return An optionally-present {@link String} containing the account ID.
   */
  @JsonProperty("TakerPaysIssuer")
  Optional<String> takerPaysIssuer();

  /**
   * The MPT issuance of the {@code TakerPays} amount of the offers in this directory. Only present in offer directories
   * whose {@code TakerPays} amount is an MPT.
   *
   * @return An optionally-present {@link MpTokenIssuanceId}.
   */
  @JsonProperty("TakerPaysMPT")
  Optional<MpTokenIssuanceId> takerPaysMpt();

  /**
   * The currency of the {@code TakerGets} amount of the offers in this directory, as a 160-bit currency code in
   * hexadecimal. All zeros for XRP. Only present in offer directories.
   *
   * @return An optionally-present {@link String} containing the currency code.
   */
  @JsonProperty("TakerGetsCurrency")
  Optional<String> takerGetsCurrency();

  /**
   * The issuer of the {@code TakerGets} amount of the offers in this directory, as a 160-bit account ID in hexadecimal.
   * All zeros for XRP. Only present in offer directories.
   *
   * @return An optionally-present {@link String} containing the account ID.
   */
  @JsonProperty("TakerGetsIssuer")
  Optional<String> takerGetsIssuer();

  /**
   * The MPT issuance of the {@code TakerGets} amount of the offers in this directory. Only present in offer directories
   * whose {@code TakerGets} amount is an MPT.
   *
   * @return An optionally-present {@link MpTokenIssuanceId}.
   */
  @JsonProperty("TakerGetsMPT")
  Optional<MpTokenIssuanceId> takerGetsMpt();

  /**
   * The NFT that the offers in this directory are for. Only present in directories of NFT offers.
   *
   * @return An optionally-present {@link NfTokenId}.
   */
  @JsonProperty("NFTokenID")
  Optional<NfTokenId> nfTokenId();

  /**
   * The permissioned domain of the offers in this directory. Only present in directories of permissioned offers.
   *
   * @return An optionally-present {@link Hash256}.
   */
  @JsonProperty("DomainID")
  Optional<Hash256> domainId();

  /**
   * The identifying hash of the transaction that most recently modified this object.
   *
   * @return An optionally-present {@link Hash256}.
   */
  @JsonProperty("PreviousTxnID")
  Optional<Hash256> previousTransactionId();

  /**
   * The index of the ledger that contains the transaction that most recently modified this object.
   *
   * @return An optionally-present {@link LedgerIndex}.
   */
  @JsonProperty("PreviousTxnLgrSeq")
  Optional<LedgerIndex> previousTransactionLedgerSequence();

}
