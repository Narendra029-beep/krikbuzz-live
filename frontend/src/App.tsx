import {
  lazy,
  Suspense,
  useEffect,
  useState,
  type FormEvent,
  type ReactNode,
} from "react";
import { Link, NavLink, Route, Routes, useNavigate } from "react-router-dom";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import {
  Activity,
  ArrowRight,
  ArrowUpRight,
  AudioLines,
  Bell,
  Check,
  ChevronRight,
  Flame,
  LogOut,
  Menu,
  MessageCircle,
  Mic,
  Radio,
  Send,
  ShieldCheck,
  Sparkles,
  Target,
  Trophy,
  Users,
  Volume2,
  WifiOff,
  X,
} from "lucide-react";
import { api, post } from "./api";
import { useLive } from "./live";
import type { Ball, Chat, Prediction, Rank, Snapshot, User } from "./types";

const MomentumChart = lazy(() => import("./MomentumChart"));
const tabs = [
  "Overview",
  "Scorecard",
  "Commentary",
  "Statistics",
  "Predictions",
  "Leaderboard",
  "Fan chat",
];
const overs = (legal: number) => `${Math.floor(legal / 6)}.${legal % 6}`;
const fixed = (n: number | undefined) =>
  Number.isFinite(n) ? Number(n).toFixed(2) : "—";
const formatTime = (date: string) => {
  const d = new Date(date);
  return Number.isNaN(d.getTime())
    ? ""
    : d.toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" });
};
function savedUser(): User | null {
  try {
    return JSON.parse(sessionStorage.getItem("krikbuzz-user") ?? "null");
  } catch {
    return null;
  }
}
function ErrorBox({ children }: { children: ReactNode }) {
  return (
    <div role="alert" className="error-box">
      {children}
    </div>
  );
}
function Empty({ title, children }: { title: string; children: ReactNode }) {
  return (
    <div className="empty">
      <Activity size={25} />
      <strong>{title}</strong>
      <p>{children}</p>
    </div>
  );
}
function Panel({
  title,
  eyebrow,
  icon,
  children,
  action,
}: {
  title: string;
  eyebrow?: string;
  icon?: ReactNode;
  children: ReactNode;
  action?: ReactNode;
}) {
  return (
    <section className="panel">
      <header className="panel-heading">
        <div>
          {eyebrow && <span className="eyebrow">{eyebrow}</span>}
          <h2>
            {icon}
            {title}
          </h2>
        </div>
        {action}
      </header>
      {children}
    </section>
  );
}
function BallPill({ ball }: { ball: Ball }) {
  const label = ball.wicket
    ? "W"
    : ball.extraType === "wide" || ball.extraType === "WD"
      ? "WD"
      : ball.extraType === "no_ball" || ball.extraType === "NB"
        ? "NB"
        : ball.runs === 0
          ? "·"
          : ball.runs;
  return (
    <span
      title={`Sequence ${ball.seq}: ${ball.commentary}`}
      className={`ball-pill ${ball.wicket ? "wicket" : ball.runs === 4 || ball.runs === 6 ? "boundary" : ""}`}
    >
      {label}
    </span>
  );
}
function TeamMark({ name, away = false }: { name: string; away?: boolean }) {
  return (
    <div className={`team-mark ${away ? "away" : ""}`} aria-hidden="true">
      <span>{name.slice(0, 2).toUpperCase()}</span>
      <i />
    </div>
  );
}

