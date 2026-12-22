package com.krikbuzz.live;

import static org.assertj.core.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class CricketTest {
  @Test
  void illegalDeliveriesDoNotCountAndFreeHitProtectsWicket() {
    Cricket.State s = new Cricket.State();
    Cricket.apply(s, Cricket.Outcome.WIDE);
    assertThat(s.legalBalls).isZero();
    assertThat(s.totalRuns).isEqualTo(1);
    assertThat(s.batters.getFirst().balls).isZero();
    Cricket.apply(s, Cricket.Outcome.NO_BALL);
    assertThat(s.totalRuns).isEqualTo(3);
    assertThat(s.legalBalls).isZero();
    assertThat(s.freeHit).isTrue();
    Cricket.apply(s, Cricket.Outcome.WICKET);
    assertThat(s.wickets).isZero();
    assertThat(s.legalBalls).isEqualTo(1);
    assertThat(s.freeHit).isFalse();
  }

  @Test
  void strikeRotationAndBowlingRotation() {
    Cricket.State s = new Cricket.State();
    String first = s.getStriker(), other = s.getNonStriker(), bowler = s.getBowler();
    Cricket.apply(s, Cricket.Outcome.ONE);
    assertThat(s.getStriker()).isEqualTo(other);
    for (int i = 0; i < 5; i++) Cricket.apply(s, Cricket.Outcome.DOT);
    assertThat(s.getStriker()).isEqualTo(first);
    assertThat(s.getOvers()).isEqualTo("1.0");
    assertThat(s.getBowler()).isNotEqualTo(bowler);
  }

  @Test
  void statisticsAreDeterministic() {
    Cricket.State s = new Cricket.State();
    Cricket.apply(s, Cricket.Outcome.FOUR);
    Cricket.apply(s, Cricket.Outcome.SIX);
    assertThat(s.totalRuns).isEqualTo(10);
    assertThat(s.batters.getFirst().fours).isEqualTo(1);
    assertThat(s.batters.getFirst().sixes).isEqualTo(1);
    assertThat(s.batters.getFirst().getStrikeRate()).isEqualTo(500);
    assertThat(s.getRunRate()).isEqualTo(30);
    assertThat(s.bowlers.getFirst().getEconomy()).isEqualTo(30);
  }

  @Test
  void allOutAndChaseAndCycleKeepSequence() {
    Cricket.State s = new Cricket.State();
    for (int i = 0; i < 10; i++) Cricket.apply(s, Cricket.Outcome.WICKET);
    assertThat(s.inningsEnded).isTrue();
    assertThatThrownBy(() -> Cricket.apply(s, Cricket.Outcome.DOT))
        .isInstanceOf(IllegalStateException.class);
    Cricket.nextInnings(s);
    assertThat(s.target).isEqualTo(1);
    assertThat(s.innings).isEqualTo(2);
    Cricket.apply(s, Cricket.Outcome.ONE);
    assertThat(s.matchEnded).isTrue();
    assertThat(s.result).contains("won");
    long seq = s.seq;
    Cricket.nextInnings(s);
    assertThat(s.cycleId).isEqualTo(2);
    assertThat(s.seq).isEqualTo(seq);
    assertThat(s.innings).isEqualTo(1);
  }

  @Test
  void fullInningsEndsAt120LegalBalls() {
    Cricket.State s = new Cricket.State();
    for (int i = 0; i < 120; i++) {
      Cricket.apply(s, Cricket.Outcome.WIDE);
      Cricket.apply(s, Cricket.Outcome.DOT);
    }
    assertThat(s.inningsEnded).isTrue();
    assertThat(s.legalBalls).isEqualTo(120);
    assertThat(s.seq).isEqualTo(240);
    assertThat(s.totalRuns).isEqualTo(120);
  }

  @Test
  void allNineBucketCombinations() {
    String[] buckets = {"0-5", "6-10", "11+"};
    for (int i = 0; i < 3; i++)
      for (int j = 0; j < 3; j++)
        assertThat(Cricket.points(buckets[i], buckets[j]))
            .isEqualTo(i == j ? 10 : Math.abs(i - j) == 1 ? 3 : 0);
    assertThat(Cricket.bucket(5)).isEqualTo("0-5");
    assertThat(Cricket.bucket(6)).isEqualTo("6-10");
    assertThat(Cricket.bucket(10)).isEqualTo("6-10");
    assertThat(Cricket.bucket(11)).isEqualTo("11+");
  }

  @Test
  void oversAndZeroRate() {
    Cricket.State s = new Cricket.State();
    assertThat(s.getRunRate()).isZero();
    for (int i = 0; i < 17; i++) Cricket.apply(s, Cricket.Outcome.DOT);
    assertThat(s.getOvers()).isEqualTo("2.5");
    Cricket.apply(s, Cricket.Outcome.DOT);
    assertThat(s.getOvers()).isEqualTo("3.0");
  }

  @Test
  void repeatedRandomGamesMaintainInvariants() {
    Random random = new Random(33);
    Cricket.State s = new Cricket.State();
    for (int i = 0; i < 10000; i++) {
      if (s.inningsEnded) Cricket.nextInnings(s);
      int total = s.totalRuns, legal = s.legalBalls;
      Map<String, Object> ball = Cricket.apply(s, Cricket.random(random));
      assertThat(s.totalRuns - total).isEqualTo((int) ball.get("runs") + (int) ball.get("extras"));
      assertThat(s.legalBalls - legal).isBetween(0, 1);
      assertThat(s.wickets).isBetween(0, 10);
      assertThat(s.strikerIndex).isBetween(0, 10);
      assertThat(s.nonStrikerIndex).isBetween(0, 10);
      assertThat(s.seq).isEqualTo(i + 1);
    }
  }
}
