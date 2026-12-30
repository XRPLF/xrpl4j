package org.xrpl.xrpl4j.model.ledger;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.mockito.Mockito.mock;
import static org.xrpl.xrpl4j.crypto.TestConstants.HASH_256;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.google.common.primitives.UnsignedInteger;
import org.json.JSONException;
import org.junit.jupiter.api.Test;
import org.xrpl.xrpl4j.model.AbstractJsonTest;
import org.xrpl.xrpl4j.model.ledger.IouIssue;
import org.xrpl.xrpl4j.model.transactions.Address;
import org.xrpl.xrpl4j.model.transactions.IssuedCurrencyAmount;
import org.xrpl.xrpl4j.model.transactions.TradingFee;
import org.xrpl.xrpl4j.model.transactions.VoteWeight;

class AmmObjectTest extends AbstractJsonTest {

  @Test
  void voteSlotsUnwrapped() {
    VoteEntry voteEntry1 = VoteEntry.builder()
      .account(Address.of("rE54zDvgnghAoPopCgvtiqWNq3dU5y836S"))
      .voteWeight(VoteWeight.of(UnsignedInteger.ONE))
      .tradingFee(TradingFee.of(UnsignedInteger.ONE))
      .build();
    VoteEntry voteEntry2 = VoteEntry.builder()
      .account(Address.of("rP9jPyP5kyvFRb6ZiRghAGw5u8SGAmU4bd"))
      .voteWeight(VoteWeight.of(UnsignedInteger.valueOf(2)))
      .tradingFee(TradingFee.of(UnsignedInteger.valueOf(2)))
      .build();
    AmmObject ammObject = AmmObject.builder()
      .asset(mock(Issue.class))
      .asset2(mock(Issue.class))
      .account(Address.of("rP9jPyP5kyvFRb6ZiRghAGw5u8SGAmU4bd"))
      .lpTokenBalance(mock(IssuedCurrencyAmount.class))
      .tradingFee(TradingFee.of(UnsignedInteger.ONE))
      .addVoteSlots(
        VoteEntryWrapper.of(voteEntry1),
        VoteEntryWrapper.of(voteEntry2)
      )
      .index(HASH_256)
      .ownerNode("0")
      .build();

    assertThat(ammObject.voteSlotsUnwrapped()).asList()
      .containsExactlyInAnyOrder(voteEntry1, voteEntry2);
  }

  @Test
  void testJson() throws JSONException, JsonProcessingException {
    AmmObject ammObject = AmmObject.builder()
      .asset(Issue.XRP)
      .asset2(
        IouIssue.builder()
          .currency("TST")
          .issuer(Address.of("rP9jPyP5kyvFRb6ZiRghAGw5u8SGAmU4bd"))
          .build()
      )
      .account(Address.of("rE54zDvgnghAoPopCgvtiqWNq3dU5y836S"))
      .lpTokenBalance(
        IssuedCurrencyAmount.builder()
          .value("71150.53584131501")
          .currency("039C99CD9AB0B70B32ECDA51EAAE471625608EA2")
          .issuer(Address.of("rE54zDvgnghAoPopCgvtiqWNq3dU5y836S"))
          .build()
      )
      .tradingFee(TradingFee.of(UnsignedInteger.valueOf(600)))
      .addVoteSlots(
        VoteEntryWrapper.of(
          VoteEntry.builder()
            .account(Address.of("rJVUeRqDFNs2xqA7ncVE6ZoAhPUoaJJSQm"))
            .voteWeight(VoteWeight.of(UnsignedInteger.valueOf(100000)))
            .tradingFee(TradingFee.of(UnsignedInteger.valueOf(600)))
            .build()
        )
      )
      .auctionSlot(
        AuctionSlot.builder()
          .account(Address.of("rJVUeRqDFNs2xqA7ncVE6ZoAhPUoaJJSQm"))
          .addAuthAccounts(
            AuthAccountWrapper.of(
              AuthAccount.of(
                Address.of("rMKXGCbJ5d8LbrqthdG46q3f969MVK2Qeg")
              )
            ),
            AuthAccountWrapper.of(
              AuthAccount.of(
                Address.of("rBepJuTLFJt3WmtLXYAxSjtBWAeQxVbncv")
              )
            )
          )
          .discountedFee(TradingFee.of(UnsignedInteger.ZERO))
          .price(
            IssuedCurrencyAmount.builder()
              .value("0.8696263565463045")
              .currency("039C99CD9AB0B70B32ECDA51EAAE471625608EA2")
              .issuer(Address.of("rE54zDvgnghAoPopCgvtiqWNq3dU5y836S"))
              .build()
          )
          .expiration(UnsignedInteger.valueOf(721870180))
          .build()
      )
      .index(HASH_256)
      .ownerNode("0")
      .build();

    String json = String.format("{\n" +
      "    \"Account\" : \"rE54zDvgnghAoPopCgvtiqWNq3dU5y836S\",\n" +
      "    \"LedgerEntryType\" : \"AMM\",\n" +
      "    \"Asset\" : " + objectMapper.writeValueAsString(ammObject.asset())  + "," +
      "    \"Asset2\" : " + objectMapper.writeValueAsString(ammObject.asset2())  + "," +
      "    \"AuctionSlot\" : " + objectMapper.writeValueAsString(ammObject.auctionSlot()) + "," +
      "    \"Flags\" : 0,\n" +
      "    \"LPTokenBalance\" : " + objectMapper.writeValueAsString(ammObject.lpTokenBalance()) + "," +
      "    \"TradingFee\" : 600,\n" +
      "    \"index\" : %s,\n" +
      "    \"OwnerNode\" : \"0\",\n" +
      "    \"VoteSlots\" : [\n" +
              objectMapper.writeValueAsString(ammObject.voteSlots().get(0)) +
      "    ]\n" +
      "}", HASH_256);

    assertCanSerializeAndDeserialize(ammObject, json);
  }

