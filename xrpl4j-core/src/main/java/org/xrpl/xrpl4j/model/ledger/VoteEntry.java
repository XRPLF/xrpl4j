package org.xrpl.xrpl4j.model.ledger;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.google.common.annotations.Beta;
import com.google.common.primitives.UnsignedInteger;
import org.immutables.value.Value;
import org.xrpl.xrpl4j.model.transactions.Address;
import org.xrpl.xrpl4j.model.transactions.TradingFee;
import org.xrpl.xrpl4j.model.transactions.VoteWeight;

/**
 * Describes a vote for the trading fee on an AMM by an LP.
 *
 * <p>This class will be marked {@link Beta} until the AMM amendment is enabled on mainnet. Its API is subject to
 *  change.</p>
 */
@Value.Immutable
@JsonSerialize(as = ImmutableVoteEntry.class)
@JsonDeserialize(as = ImmutableVoteEntry.class)
@Beta
public interface VoteEntry {

  /**
   * Construct a {@code VoteEntry} builder.
   *
   * @return An {@link ImmutableVoteEntry.Builder}.
   */
  static ImmutableVoteEntry.Builder builder() {
    return ImmutableVoteEntry.builder();
  }

  /**
   * The address of the LP who voted.
   *
   * @return An {@link Address}.
   */
  @JsonProperty("Account")
  Address account();

  /**
   * The trading fee that the LP voted for. xrpld omits this field when it is 0.
   *
   * @return A {@link TradingFee}, defaulting to 0.
   */
  @JsonProperty("TradingFee")
  @Value.Default
  default TradingFee tradingFee() {
    return TradingFee.of(UnsignedInteger.ZERO);
  }

  /**
   * The weight of the LP's vote.
   *
   * @return The {@link VoteWeight}.
   */
  @JsonProperty("VoteWeight")
  VoteWeight voteWeight();

}
