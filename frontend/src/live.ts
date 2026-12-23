import { useEffect, useRef, useState } from "react";
import { api } from "./api";
import type { Ball, Snapshot } from "./types";
export const CACHE_KEY = "krikbuzz-score-v1";
export function readCached(): Snapshot | undefined {
  try {
    const value = JSON.parse(localStorage.getItem(CACHE_KEY) ?? "null");
    return value?.id === "demo" && Number.isInteger(value.seq)
      ? value
      : undefined;
  } catch {
    return undefined;
  }
}
export function mergeBalls(previous: Ball[], incoming: Ball[]): Ball[] {
  const values = new Map(previous.map((b) => [b.seq, b]));
  incoming.forEach((b) => values.set(b.seq, { ...values.get(b.seq), ...b }));
  return [...values.values()].sort((a, b) => a.seq - b.seq).slice(-1000);
}
export class SequenceBuffer {
  last: number;
  pending = new Map<number, Ball>();
  constructor(seq = 0) {
    this.last = seq;
  }
  receive(ball: Ball): Ball[] {
    if (!Number.isSafeInteger(ball.seq) || ball.seq <= this.last) return [];
    if (
      this.pending.size >= 2048 &&
      !this.pending.has(ball.seq) &&
      ball.seq !== this.last + 1
    )
      throw new RangeError("Replay buffer exceeded");
    this.pending.set(ball.seq, ball);
    const ready: Ball[] = [];
    while (this.pending.has(this.last + 1)) {
      const next = this.pending.get(++this.last)!;
      this.pending.delete(this.last);
      ready.push(next);
    }
    return ready;
  }
  get hasGap() {
    return this.pending.size > 0;
  }
}
export function useLive(onEvent: (event: any) => void) {
  const [snapshot, setSnapshot] = useState<Snapshot | undefined>(readCached);
  const [balls, setBalls] = useState<Ball[]>(
    () => readCached()?.recentBalls ?? [],
  );
  const [connection, setConnection] = useState<
    "connecting" | "live" | "reconnecting" | "offline"
  >(navigator.onLine ? "connecting" : "offline");
  const [error, setError] = useState("");
  const callback = useRef(onEvent);
  callback.current = onEvent;
  useEffect(() => {
    let disposed = false,
      socket: WebSocket | undefined,
      timer: ReturnType<typeof setTimeout> | undefined,
      repairing = false,
      retry = 0,
      generation = 0;
    const cached = readCached();
    let sequence = new SequenceBuffer(cached?.seq ?? 0);
    const persist = (next: Snapshot) => {
      setSnapshot(next);
      try {
        localStorage.setItem(CACHE_KEY, JSON.stringify(next));
      } catch {
        /* storage can be unavailable */
      }
    };
    const accept = (ball: Ball) => {
      const ready = sequence.receive(ball);
      if (ready.length) {
        setBalls((old) => mergeBalls(old, ready));
        for (const next of ready)
          if (next.snapshot) persist({ ...next.snapshot, seq: next.seq });
      }
      if (sequence.hasGap) void repair();
    };
    const repair = async () => {
      if (repairing || disposed) return;
      repairing = true;
      try {
        const data = await api<{ balls: Ball[] }>(
          `/matches/demo/balls?since=${sequence.last}`,
        );
        if (!disposed) data.balls.forEach(accept);
      } catch {
        if (!disposed) setError("Waiting to recover missed deliveries.");
      } finally {
        repairing = false;
      }
    };
    const closeSocket = () => {
      generation++;
      if (socket) {
        socket.onclose = null;
        socket.onmessage = null;
        socket.onerror = null;
        socket.onopen = null;
        socket.close();
        socket = undefined;
      }
    };
    const connect = () => {
      if (disposed || !navigator.onLine) {
        setConnection("offline");
        return;
      }
      clearTimeout(timer);
      closeSocket();
      const activeGeneration = generation;
      setConnection(retry ? "reconnecting" : "connecting");
      const url = new URL("/ws", window.location.href);
      url.protocol = location.protocol === "https:" ? "wss:" : "ws:";
      url.searchParams.set("matchId", "demo");
      url.searchParams.set("since", String(sequence.last));
      socket = new WebSocket(url);
      socket.onopen = () => {
        if (!disposed && activeGeneration === generation) {
          retry = 0;
          setConnection("live");
          setError("");
        }
      };
      socket.onmessage = ({ data }) => {
        if (disposed || activeGeneration !== generation) return;
        try {
          const event = JSON.parse(data);
          if (event.type === "ball") accept(event);
          else if (event.type === "commentary") {
            setBalls((old) =>
              old.map((b) =>
                b.seq === event.seq
                  ? {
                      ...b,
                      commentary: event.commentary ?? event.text,
                      commentaryStatus: event.commentaryStatus ?? "ai",
                    }
                  : b,
              ),
            );
            callback.current(event);
          } else callback.current(event);
        } catch (error) {
          if (error instanceof RangeError) {
            sequence.pending.clear();
            socket?.close();
          }
        }
      };
      socket.onerror = () => {
        if (activeGeneration === generation) socket?.close();
      };
      socket.onclose = () => {
        if (disposed || activeGeneration !== generation) return;
        setConnection(navigator.onLine ? "reconnecting" : "offline");
        timer = setTimeout(
          connect,
          Math.min(30000, 1000 * 2 ** Math.min(retry++, 5)) *
            (0.75 + Math.random() * 0.5),
        );
      };
    };
    const start = async () => {
      try {
        const next = await api<Snapshot>("/matches/demo");
        if (disposed) return;
        if (!cached) {
          sequence = new SequenceBuffer(next.seq);
          persist(next);
          setBalls(next.recentBalls ?? []);
        } else if (next.seq === sequence.last) {
          persist(next);
        }
        setError("");
      } catch (e) {
        if (disposed) return;
        setError(e instanceof Error ? e.message : "Unable to connect");
      }
      if (!disposed) connect();
    };
    const offline = () => {
      clearTimeout(timer);
      closeSocket();
      setConnection("offline");
    };
    const online = () => {
      clearTimeout(timer);
      connect();
    };
    window.addEventListener("offline", offline);
    window.addEventListener("online", online);
    void start();
    return () => {
      disposed = true;
      clearTimeout(timer);
      closeSocket();
      window.removeEventListener("offline", offline);
      window.removeEventListener("online", online);
    };
  }, []);
  return { snapshot, balls, connection, error };
}
