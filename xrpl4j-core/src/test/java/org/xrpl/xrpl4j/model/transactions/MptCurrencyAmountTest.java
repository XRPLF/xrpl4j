package org.xrpl.xrpl4j.model.transactions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.common.primitives.UnsignedLong;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link MptCurrencyAmount}.
 */
class MptCurrencyAmountTest {

  @Test
  void toStringIssuedCurrentAmount() {
    // Negative values.
    MptCurrencyAmount amount = MptCurrencyAmount.builder()
      .mptIssuanceId(MpTokenIssuanceId.of("ABCD"))
      .value("-1")
      .build();
    assertThat(amount.toString()).isEqualTo(
      "MptCurrencyAmount{" +
      "mptIssuanceId=ABCD, " +
      "value=-1" +
      "}"
    );
    assertThat(amount.isNegative()).isTrue();

    // Positive values
    amount = MptCurrencyAmount.builder()
      .mptIssuanceId(MpTokenIssuanceId.of("ABCD"))
      .value("1")
      .build();
    assertThat(amount.toString()).isEqualTo(
      "MptCurrencyAmount{" +
      "mptIssuanceId=ABCD, " +
      "value=1" +
      "}"
    );
    assertThat(amount.isNegative()).isFalse();

  }

  @Test
  void isNegative() {
    // Negative
    {
      final MptCurrencyAmount issuedCurrency = MptCurrencyAmount.builder()
        .mptIssuanceId(MpTokenIssuanceId.of("ABCD"))
        .value("-1")
        .build();
      assertThat(issuedCurrency.isNegative()).isTrue();
    }

    // Positive
    {
      final MptCurrencyAmount issuedCurrency = MptCurrencyAmount.builder()
        .mptIssuanceId(MpTokenIssuanceId.of("ABCD"))
        .value("1")
        .build();
      assertThat(issuedCurrency.isNegative()).isFalse();
    }

    // Zero
    {
      final MptCurrencyAmount amount = MptCurrencyAmount.builder()
        .mptIssuanceId(MpTokenIssuanceId.of("ABCD"))
        .value("0")
        .build();
      assertThat(amount.isNegative()).isFalse();
    }

    // Negative zero. The model layer reports the sign as written; only the binary codec normalizes "-0" to
    // canonical positive zero.
    {
      final MptCurrencyAmount amount = MptCurrencyAmount.builder()
        .mptIssuanceId(MpTokenIssuanceId.of("ABCD"))
        .value("-0")
        .build();
      assertThat(amount.isNegative()).isTrue();
      assertThat(amount.unsignedLongValue()).isEqualTo(UnsignedLong.ZERO);
    }
  }

  @Test
  void unsignedLongValue() {
    // Negative
    assertThat(
      MptCurrencyAmount.builder()
        .mptIssuanceId(MpTokenIssuanceId.of("ABCD"))
        .value("-1")
        .build()
        .unsignedLongValue()
    ).isEqualTo(UnsignedLong.ONE);
    // Positive
    assertThat(
      MptCurrencyAmount.builder()
        .mptIssuanceId(MpTokenIssuanceId.of("ABCD"))
        .value("1")
        .build()
        .unsignedLongValue()
    ).isEqualTo(UnsignedLong.ONE);
  }

  @Test
  void isZero() {
    // Zero
    assertThat(MptCurrencyAmount.builder()
      .mptIssuanceId(MpTokenIssuanceId.of("ABCD"))
      .value("0")
      .build().isZero()
    ).isTrue();

    // Positive value
    assertThat(MptCurrencyAmount.builder()
      .mptIssuanceId(MpTokenIssuanceId.of("ABCD"))
      .value("500")
      .build().isZero()
    ).isFalse();

    // Negative value
    assertThat(MptCurrencyAmount.builder()
      .mptIssuanceId(MpTokenIssuanceId.of("ABCD"))
      .value("-500")
      .build().isZero()
    ).isFalse();
  }

  @Test
  void buildWithEmptyValueThrows() {
    // An empty value string causes the @Derived isZero() field to throw NumberFormatException
    // (via UnsignedLong.valueOf("")) before any @Value.Check can run. Construction still fails fast.
    assertThatThrownBy(() -> MptCurrencyAmount.builder()
      .mptIssuanceId(MpTokenIssuanceId.of("ABCD"))
      .value("")
      .build())
      .isInstanceOf(NumberFormatException.class);
  }

  @Test
  void builderWithUnsignedLong() {
    assertThat(
      MptCurrencyAmount.builder(UnsignedLong.ONE)
        .mptIssuanceId(MpTokenIssuanceId.of("ABCD"))
        .build()
    ).isEqualTo(
      MptCurrencyAmount.builder()
        .mptIssuanceId(MpTokenIssuanceId.of("ABCD"))
        .value("1")
        .build()
    );
  }

}