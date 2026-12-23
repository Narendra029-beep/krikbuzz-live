export interface Player {
  name: string;
  runs: number;
  balls: number;
  fours: number;
  sixes: number;
  strikeRate: number;
  wickets?: number;
  legalBalls?: number;
  economy?: number;
}
export interface Team {
  name: string;
  abbreviation: string;
  players: string[];
}
export interface Snapshot {
  id: string;
  cycleId: number;
  innings: number;
  over: number;
  legalBalls: number;
  totalRuns: number;
  wickets: number;
  teams: Team[];
  battingTeam: string;
  bowlingTeam: string;
  striker: string;
  nonStriker: string;
  bowler: string;
  target?: number;
  status: string;
  seq: number;
  runRate: number;
  requiredRunRate?: number;
  batters: Player[];
  bowlers: Player[];
  recentBalls: Ball[];
  eligiblePrediction?: { innings: number; over: number };
  result?: string;
  summary?: string;
}
export interface Ball {
  type: "ball";
  seq: number;
  cycleId: number;
  innings: number;
  over: number;
  legalBalls: number;
  totalRuns: number;
  wickets: number;
  runs: number;
  extras: number;
  extraType?: string;
  wicket: boolean;
  commentary: string;
  commentaryStatus?: string;
  timestamp: string;
  delivery: number;
  striker: string;
  nonStriker: string;
  bowler: string;
  snapshot?: Snapshot;
}
export interface User {
  id: string;
  email: string;
  name: string;
  role: "fan" | "admin";
}
export interface Chat {
  id: string;
  userId: string;
  name: string;
  text: string;
  timestamp: string;
}
export interface Rank {
  rank: number;
  userId: string;
  name: string;
  totalPoints: number;
  correctPredictions: number;
  totalPredictions: number;
  accuracy: number;
}
export interface Prediction {
  id: string;
  innings: number;
  over: number;
  bucket: string;
  status: string;
  points?: number | null;
  cycleId?: number;
}