export default function App() {
  const navigate = useNavigate();
  const [user, setUser] = useState<User | null>(savedUser);
  const [menu, setMenu] = useState(false);
  const [tab, setTab] = useState("Overview");
  const query = useQueryClient();
  const { snapshot, balls, connection, error } = useLive((event) => {
    if (event.type === "chat")
      void query.invalidateQueries({ queryKey: ["chat"] });
    if (event.type === "leaderboard" || event.type === "prediction_result")
      void query.invalidateQueries({ queryKey: ["leaderboard"] });
    if (event.type === "prediction_result")
      void query.invalidateQueries({ queryKey: ["predictions"] });
    if (event.type === "innings_end" || event.type === "innings_summary")
      void query.invalidateQueries({ queryKey: ["summaries"] });
    if (event.type === "innings_end")
      void query.invalidateQueries({ queryKey: ["scorecard"] });
  });
  useEffect(() => {
    const expire = () => setUser(null);
    window.addEventListener("auth-expired", expire);
    return () => window.removeEventListener("auth-expired", expire);
  }, []);
  const logout = async () => {
    try {
      await post("/auth/logout", {});
    } finally {
      sessionStorage.removeItem("krikbuzz-token");
      sessionStorage.removeItem("krikbuzz-user");
      setUser(null);
      query.removeQueries({ queryKey: ["predictions"] });
    }
  };
  return (
    <div className="app-shell">
      <header className="site-header">
        <div className="header-inner">
          <Link to="/" className="brand" aria-label="Krikbuzz Live home">
            <img src="/icon.svg" alt="" />
            <span>
              krikbuzz<span className="brand-live">LIVE</span>
            </span>
          </Link>
          <nav
            aria-label="Main navigation"
            className={menu ? "main-nav open" : "main-nav"}
          >
            <NavLink
              to="/"
              end
              onClick={() => {
                setTab("Overview");
                setMenu(false);
              }}
            >
              Match centre
            </NavLink>
            <button
              onClick={() => {
                setTab("Predictions");
                setMenu(false);
                navigate("/");
              }}
            >
              Predictions
            </button>
            <button
              onClick={() => {
                setTab("Leaderboard");
                setMenu(false);
                navigate("/");
              }}
            >
              Leaderboard
            </button>
            <Link to="/about" onClick={() => setMenu(false)}>
              The pavilion <ArrowUpRight size={13} />
            </Link>
          </nav>
          <div className="header-actions">
            <Link
              className="icon-button notification-link"
              to="/settings"
              aria-label="Notification settings"
            >
              <Bell size={19} />
            </Link>
            {user ? (
              <Link className="user-chip" to="/profile">
                <span>{user.name.slice(0, 1).toUpperCase()}</span>
                <b>{user.name.split(" ")[0]}</b>
              </Link>
            ) : (
              <Link className="button button-small" to="/login">
                Join the match <ArrowRight size={14} />
              </Link>
            )}
            <button
              className="icon-button mobile-menu"
              aria-label="Toggle navigation"
              onClick={() => setMenu(!menu)}
            >
              {menu ? <X /> : <Menu />}
            </button>
          </div>
        </div>
      </header>
      <main className="page-container">
        <Routes>
          <Route
            path="/login"
            element={<AuthForm signup={false} onAuth={setUser} />}
          />
          <Route
            path="/signup"
            element={<AuthForm signup onAuth={setUser} />}
          />
          <Route
            path="/profile"
            element={<Profile user={user} logout={logout} />}
          />
          <Route path="/settings" element={<Settings />} />
          <Route path="/about" element={<About />} />
          <Route
            path="/"
            element={
              <>
                <div className="page-intro">
                  <div>
                    <div className="breadcrumb">
                      CRICKET <ChevronRight size={12} /> LIVE MATCH CENTRE
                    </div>
                    <h1>
                      Every ball. <span>Every emotion.</span>
                    </h1>
                    <p>
                      Your front-row seat to the game. Stay for the
                      conversation.
                    </p>
                  </div>
                  <div className={`connection ${connection}`} role="status">
                    {connection === "live" ? (
                      <>
                        <span className="live-dot" />
                        Live connection
                      </>
                    ) : connection === "offline" ? (
                      <>
                        <WifiOff size={14} />
                        Offline · cached score
                      </>
                    ) : (
                      <>
                        <Radio size={14} />
                        {connection === "reconnecting"
                          ? "Reconnecting…"
                          : "Connecting…"}
                      </>
                    )}
                  </div>
                </div>
                {error && (
                  <ErrorBox>
                    {error}{" "}
                    <button
                      className="text-button"
                      onClick={() => location.reload()}
                    >
                      Retry connection
                    </button>
                  </ErrorBox>
                )}
                <div className="match-context">
                  <span className="live-tag">
                    <span className="live-dot" />
                    LIVE
                  </span>
                  <span>THE KRIKBUZZ LEAGUE</span>
                  <span className="context-divider">/</span>
                  <span>T20 · SIMULATED MATCH</span>
                  <div className="context-right">
                    <ShieldCheck size={13} /> Original teams. Real-time cricket.
                  </div>
                </div>
                {snapshot ? (
                  <ScoreHero
                    snapshot={snapshot}
                    balls={balls}
                    connection={connection}
                  />
                ) : (
                  <div
                    className="score-skeleton"
                    aria-label="Loading live score"
                  >
                    <div />
                    <div />
                    <div />
                  </div>
                )}
                <nav className="match-tabs" aria-label="Match views">
                  {tabs.map((item) => (
                    <button
                      key={item}
                      className={tab === item ? "active" : ""}
                      onClick={() => setTab(item)}
                    >
                      {item === "Fan chat" && <MessageCircle size={15} />}{" "}
                      {item}
                    </button>
                  ))}
                </nav>
                <div
                  className={`content-grid ${tab !== "Overview" ? "focused-view" : ""}`}
                >
                  <div className="main-column">
                    {tab === "Overview" && (
                      <>
                        <Players snapshot={snapshot} />
                        <InningsSummary cycleId={snapshot?.cycleId} />
                        <Commentary
                          balls={balls}
                          compact
                          onMore={() => setTab("Commentary")}
                        />
                        <Statistics snapshot={snapshot} balls={balls} compact />
                      </>
                    )}
                    {tab === "Scorecard" && <Scorecard snapshot={snapshot} />}
                    {tab === "Commentary" && <Commentary balls={balls} />}
                    {tab === "Statistics" && (
                      <Statistics snapshot={snapshot} balls={balls} />
                    )}
                    {tab === "Predictions" && (
                      <Predictions snapshot={snapshot} user={user} />
                    )}
                    {tab === "Leaderboard" && (
                      <Leaderboard cycleId={snapshot?.cycleId} />
                    )}
                    {tab === "Fan chat" && <FanChat user={user} />}
                  </div>
                  <aside className="side-column">
                    {tab !== "Predictions" && (
                      <Predictions snapshot={snapshot} user={user} compact />
                    )}
                    <AskMatch />
                    {tab !== "Fan chat" && <FanChat user={user} compact />}
                    {tab === "Overview" && (
                      <Leaderboard cycleId={snapshot?.cycleId} compact />
                    )}
                  </aside>
                </div>
                {user?.role === "admin" && <Admin />}
              </>
            }
          />
          <Route
            path="*"
            element={
              <Empty title="This part of the ground is closed">
                <Link to="/">Return to the match centre</Link>
              </Empty>
            }
          />
        </Routes>
      </main>
      <footer className="site-footer">
        <Link to="/" className="footer-brand">
          krikbuzz <span>LIVE</span>
        </Link>
        <span>Made for the love of the game.</span>
        <div>
          <span className="live-dot" /> Simulated cricket · Always in play
        </div>
      </footer>
      <nav className="bottom-nav" aria-label="Mobile navigation">
        <Link to="/" onClick={() => setTab("Overview")}>
          <Radio size={19} />
          Match
        </Link>
        <Link to="/" onClick={() => setTab("Predictions")}>
          <Target size={19} />
          Predict
        </Link>
        <Link to="/" onClick={() => setTab("Fan chat")}>
          <MessageCircle size={19} />
          Chat
        </Link>
        <Link to={user ? "/profile" : "/login"}>
          <Users size={19} />
          {user ? "Profile" : "Join"}
        </Link>
      </nav>
    </div>
  );
}