  @Test
  void deserializeWithZeroFeesOmitted() throws JsonProcessingException {
    // A mainnet AMM with no trading fee. xrpld leaves TradingFee and DiscountedFee out of the JSON when they are 0.
    String json = "{" +
      "\"Account\": \"rMwTXqXSo1CTogpQRcyoEk8zun3U7raFpV\"," +
      "\"Asset\": {\"currency\": \"XRP\"}," +
      "\"Asset2\": {\"currency\": \"LUC\", \"issuer\": \"rw9RCcXikJoZ2y73GH2pfyfmpRHhGiroZH\"}," +
      "\"AuctionSlot\": {" +
      "  \"Account\": \"rB1ZpZh5isxTK9BoVUZmnzqFxiJQCNbZPE\"," +
      "  \"Expiration\": 811509620," +
      "  \"Price\": {" +
      "    \"currency\": \"038659728326A8EE0A3FBAF1A91BFB3AFF5B0070\"," +
      "    \"issuer\": \"rMwTXqXSo1CTogpQRcyoEk8zun3U7raFpV\"," +
      "    \"value\": \"0\"" +
      "  }" +
      "}," +
      "\"Flags\": 0," +
      "\"LPTokenBalance\": {" +
      "  \"currency\": \"038659728326A8EE0A3FBAF1A91BFB3AFF5B0070\"," +
      "  \"issuer\": \"rMwTXqXSo1CTogpQRcyoEk8zun3U7raFpV\"," +
      "  \"value\": \"500379.8557096395\"" +
      "}," +
      "\"LedgerEntryType\": \"AMM\"," +
      "\"OwnerNode\": \"0\"," +
      "\"VoteSlots\": [" +
      "  {\"VoteEntry\": {\"Account\": \"rB1ZpZh5isxTK9BoVUZmnzqFxiJQCNbZPE\", \"VoteWeight\": 100000}}," +
      "  {\"VoteEntry\": {" +
      "    \"Account\": \"rhaAaAaaSDNiZpvUPQN5H5aP6kpZ2brare\", \"TradingFee\": 1000, \"VoteWeight\": 0" +
      "  }}" +
      "]," +
      "\"index\": \"00056FC1FD0557C40F669D0ADAE7721CB721A2AB74FBD1D3C53C9C828D18AD79\"" +
      "}";

    AmmObject ammObject = objectMapper.readValue(json, AmmObject.class);

    TradingFee zero = TradingFee.of(UnsignedInteger.ZERO);
    assertThat(ammObject.tradingFee()).isEqualTo(zero);
    assertThat(ammObject.auctionSlot().get().discountedFee()).isEqualTo(zero);
    assertThat(ammObject.voteSlotsUnwrapped().get(0).tradingFee()).isEqualTo(zero);
    assertThat(ammObject.voteSlotsUnwrapped().get(1).tradingFee())
      .isEqualTo(TradingFee.of(UnsignedInteger.valueOf(1000)));
  }
}
