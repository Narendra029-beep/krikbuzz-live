package com.krikbuzz.live;

import static org.assertj.core.api.Assertions.assertThat;
import java.util.List;
import org.junit.jupiter.api.Test;

class MatchSummaryTest {
  final MatchService matches = new MatchService(null,null);

  @Test void exactlyThreeHighlightsDescribeTiesWithoutInventingSoleLeaders() {
    Cricket.State state = new Cricket.State();
    state.batters.get(0).runs=30;
    state.batters.get(1).runs=30;
    state.totalRuns=60;
    state.bowlers.get(0).wickets=2;
    state.bowlers.get(1).wickets=2;
    var summary = matches.summary(state);
    assertThat((List<?>)summary.get("highlights")).hasSize(3);
    assertThat(summary.get("text").toString()).contains("Arin Mehra", "Dev Sethi", "shared the leading score of 30", "shared the bowling lead with 2");
  }

  @Test void emptyStatisticsDoNotClaimIndividualRecords() {
    var summary = matches.summary(new Cricket.State());
    assertThat((List<?>)summary.get("highlights")).hasSize(3);
    assertThat(summary.get("text").toString()).contains("No batter scored a run.","No bowler took a wicket.")
        .doesNotContain("top scored", "shared the bowling lead");
  }
}
