import { describe, it, expect, vi } from "vitest";
import { act, renderHook, waitFor } from "@testing-library/react";
import {
  SequenceBuffer,
  mergeBalls,
  readCached,
  CACHE_KEY,
  useLive,
} from "./live";
import type { Ball, Snapshot } from "./types";
const ball = (seq: number) =>
  ({ type: "ball", seq, commentary: `Ball ${seq}` }) as Ball;
describe("contiguous replay buffer", () => {
  it("holds out-of-order balls until every preceding sequence arrives", () => {
    const stream = new SequenceBuffer(100);
    expect(stream.receive(ball(103))).toEqual([]);
    expect(stream.hasGap).toBe(true);
    expect(stream.receive(ball(101)).map((b) => b.seq)).toEqual([101]);
    expect(stream.last).toBe(101);
    expect(stream.receive(ball(102)).map((b) => b.seq)).toEqual([102, 103]);
    expect(stream.last).toBe(103);
    expect(stream.hasGap).toBe(false);
  });
  it("ignores replay duplicates and stale snapshots", () => {
    const stream = new SequenceBuffer(42);
    expect(stream.receive(ball(42))).toEqual([]);
    expect(stream.receive(ball(41))).toEqual([]);
    expect(stream.receive(ball(43))).toHaveLength(1);
    expect(stream.receive(ball(43))).toEqual([]);
    expect(stream.last).toBe(43);
  });
  it("rejects invalid sequence numbers", () => {
    const stream = new SequenceBuffer();
    expect(stream.receive(ball(NaN))).toEqual([]);
    expect(stream.receive(ball(1.5))).toEqual([]);
    expect(stream.last).toBe(0);
  });
  it("bounds future gap buffering and permits the missing ball at capacity", () => {
    const stream = new SequenceBuffer();
    for (let i = 2; i <= 2049; i++) stream.receive(ball(i));
    expect(() => stream.receive(ball(2050))).toThrow(RangeError);
    expect(stream.receive(ball(1))).toHaveLength(2049);
    expect(stream.pending.size).toBe(0);
  });
  it("merges replay and commentary by unique sequence in order", () => {
    expect(
      mergeBalls(
        [ball(2), ball(1)],
        [{ ...ball(2), commentary: "AI update" }, ball(3)],
      ).map((b) => [b.seq, b.commentary]),
    ).toEqual([
      [1, "Ball 1"],
      [2, "AI update"],
      [3, "Ball 3"],
    ]);
  });
  it("limits rendered history while retaining newest deliveries", () => {
    const merged = mergeBalls(
      [],
      Array.from({ length: 1200 }, (_, i) => ball(i + 1)),
    );
    expect(merged).toHaveLength(1000);
    expect(merged[0].seq).toBe(201);
    expect(merged[999].seq).toBe(1200);
  });
  it("reads only valid cached demo snapshots", () => {
    localStorage.setItem(CACHE_KEY, "broken");
    expect(readCached()).toBeUndefined();
    localStorage.setItem(CACHE_KEY, JSON.stringify({ id: "other", seq: 9 }));
    expect(readCached()).toBeUndefined();
    localStorage.setItem(CACHE_KEY, JSON.stringify({ id: "demo", seq: 9 }));
    expect(readCached()?.seq).toBe(9);
  });
});
describe("reconnect lifecycle", () => {
  it("replays from the cached contiguous cursor instead of skipping to the new snapshot", async () => {
    const old = { id: "demo", seq: 10, recentBalls: [] } as unknown as Snapshot;
    localStorage.setItem(CACHE_KEY, JSON.stringify(old));
    class Socket {
      static instances: Socket[] = [];
      url: string;
      onopen: any;
      onmessage: any;
      onclose: any;
      onerror: any;
      constructor(url: URL) {
        this.url = String(url);
        Socket.instances.push(this);
      }
      close() {
        this.onclose?.();
      }
    }
    vi.stubGlobal("WebSocket", Socket);
    vi.stubGlobal(
      "fetch",
      vi
        .fn()
        .mockResolvedValue(
          new Response(JSON.stringify({ ...old, seq: 12 }), { status: 200 }),
        ),
    );
    const { result, unmount } = renderHook(() => useLive(() => {}));
    await waitFor(() => expect(Socket.instances).toHaveLength(1));
    expect(Socket.instances[0].url).toContain("since=10");
    expect(result.current.snapshot?.seq).toBe(10);
    act(() => {
      Socket.instances[0].onmessage({
        data: JSON.stringify({ ...ball(11), snapshot: { ...old, seq: 11 } }),
      });
      Socket.instances[0].onmessage({
        data: JSON.stringify({ ...ball(12), snapshot: { ...old, seq: 12 } }),
      });
    });
    expect(result.current.snapshot?.seq).toBe(12);
    act(() => {
      window.dispatchEvent(new Event("offline"));
      window.dispatchEvent(new Event("online"));
    });
    expect(Socket.instances).toHaveLength(2);
    expect(Socket.instances[1].url).toContain("since=12");
    unmount();
    vi.unstubAllGlobals();
  });
});
