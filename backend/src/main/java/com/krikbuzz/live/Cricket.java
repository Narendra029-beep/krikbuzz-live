package com.krikbuzz.live;

import java.time.Instant;
import java.util.*;

/** Pure scoring state; persistence and AI cannot alter cricket calculations. */
public final class Cricket {
  public static final String[][] ROSTERS = {
    {
      "Arin Mehra",
      "Dev Sethi",
      "Kiran Rao",
      "Nikhil Bose",
      "Rohan Das",
      "Samar Jain",
      "Tejas Nair",
      "Vihaan Roy",
      "Yash Sen",
      "Zubin Shah",
      "Adil Noor"
    },
    {
      "Aakash Reddy",
      "Bharat Kale",
      "Chirag Iyer",
      "Dhruv Menon",
      "Eshan Verma",
      "Farhan Ali",
      "Gautam Pillai",
      "Harsh Anand",
      "Ishaan Bhat",
      "Jai Kapoor",
      "Kabir Paul"
    }
  };
  public static final String[] NAMES = {"Harbour Hawks", "Deccan Royals"};

  public record Team(String name, String abbreviation, List<String> players) {}

  public static final List<Team> TEAMS =
      List.of(
          new Team(NAMES[0], "HH", List.of(ROSTERS[0])),
          new Team(NAMES[1], "DR", List.of(ROSTERS[1])));

