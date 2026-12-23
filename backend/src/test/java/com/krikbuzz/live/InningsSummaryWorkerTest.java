package com.krikbuzz.live;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class InningsSummaryWorkerTest {
  final Map<String,Object> recorded = Map.of("cycleId",1,"innings",1,
      "highlights",List.of("Harbour Hawks made 180 runs.","Arin scored 50 runs.","Gautam took 3 wickets."));

  @Test void modelCannotAddNamesOrNumbersToSummary() {
    var result = InningsSummaryWorker.curate(recorded,Map.of("highlightIds",List.of("batting","score","bowling"),
        "opener","at_the_break","text","Invented Player scored 999 runs"));
    assertEquals(3,((List<?>)result.get("highlights")).size());
    assertFalse(result.get("text").toString().contains("999"));
    assertTrue(result.get("text").toString().contains("Arin scored 50"));
  }

  @Test void rejectsDuplicateUnknownAndMissingFacts() {
    for(var refs:List.of(List.of("score","score","bowling"),List.of("score","batting","invented"),List.of("score")))
      assertThrows(IllegalArgumentException.class,()->InningsSummaryWorker.curate(recorded,
          Map.of("highlightIds",refs,"opener","innings_complete")));
    assertThrows(IllegalArgumentException.class,()->InningsSummaryWorker.curate(recorded,
        Map.of("highlightIds",List.of("score","batting","bowling"),"opener","Player 999 won")));
  }
}