function ScoreHero({
  snapshot: s,
  balls,
  connection,
}: {
  snapshot: Snapshot;
  balls: Ball[];
  connection: string;
}) {
  const current = balls.filter(
    (b) => b.cycleId === s.cycleId && b.innings === s.innings,
  );
  const recent = current.slice(-6);
  const batting =
    s.teams.find(
      (t) => t.name === s.battingTeam || t.abbreviation === s.battingTeam,
    ) ?? s.teams[s.innings === 2 ? 1 : 0];
  const bowling =
    s.teams.find(
      (t) => t.name === s.bowlingTeam || t.abbreviation === s.bowlingTeam,
    ) ?? s.teams[s.innings === 2 ? 0 : 1];
  return (
    <section className="score-hero" aria-label="Live score">
      <div className="score-topline">
        <span>
          {s.innings === 2 ? "SECOND" : "FIRST"} INNINGS{" "}
          <span className="subtle-dot">·</span> 20 OVERS
        </span>
        <span className="score-cycle">
          Stream #{s.seq} <span className="subtle-dot">·</span>{" "}
          {connection === "live" ? "Updating live" : "Last saved score"}
        </span>
      </div>
      <div className="score-teams">
        <div className="primary-team">
          <TeamMark name={batting?.abbreviation ?? "KB"} />
          <div>
            <div className="team-label">
              {batting?.name ?? s.battingTeam}
              <span className="batting-label">BATTING</span>
            </div>
            <div className="big-score" aria-live="off">
              {s.totalRuns}
              <span>/{s.wickets}</span>
              <small>
                ({overs(s.legalBalls)} <span>ov</span>)
              </small>
            </div>
          </div>
        </div>
        <div className="versus">VS</div>
        <div className="secondary-team">
          <TeamMark name={bowling?.abbreviation ?? "KB"} away />
          <div className="team-label">{bowling?.name ?? s.bowlingTeam}</div>
          <span className="secondary-status">
            {s.innings === 1
              ? "Yet to bat"
              : `Defending ${s.target ? s.target - 1 : "—"}`}
          </span>
        </div>
      </div>
      <div className="match-equation">
        {s.result ||
          (s.innings === 2 && s.target
            ? `${batting?.name ?? s.battingTeam} need ${Math.max(0, s.target - s.totalRuns)} runs from ${Math.max(0, 120 - s.legalBalls)} balls`
            : `${batting?.name ?? s.battingTeam} are building their innings`)}
        <span>Every delivery, as it happens.</span>
      </div>
      <div className="score-footer">
        <div className="rate-stat">
          <span>CURRENT RUN RATE</span>
          <strong>{fixed(s.runRate)}</strong>
        </div>
        {s.innings === 2 && (
          <div className="rate-stat">
            <span>REQUIRED RATE</span>
            <strong>{fixed(s.requiredRunRate)}</strong>
          </div>
        )}
        <div className="recent-deliveries">
          <span>RECENT BALLS</span>
          <div>
            {recent.length ? (
              recent.map((b) => <BallPill key={b.seq} ball={b} />)
            ) : (
              <span className="muted">Waiting for the first delivery</span>
            )}
          </div>
        </div>
        <div className="match-format">
          <Radio size={17} />
          <span>
            Ball-by-ball
            <br />
            <b>Every 2 seconds</b>
          </span>
        </div>
      </div>
    </section>
  );
}
function Players({ snapshot: s }: { snapshot?: Snapshot }) {
  return (
    <Panel
      title="In the middle"
      icon={<Activity size={17} />}
      action={<span className="tiny-label">CURRENT PARTNERSHIP</span>}
    >
      <div className="players-table">
        <div className="table-row table-head">
          <span>BATTER</span>
          <span>R</span>
          <span>B</span>
          <span>4s</span>
          <span>6s</span>
          <span>SR</span>
        </div>
        {s ? (
          [s.striker, s.nonStriker].filter(Boolean).map((name, i) => {
            const p = s.batters?.find((p) => p.name === name);
            return (
              <div className="table-row" key={name}>
                <span className="player-name">
                  <span className={`player-avatar ${i === 0 ? "striker" : ""}`}>
                    {name
                      .split(" ")
                      .map((v) => v[0])
                      .slice(0, 2)
                      .join("")}
                  </span>
                  {name}
                  {i === 0 && <span className="strike-dot" title="On strike" />}
                </span>
                <b>{p?.runs ?? 0}</b>
                <span>{p?.balls ?? 0}</span>
                <span>{p?.fours ?? 0}</span>
                <span>{p?.sixes ?? 0}</span>
                <span>{fixed(p?.strikeRate ?? 0)}</span>
              </div>
            );
          })
        ) : (
          <div className="loading-row">Waiting for the match…</div>
        )}
        <div className="bowler-strip">
          <span className="eyebrow">BOWLING</span>
          <b>{s?.bowler ?? "—"}</b>
          {s && (
            <span>
              {s.bowlers?.find((b) => b.name === s.bowler)?.wickets ?? 0}{" "}
              wickets <span className="subtle-dot">·</span>{" "}
              {s.bowlers?.find((b) => b.name === s.bowler)?.runs ?? 0} runs
            </span>
          )}
        </div>
      </div>
    </Panel>
  );
}
function Commentary({
  balls,
  compact = false,
  onMore,
}: {
  balls: Ball[];
  compact?: boolean;
  onMore?: () => void;
}) {
  const visible = [...balls].reverse().slice(0, compact ? 5 : 200);
  return (
    <Panel
      title="The game, in words"
      eyebrow="BALL-BY-BALL"
      icon={<AudioLines size={19} />}
      action={
        compact ? (
          <button className="text-button" onClick={onMore}>
            View all <ArrowUpRight size={13} />
          </button>
        ) : (
          <span className="tiny-label">LATEST FIRST</span>
        )
      }
    >
      {visible.length ? (
        <div className="commentary-list">
          {visible.map((ball, index) => (
            <article
              className={`commentary-row ${index === 0 ? "latest" : ""}`}
              key={ball.seq}
            >
              <div className="delivery-marker">
                <b>
                  {Math.max(0, ball.over - 1)}.{ball.delivery}
                </b>
                <span>
                  {ball.wicket
                    ? "WICKET"
                    : ball.runs === 4
                      ? "FOUR"
                      : ball.runs === 6
                        ? "SIX"
                        : `${ball.runs + ball.extras} RUN${ball.runs + ball.extras === 1 ? "" : "S"}`}
                </span>
              </div>
              <div>
                <p>
                  {ball.commentary ||
                    `${ball.striker} scores ${ball.runs} runs. ${ball.totalRuns}/${ball.wickets}.`}
                </p>
                <div className="commentary-meta">
                  <span>{formatTime(ball.timestamp)}</span>
                  <span>
                    {ball.commentaryStatus?.startsWith("ai") ? (
                      <>
                        <Sparkles size={10} />{" "}
                        {ball.commentaryStatus === "ai-selected"
                          ? "AI-curated commentary"
                          : "AI commentary"}
                      </>
                    ) : (
                      "Deterministic match feed"
                    )}
                  </span>
                  {index === 0 && <span className="latest-label">JUST IN</span>}
                </div>
              </div>
              {ball.wicket ? (
                <span className="event-badge wicket">W</span>
              ) : ball.runs >= 4 ? (
                <span className="event-badge">{ball.runs}</span>
              ) : null}
            </article>
          ))}
        </div>
      ) : (
        <Empty title="A fresh innings">
          The first ball will appear here as soon as play begins.
        </Empty>
      )}
    </Panel>
  );
}
function Scorecard({ snapshot }: { snapshot?: Snapshot }) {
  const [selected, setSelected] = useState<number>();
  const { data, error } = useQuery({
    queryKey: ["scorecard", snapshot?.cycleId],
    queryFn: () => api<{ innings: Snapshot[] }>("/matches/demo/scorecard"),
    refetchInterval: 10000,
  });
  const recorded =
    data?.innings.filter((s) => s.cycleId === snapshot?.cycleId) ?? [];
  const all = new Map(recorded.map((s) => [s.innings, s]));
  if (snapshot) all.set(snapshot.innings, snapshot);
  const innings = [...all.values()].sort((a, b) => a.innings - b.innings);
  const active = all.get(selected ?? snapshot?.innings ?? 1) ?? snapshot;
  return (
    <>
      <nav aria-label="Scorecard innings" className="match-tabs">
        {innings.map((s) => (
          <button
            key={s.innings}
            className={active?.innings === s.innings ? "active" : ""}
            onClick={() => setSelected(s.innings)}
          >
            Innings {s.innings} · {s.battingTeam}
          </button>
        ))}
      </nav>
      {error && (
        <ErrorBox>
          Previous innings are temporarily unavailable. Showing the latest
          recorded score.
        </ErrorBox>
      )}
      <InningsScorecard snapshot={active} />
    </>
  );
}
function InningsScorecard({ snapshot: s }: { snapshot?: Snapshot }) {
  if (!s)
    return (
      <Empty title="Scorecard loading">
        Waiting for the live match connection.
      </Empty>
    );
  return (
    <>
      <Panel
        title={`${s.battingTeam} · Batting`}
        eyebrow={`INNINGS ${s.innings}`}
      >
        <div className="scorecard-scroll">
          <table>
            <thead>
              <tr>
                <th>Batter</th>
                <th>R</th>
                <th>B</th>
                <th>4s</th>
                <th>6s</th>
                <th>SR</th>
              </tr>
            </thead>
            <tbody>
              {s.batters?.map((p) => (
                <tr key={p.name}>
                  <td>
                    {p.name}
                    {p.name === s.striker ? " *" : ""}
                  </td>
                  <td>
                    <b>{p.runs}</b>
                  </td>
                  <td>{p.balls}</td>
                  <td>{p.fours}</td>
                  <td>{p.sixes}</td>
                  <td>{fixed(p.strikeRate)}</td>
                </tr>
              ))}
            </tbody>
            <tfoot>
              <tr>
                <td>Total</td>
                <td colSpan={5}>
                  {s.totalRuns}/{s.wickets} ({overs(s.legalBalls)} overs)
                </td>
              </tr>
            </tfoot>
          </table>
        </div>
      </Panel>
      <Panel title={`${s.bowlingTeam} · Bowling`}>
        <div className="scorecard-scroll">
          <table>
            <thead>
              <tr>
                <th>Bowler</th>
                <th>O</th>
                <th>R</th>
                <th>W</th>
                <th>Econ</th>
              </tr>
            </thead>
            <tbody>
              {s.bowlers?.map((p) => (
                <tr key={p.name}>
                  <td>{p.name}</td>
                  <td>{overs(p.legalBalls ?? 0)}</td>
                  <td>{p.runs}</td>
                  <td>
                    <b>{p.wickets}</b>
                  </td>
                  <td>{fixed(p.economy)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </Panel>
      {s.summary && (
        <Panel title="Innings in review" icon={<Sparkles size={17} />}>
          <p className="panel-copy">{s.summary}</p>
        </Panel>
      )}
    </>
  );
}
function Statistics({
  snapshot: s,
  balls,
  compact = false,
}: {
  snapshot?: Snapshot;
  balls: Ball[];
  compact?: boolean;
}) {
  const inning = balls.filter(
    (b) => b.cycleId === s?.cycleId && b.innings === s?.innings,
  );
  const data = Object.entries(
    inning.reduce<Record<string, number>>((all, b) => {
      all[b.over] = (all[b.over] ?? 0) + b.runs + b.extras;
      return all;
    }, {}),
  ).map(([over, runs]) => ({ over, runs }));
  return (
    <Panel
      title="The momentum"
      eyebrow="RUNS PER OVER"
      icon={<Flame size={17} />}
    >
      <div className="chart-container">
        {data.length ? (
          <Suspense
            fallback={<div className="empty">Loading momentum chart?</div>}
          >
            <MomentumChart data={data} compact={compact} />
          </Suspense>
        ) : (
          <Empty title="Momentum starts with the first ball">
            Runs per over will build as play progresses.
          </Empty>
        )}
      </div>
      {!compact && (
        <div className="stats-summary">
          <div>
            <span>Run rate</span>
            <b>{fixed(s?.runRate)}</b>
          </div>
          <div>
            <span>Boundaries</span>
            <b>{inning.filter((b) => b.runs === 4 || b.runs === 6).length}</b>
          </div>
          <div>
            <span>Dot balls</span>
            <b>
              {
                inning.filter(
                  (b) => b.runs === 0 && b.extras === 0 && !b.wicket,
                ).length
              }
            </b>
          </div>
        </div>
      )}
    </Panel>
  );
}

function Predictions({
  snapshot: s,
  user,
  compact = false,
}: {
  snapshot?: Snapshot;
  user: User | null;
  compact?: boolean;
}) {
  const [bucket, setBucket] = useState("6-10");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");
  const client = useQueryClient();
  const eligible = s?.eligiblePrediction;
  const { data } = useQuery({
    queryKey: ["predictions", user?.id, s?.cycleId],
    queryFn: () =>
      api<{ predictions: Prediction[] }>("/matches/demo/predictions"),
    enabled: !!user,
    refetchInterval: 10000,
  });
  const existing = data?.predictions?.find(
    (p) =>
      p.innings === eligible?.innings &&
      p.over === eligible?.over &&
      (!p.cycleId || p.cycleId === s?.cycleId),
  );
  const locked = !eligible || !!existing;
  useEffect(() => {
    setSuccess("");
    setError("");
  }, [eligible?.innings, eligible?.over, s?.cycleId]);
  const submit = async () => {
    if (!eligible) return;
    setBusy(true);
    setError("");
    try {
      await post("/matches/demo/predictions", { ...eligible, bucket });
      setSuccess("Prediction locked in. Good luck!");
      await client.invalidateQueries({ queryKey: ["predictions"] });
    } catch (e) {
      setError((e as Error).message);
    } finally {
      setBusy(false);
    }
  };
  return (
    <section className="panel prediction-panel">
      <div className="prediction-header">
        <span className="amber-icon">
          <Target size={19} />
        </span>
        <span className="eyebrow">BACK YOUR CRICKET INSTINCT</span>
        <span className="points-tag">+10 PTS</span>
      </div>
      <h2>What’s your next-over call?</h2>
      <p>
        Predict the total runs in{" "}
        {eligible ? (
          <>
            over <b>{eligible.over}</b> · innings {eligible.innings}
          </>
        ) : (
          "the next eligible over"
        )}
        .
      </p>
      <div
        className="prediction-options"
        role="group"
        aria-label="Prediction run bucket"
      >
        {["0-5", "6-10", "11+"].map((value) => (
          <button
            key={value}
            disabled={locked || busy}
            aria-pressed={bucket === value}
            className={bucket === value ? "selected" : ""}
            onClick={() => setBucket(value)}
          >
            <b>{value.replace("-", "–")}</b>
            <span>RUNS</span>
            {bucket === value && <Check size={12} />}
          </button>
        ))}
      </div>
      {error && <ErrorBox>{error}</ErrorBox>}
      {success && (
        <div className="success-message" role="status">
          <Check size={14} />
          {success}
        </div>
      )}
      {existing ? (
        <div className="prediction-status">
          <Check size={15} />
          Your call: {existing.bucket} runs · {existing.status}
        </div>
      ) : user ? (
        <button
          className="button amber-button"
          disabled={busy || locked}
          onClick={() => void submit()}
        >
          {busy
            ? "Submitting…"
            : eligible
              ? "Lock in prediction"
              : "Waiting for next over"}
          <ArrowRight size={15} />
        </button>
      ) : (
        <Link className="button amber-button" to="/login">
          Sign in to make your call <ArrowRight size={15} />
        </Link>
      )}
      <div className="prediction-footnote">
        <ShieldCheck size={12} />
        Locks when the first delivery starts. Extras count.
      </div>
      {!compact && data?.predictions?.length ? (
        <div className="prediction-history">
          <h3>Your predictions</h3>
          {data.predictions
            .slice(-20)
            .reverse()
            .map((p) => (
              <div key={p.id}>
                <span>
                  Innings {p.innings} · Over {p.over}
                </span>
                <b>{p.bucket}</b>
                <span>
                  {typeof p.points === "number" && p.points >= 0
                    ? `${p.points} pts`
                    : p.status}
                </span>
              </div>
            ))}
        </div>
      ) : null}
    </section>
  );
}
function Leaderboard({
  compact = false,
  cycleId,
}: {
  compact?: boolean;
  cycleId?: number;
}) {
  const { data, error, refetch } = useQuery({
    queryKey: ["leaderboard", cycleId],
    queryFn: () => api<Rank[]>("/matches/demo/leaderboard"),
    refetchInterval: 15000,
  });
  return (
    <Panel
      title="The fan leaderboard"
      icon={<Trophy size={17} />}
      action={<span className="tiny-label">THIS MATCH</span>}
    >
      {error ? (
        <ErrorBox>
          {error.message}{" "}
          <button className="text-button" onClick={() => void refetch()}>
            Retry
          </button>
        </ErrorBox>
      ) : !data?.length ? (
        <Empty title="The top spot is yours to chase">
          Make a prediction to join the leaderboard.
        </Empty>
      ) : (
        <div className="leaderboard-list">
          {data.slice(0, compact ? 5 : 100).map((row) => (
            <div className="leaderboard-row" key={row.userId}>
              <span className={`rank rank-${row.rank}`}>
                {row.rank === 1 ? <Trophy size={15} /> : row.rank}
              </span>
              <span className="leader-name">
                {row.name}
                <small>
                  {row.correctPredictions}/{row.totalPredictions} correct
                  {!compact ? ` · ${fixed(row.accuracy)}% accuracy` : ""}
                </small>
              </span>
              <b>
                {row.totalPoints}
                <small> PTS</small>
              </b>
            </div>
          ))}
        </div>
      )}
    </Panel>
  );
}

function FanChat({
  user,
  compact = false,
}: {
  user: User | null;
  compact?: boolean;
}) {
  const [text, setText] = useState("");
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const client = useQueryClient();
  const { data, error: loadError } = useQuery({
    queryKey: ["chat"],
    queryFn: () => api<{ messages: Chat[] }>("/matches/demo/chat"),
    refetchInterval: 15000,
  });
  const messages = data?.messages ?? [];
  const send = async (e: FormEvent) => {
    e.preventDefault();
    if (!text.trim()) return;
    setBusy(true);
    setError("");
    try {
      await post("/matches/demo/chat", { text: text.trim() });
      setText("");
      await client.invalidateQueries({ queryKey: ["chat"] });
    } catch (e) {
      setError((e as Error).message);
    } finally {
      setBusy(false);
    }
  };
  return (
    <Panel
      title="In the stands"
      icon={<MessageCircle size={17} />}
      action={
        <span className="chat-live">
          <span className="live-dot" />
          FAN CHAT
        </span>
      }
    >
      <div
        className={`chat-messages ${compact ? "compact" : ""}`}
        aria-live="polite"
      >
        {loadError ? (
          <ErrorBox>{loadError.message}</ErrorBox>
        ) : messages.length ? (
          messages.slice(compact ? -6 : -100).map((m) => (
            <article className="chat-message" key={m.id}>
              <span className="chat-avatar">
                {m.name.slice(0, 1).toUpperCase()}
              </span>
              <div>
                <div className="chat-message-head">
                  <b>{m.name}</b>
                  <time>{formatTime(m.timestamp)}</time>
                </div>
                <p>{m.text}</p>
              </div>
            </article>
          ))
        ) : (
          <Empty title="Be the first voice in the stands">
            Talk cricket. Celebrate the game. Keep it kind.
          </Empty>
        )}
      </div>
      {error && <ErrorBox>{error}</ErrorBox>}
      {user ? (
        <form className="chat-form" onSubmit={(e) => void send(e)}>
          <input
            aria-label="Chat message"
            placeholder="Your take on the game…"
            value={text}
            maxLength={500}
            onChange={(e) => setText(e.target.value)}
          />
          <button
            className="icon-button"
            aria-label="Send chat message"
            disabled={busy || !text.trim()}
          >
            <Send size={17} />
          </button>
        </form>
      ) : (
        <Link className="chat-login" to="/login">
          Join the conversation <ArrowRight size={14} />
        </Link>
      )}
      <div className="chat-policy">
        <ShieldCheck size={11} />
        AI-moderated. Cricket brings us together.
      </div>
    </Panel>
  );
}
function AskMatch() {
  const [question, setQuestion] = useState("");
  const [answer, setAnswer] = useState("");
  const [answerSeq, setAnswerSeq] = useState<number>();
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [listening, setListening] = useState(false);
  const speech =
    (window as any).SpeechRecognition ??
    (window as any).webkitSpeechRecognition;
  const ask = async (e?: FormEvent, value?: string) => {
    e?.preventDefault();
    const q = value ?? question;
    if (!q.trim()) return;
    setQuestion(q);
    setBusy(true);
    setError("");
    try {
      const data = await post<{ answer: string; seq: number }>(
        "/matches/demo/ask",
        { question: q },
      );
      setAnswer(data.answer);
      setAnswerSeq(data.seq);
    } catch (e) {
      setError((e as Error).message);
    } finally {
      setBusy(false);
    }
  };
  const voice = () => {
    if (!speech) return;
    const recognition = new speech();
    recognition.lang = "en-IN";
    recognition.interimResults = false;
    recognition.onstart = () => setListening(true);
    recognition.onend = () => setListening(false);
    recognition.onerror = (event: any) => {
      setListening(false);
      setError(
        event.error === "not-allowed"
          ? "Microphone permission was denied. You can still type your question."
          : "Voice input is unavailable. Please type your question.",
      );
    };
    recognition.onresult = (event: any) =>
      setQuestion(event.results[0][0].transcript);
    recognition.start();
  };
  return (
    <section className="panel ask-panel">
      <div className="ask-header">
        <span className="sparkle-icon">
          <Sparkles size={19} />
        </span>
        <div>
          <h2>Ask the match</h2>
          <span>YOUR CRICKET COMPANION</span>
        </div>
        <span className="ai-label">AI</span>
      </div>
      <p>Curious about the game? Get answers grounded in this match.</p>
      <div className="suggested-questions">
        {["Who is the top scorer?", "What is the current run rate?"].map(
          (q) => (
            <button
              key={q}
              disabled={busy}
              onClick={() => void ask(undefined, q)}
            >
              {q}
              <ArrowUpRight size={12} />
            </button>
          ),
        )}
      </div>
      <form className="ask-form" onSubmit={(e) => void ask(e)}>
        <label className="sr-only" htmlFor="match-question">
          Ask a question about the match
        </label>
        <input
          id="match-question"
          value={question}
          onChange={(e) => setQuestion(e.target.value)}
          maxLength={500}
          placeholder={listening ? "Listening…" : "Ask about this match…"}
        />
        {speech && (
          <button
            type="button"
            className={`icon-button ${listening ? "listening" : ""}`}
            aria-label="Use voice input"
            onClick={voice}
            disabled={listening}
          >
            <Mic size={16} />
          </button>
        )}
        <button
          className="icon-button"
          aria-label="Ask the match"
          disabled={busy || !question.trim()}
        >
          {busy ? <span className="spinner" /> : <ArrowRight size={17} />}
        </button>
      </form>
      {error && <ErrorBox>{error}</ErrorBox>}
      {answer && (
        <div className="ask-answer" aria-live="polite">
          <Sparkles size={13} />
          <div className="answer-text">
            <p>{answer}</p>
            {answerSeq !== undefined && (
              <small>Recorded data through ball #{answerSeq}</small>
            )}
          </div>
          {"speechSynthesis" in window && (
            <button
              className="icon-button"
              aria-label="Read answer aloud"
              onClick={() => {
                speechSynthesis.cancel();
                speechSynthesis.speak(new SpeechSynthesisUtterance(answer));
              }}
            >
              <Volume2 size={15} />
            </button>
          )}
        </div>
      )}
      <span className="ask-disclosure">
        <ShieldCheck size={11} />
        Verified match data. No made-up stats.
      </span>
    </section>
  );
}

function AuthForm({
  signup,
  onAuth,
}: {
  signup: boolean;
  onAuth: (user: User) => void;
}) {
  const navigate = useNavigate();
  const [name, setName] = useState("");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const submit = async (e: FormEvent) => {
    e.preventDefault();
    setBusy(true);
    setError("");
    try {
      const data = await post<{ token: string; user: User }>(
        `/auth/${signup ? "signup" : "login"}`,
        { email, password, ...(signup ? { name } : {}) },
      );
      sessionStorage.setItem("krikbuzz-token", data.token);
      sessionStorage.setItem("krikbuzz-user", JSON.stringify(data.user));
      onAuth(data.user);
      navigate("/");
    } catch (e) {
      setError((e as Error).message);
    } finally {
      setBusy(false);
    }
  };
  return (
    <div className="auth-layout">
      <div className="auth-story">
        <span className="eyebrow">YOU BELONG IN THE STANDS</span>
        <h1>
          The game is better
          <br />
          when you’re <span>in it.</span>
        </h1>
        <p>
          Make your call. Find your people.
          <br />
          Feel every moment of the match.
        </p>
        <div>
          <Target />
          <span>Predict the next over</span>
        </div>
        <div>
          <MessageCircle />
          <span>Join the live conversation</span>
        </div>
        <div>
          <Trophy />
          <span>Climb the fan leaderboard</span>
        </div>
      </div>
      <section className="panel auth-card">
        <h2>
          {signup
            ? "Find your place in the stands"
            : "Welcome back, cricket fan."}
        </h2>
        <p>
          {signup
            ? "Create your free fan account."
            : "Sign in and get back to the action."}
        </p>
        <form onSubmit={(e) => void submit(e)}>
          {signup && (
            <label>
              Your name
              <input
                autoComplete="name"
                value={name}
                onChange={(e) => setName(e.target.value)}
                required
                minLength={2}
                maxLength={60}
              />
            </label>
          )}
          <label>
            Email address
            <input
              type="email"
              autoComplete="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              required
              maxLength={254}
            />
          </label>
          <label>
            Password
            <input
              type="password"
              autoComplete={signup ? "new-password" : "current-password"}
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              required
              minLength={signup ? 12 : 1}
              maxLength={72}
            />
            {signup && (
              <small>
                Use 12 or more characters, with upper and lower case letters, a
                number and a symbol.
              </small>
            )}
          </label>
          {error && <ErrorBox>{error}</ErrorBox>}
          <button className="button" disabled={busy}>
            {busy ? "One moment…" : signup ? "Create fan account" : "Sign in"}
            <ArrowRight size={16} />
          </button>
        </form>
        <p className="auth-switch">
          {signup ? "Already part of the crowd?" : "New to the stands?"}{" "}
          <Link to={signup ? "/login" : "/signup"}>
            {signup ? "Sign in" : "Create an account"}
          </Link>
        </p>
        <Link className="auth-guest" to="/">
          Or watch the match as a guest <ArrowUpRight size={12} />
        </Link>
      </section>
    </div>
  );
}
function Profile({
  user,
  logout,
}: {
  user: User | null;
  logout: () => Promise<void>;
}) {
  return (
    <div className="narrow-page">
      <span className="eyebrow">YOUR PAVILION</span>
      <h1>Fan profile</h1>
      {user ? (
        <Panel title={user.name} icon={<Users size={20} />}>
          <dl className="profile-details">
            <dt>Email</dt>
            <dd>{user.email}</dd>
            <dt>Role</dt>
            <dd>{user.role}</dd>
          </dl>
          <div className="profile-actions">
            <Link className="button secondary-button" to="/settings">
              <Bell size={15} />
              Notification settings
            </Link>
            <button
              className="button secondary-button"
              onClick={() => void logout()}
            >
              <LogOut size={15} />
              Sign out
            </button>
          </div>
        </Panel>
      ) : (
        <Empty title="Join the crowd">
          <Link className="button" to="/login">
            Sign in to your profile
          </Link>
        </Empty>
      )}
    </div>
  );
}
function Settings() {
  const [state, setState] = useState("");
  const [busy, setBusy] = useState(false);
  const supported =
    "serviceWorker" in navigator &&
    "PushManager" in window &&
    "Notification" in window;
  const update = async (enable: boolean) => {
    setBusy(true);
    try {
      if (enable && !sessionStorage.getItem("krikbuzz-token"))
        throw new Error("Please sign in before enabling wicket alerts.");
      const registration = await navigator.serviceWorker.getRegistration();
      if (!registration)
        throw new Error(
          "Install the production app service worker to enable push alerts.",
        );
      if (enable) {
        const { publicKey, enabled } = await api<{
          publicKey: string;
          enabled: boolean;
        }>("/push/key");
        if (!enabled || !publicKey)
          throw new Error(
            "Wicket alerts are not configured on this server yet.",
          );
        const permission = await Notification.requestPermission();
        if (permission !== "granted")
          throw new Error(
            "Notification permission was not granted. You can change it in browser settings.",
          );
        const bytes = Uint8Array.from(
          atob(publicKey.replace(/-/g, "+").replace(/_/g, "/")),
          (c) => c.charCodeAt(0),
        );
        const subscription = await registration.pushManager.subscribe({
          userVisibleOnly: true,
          applicationServerKey: bytes,
        });
        const subscriptionData = subscription.toJSON();
        await post("/push/subscriptions", {
          endpoint: subscriptionData.endpoint,
          keys: subscriptionData.keys,
        });
        setState("Wicket alerts enabled for this browser.");
      } else {
        const subscription = await registration.pushManager.getSubscription();
        if (subscription) {
          await api("/push/subscriptions", {
            method: "DELETE",
            body: JSON.stringify({ endpoint: subscription.endpoint }),
          });
          await subscription.unsubscribe();
        }
        setState("Wicket alerts disabled.");
      }
    } catch (e) {
      setState((e as Error).message);
    } finally {
      setBusy(false);
    }
  };
  return (
    <div className="narrow-page">
      <span className="eyebrow">STAY CLOSE TO THE GAME</span>
      <h1>Notification settings</h1>
      <Panel title="Never miss a wicket" icon={<Bell size={20} />}>
        <p className="panel-copy">
          Enable browser push notifications for wickets in the demo match.
          Permission is requested only when you choose to enable alerts.
        </p>
        {!supported ? (
          <ErrorBox>
            This browser does not support Web Push. Live scores remain available
            in the match centre.
          </ErrorBox>
        ) : (
          <div className="profile-actions">
            <button
              className="button"
              disabled={busy}
              onClick={() => void update(true)}
            >
              Enable wicket alerts
            </button>
            <button
              className="button secondary-button"
              disabled={busy}
              onClick={() => void update(false)}
            >
              Disable alerts
            </button>
          </div>
        )}
        {state && (
          <p className="settings-status" role="status">
            {state}
          </p>
        )}
        <p className="panel-copy muted">
          Push requires HTTPS, an installed service worker and configured server
          push keys. Offline scores are saved automatically in this browser,
          with no account details stored in the offline cache.
        </p>
      </Panel>
    </div>
  );
}
function Admin() {
  const [status, setStatus] = useState("");
  return (
    <section className="admin-controls">
      <ShieldCheck size={18} />
      <b>Administrator controls</b>
      <button
        className="button secondary-button"
        onClick={() =>
          void post("/matches/demo/simulate", {})
            .then(() => setStatus("Delivery generated."))
            .catch((e) => setStatus(e.message))
        }
      >
        Simulate next delivery
      </button>
      <span role="status">{status}</span>
    </section>
  );
}
function About() {
  return (
    <div className="narrow-page">
      <span className="eyebrow">THE PAVILION</span>
      <h1>Cricket, without missing a beat.</h1>
      <Panel title="Every ball has a story">
        <p className="panel-copy">
          Krikbuzz Live is an original, continuously simulated T20 cricket match
          centre. All team and player identities are fictional. Scores,
          predictions and chat are generated by the running application and
          stored persistently.
        </p>
        <p className="panel-copy">
          Live scores use a native WebSocket connection with sequenced replay.
          Match questions use verified recorded statistics, and commentary
          clearly identifies AI generation when available. Predictions are for
          fan points only.
        </p>
        <Link className="button" to="/">
          Back to the action <ArrowRight size={15} />
        </Link>
      </Panel>
    </div>
  );
}

function InningsSummary({ cycleId }: { cycleId?: number }) {
  const { data } = useQuery({
    queryKey: ["summaries", cycleId],
    queryFn: () =>
      api<{
        summaries: {
          cycleId: number;
          innings: number;
          text: string;
          highlights: string[];
          source: string;
        }[];
      }>("/matches/demo/summaries"),
    refetchInterval: 15000,
  });
  const summary = data?.summaries
    ?.filter((item) => item.cycleId === cycleId)
    .at(-1);
  if (!summary) return null;
  return (
    <Panel
      title={`Innings ${summary.innings} in review`}
      icon={<Sparkles size={17} />}
    >
      <p className="panel-copy">{summary.text}</p>
      <ul className="summary-highlights">
        {summary.highlights.map((highlight, index) => (
          <li key={index}>
            <Check size={12} />
            {highlight}
          </li>
        ))}
      </ul>
      <p className="summary-source">
        {summary.source === "ai"
          ? "AI summary ? Verified match facts"
          : "Statistical summary ? Verified match facts"}
      </p>
    </Panel>
  );
}