  @com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown = true)
  public static class Batter {
    public String name;
    public int runs, balls, fours, sixes;
    public boolean out;

    public Batter() {}

    Batter(String name) {
      this.name = name;
    }

    public double getStrikeRate() {
      return balls == 0 ? 0 : round(runs * 100.0 / balls);
    }
  }

  @com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown = true)
  public static class Bowler {
    public String name;
    public int runs, wickets, legalBalls;

    public Bowler() {}

    Bowler(String name) {
      this.name = name;
    }

    public double getEconomy() {
      return legalBalls == 0 ? 0 : round(runs * 6.0 / legalBalls);
    }
  }

  @com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown = true)
  public static class State {
    public String id = "demo", status = "live";
    public long seq = 0, cycleId = 1;
    public int innings = 1,
        totalRuns,
        wickets,
        legalBalls,
        target,
        firstInningsRuns,
        strikerIndex,
        nonStrikerIndex = 1,
        nextBatter = 2,
        overRuns;
    public boolean inningsEnded, matchEnded, freeHit;
    public String result = "", timestamp = Instant.now().toString();
    public List<Batter> batters = new ArrayList<>();
    public List<Bowler> bowlers = new ArrayList<>();
    public List<Map<String, Object>> recentBalls = new ArrayList<>();

    public State() {
      resetPlayers();
    }

    public void resetPlayers() {
      batters.clear();
      bowlers.clear();
      for (String p : ROSTERS[innings - 1]) batters.add(new Batter(p));
      for (int i = 6; i < 11; i++) bowlers.add(new Bowler(ROSTERS[2 - innings][i]));
    }

    public String getBattingTeam() {
      return NAMES[innings - 1];
    }

    public String getBowlingTeam() {
      return NAMES[2 - innings];
    }

    @com.fasterxml.jackson.annotation.JsonProperty(access=com.fasterxml.jackson.annotation.JsonProperty.Access.READ_ONLY) public List<Team> getTeams() {
      return TEAMS;
    }

    public int getOver() {
      return Math.min(20, legalBalls / 6 + 1);
    }

    public String getOvers() {
      return legalBalls / 6 + "." + legalBalls % 6;
    }

    public String getStriker() {
      return batters.get(strikerIndex).name;
    }

    public String getNonStriker() {
      return batters.get(nonStrikerIndex).name;
    }

    public String getBowler() {
      return bowlers.get((legalBalls / 6) % 5).name;
    }

    public double getRunRate() {
      return legalBalls == 0 ? 0 : round(totalRuns * 6.0 / legalBalls);
    }

    public double getRequiredRunRate() {
      return innings == 1 || legalBalls >= 120
          ? 0
          : round(Math.max(0, target - totalRuns) * 6.0 / (120 - legalBalls));
    }
  }

  public enum Outcome {
    DOT,
    ONE,
    TWO,
    THREE,
    FOUR,
    SIX,
    WICKET,
    WIDE,
    NO_BALL
  }

  public static Outcome random(Random random) {
    int n = random.nextInt(100);
    return n < 5
        ? Outcome.WIDE
        : n < 8
            ? Outcome.NO_BALL
            : n < 13
                ? Outcome.WICKET
                : n < 40
                    ? Outcome.DOT
                    : n < 68
                        ? Outcome.ONE
                        : n < 79
                            ? Outcome.TWO
                            : n < 81 ? Outcome.THREE : n < 94 ? Outcome.FOUR : Outcome.SIX;
  }

  public static Map<String, Object> apply(State s, Outcome outcome) {
    if (s.inningsEnded) throw new IllegalStateException("Innings already completed");
    int over = s.legalBalls / 6 + 1, delivery = s.legalBalls % 6 + 1;
    boolean wide = outcome == Outcome.WIDE,
        noBall = outcome == Outcome.NO_BALL,
        legal = !wide && !noBall;
    int runs =
        switch (outcome) {
          case ONE -> 1;
          case TWO -> 2;
          case THREE -> 3;
          case FOUR -> 4;
          case SIX -> 6;
          case NO_BALL -> 1;
          default -> 0;
        };
    int extras = wide || noBall ? 1 : 0;
    boolean wicket = outcome == Outcome.WICKET && !s.freeHit;
    Batter batter = s.batters.get(s.strikerIndex);
    Bowler bowler = s.bowlers.get((s.legalBalls / 6) % 5);
    String striker = batter.name, nonStriker = s.getNonStriker();
    if (!wide) batter.balls++;
    batter.runs += runs;
    if (runs == 4) batter.fours++;
    if (runs == 6) batter.sixes++;
    s.totalRuns += runs + extras;
    s.overRuns += runs + extras;
    bowler.runs += runs + extras;
    if (legal) {
      s.legalBalls++;
      bowler.legalBalls++;
    }
    if (wicket) {
      s.wickets++;
      bowler.wickets++;
      batter.out = true;
      if (s.wickets < 10) s.strikerIndex = s.nextBatter++;
    }
    if (runs % 2 == 1) {
      int old = s.strikerIndex;
      s.strikerIndex = s.nonStrikerIndex;
      s.nonStrikerIndex = old;
    }
    if (legal && s.legalBalls % 6 == 0) {
      int old = s.strikerIndex;
      s.strikerIndex = s.nonStrikerIndex;
      s.nonStrikerIndex = old;
    }
    if (noBall) s.freeHit = true;
    else if (legal) s.freeHit = false;
    s.seq++;
    s.timestamp = Instant.now().toString();
    s.inningsEnded =
        s.wickets >= 10 || s.legalBalls >= 120 || (s.innings == 2 && s.totalRuns >= s.target);
    s.matchEnded = s.innings == 2 && s.inningsEnded;
    if (s.matchEnded) {
      s.result =
          s.totalRuns >= s.target
              ? NAMES[1] + " won by " + (10 - s.wickets) + " wickets"
              : s.totalRuns == s.firstInningsRuns
                  ? "Match tied"
                  : NAMES[0] + " won by " + (s.firstInningsRuns - s.totalRuns) + " runs";
    }
    Map<String, Object> b = new LinkedHashMap<>();
    b.put("type", "ball");
    b.put("matchId", "demo");
    b.put("seq", s.seq);
    b.put("cycleId", s.cycleId);
    b.put("innings", s.innings);
    b.put("over", over);
    b.put("delivery", delivery);
    b.put("legalBalls", s.legalBalls);
    b.put("striker", striker);
    b.put("nonStriker", nonStriker);
    b.put("bowler", bowler.name);
    b.put("runs", runs);
    b.put("extras", extras);
    b.put("extraType", wide ? "WD" : noBall ? "NB" : "");
    b.put("totalDeliveryRuns", runs + extras);
    b.put("wicket", wicket);
    b.put("wicketType", wicket ? "bowled" : "");
    b.put("totalRuns", s.totalRuns);
    b.put("wickets", s.wickets);
    b.put("timestamp", s.timestamp);
    b.put("commentaryStatus", "fallback");
    b.put("commentary", fallback(b));
    s.recentBalls.add(new LinkedHashMap<>(b));
    if (s.recentBalls.size() > 18) s.recentBalls.removeFirst();
    return b;
  }

  public static void nextInnings(State s) {
    if (!s.inningsEnded) return;
    if (s.innings == 1) {
      s.firstInningsRuns = s.totalRuns;
      s.target = s.totalRuns + 1;
      s.innings = 2;
    } else {
      s.cycleId++;
      s.innings = 1;
      s.firstInningsRuns = 0;
      s.target = 0;
    }
    s.totalRuns = 0;
    s.wickets = 0;
    s.legalBalls = 0;
    s.strikerIndex = 0;
    s.nonStrikerIndex = 1;
    s.nextBatter = 2;
    s.overRuns = 0;
    s.inningsEnded = false;
    s.matchEnded = false;
    s.freeHit = false;
    s.result = "";
    s.resetPlayers();
    s.recentBalls.clear();
  }

  public static String fallback(Map<String, Object> b) {
    String who = b.get("striker").toString();
    if (Boolean.TRUE.equals(b.get("wicket")))
      return who + " is bowled. A wicket for " + b.get("bowler") + ".";
    if ("WD".equals(b.get("extraType"))) return "Wide delivery. One extra added to the total.";
    if ("NB".equals(b.get("extraType")))
      return "No-ball, with one run off the bat. Free hit follows.";
    return who
        + switch (((Number) b.get("runs")).intValue()) {
          case 0 -> " plays out a dot ball.";
          case 1 -> " adds a single.";
          case 2 -> " picks up two runs.";
          case 3 -> " runs three.";
          case 4 -> " finds the boundary for four!";
          case 6 -> " clears the boundary for six!";
          default -> " adds runs.";
        };
  }

  public static double round(double value) {
    return Math.round(value * 100.0) / 100.0;
  }

  public static int bucketIndex(int runs) {
    return runs <= 5 ? 0 : runs <= 10 ? 1 : 2;
  }

  public static String bucket(int runs) {
    return List.of("0-5", "6-10", "11+").get(bucketIndex(runs));
  }

  public static int points(String predicted, String actual) {
    int distance =
        Math.abs(
            List.of("0-5", "6-10", "11+").indexOf(predicted)
                - List.of("0-5", "6-10", "11+").indexOf(actual));
    return distance == 0 ? 10 : distance == 1 ? 3 : 0;
  }
}

