package com.krikbuzz.live;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ScorecardIntegrationTest {
  @Autowired MatchService matches;
  @Autowired MockMvc mvc;
  @Autowired Json json;

  @Test void completedFirstInningsStatisticsSurviveTheChase() throws Exception {
    Cricket.State current = matches.state("demo",false);
    int generated = 0;
    while (current.innings == 1 && !current.inningsEnded) {
      matches.tick(true);
      current = matches.state("demo",false);
      assertThat(++generated).isLessThan(400);
    }
    if (current.innings == 1) {
      matches.tick(true);
      current = matches.state("demo",false);
    }
    assertThat(current.innings).isEqualTo(2);
    String response = mvc.perform(get("/api/matches/demo/scorecard"))
        .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    var innings = json.mapper.readTree(response).path("innings");
    assertThat(innings.size()).isEqualTo(2);
    var first = innings.get(0);
    assertThat(first.path("innings").asInt()).isEqualTo(1);
    assertThat(first.path("totalRuns").asInt()).isEqualTo(current.firstInningsRuns);
    assertThat(first.path("batters").size()).isEqualTo(11);
    assertThat(innings.get(1).path("innings").asInt()).isEqualTo(2);
    Map<String,Object> latest = matches.balls("demo",current.seq-1).getFirst();
    assertThat(((Number)latest.get("seq")).longValue()).isEqualTo(current.seq);
  }
}
