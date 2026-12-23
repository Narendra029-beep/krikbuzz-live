import { describe, it, expect, vi, afterEach } from "vitest";
import { api, post, ApiError } from "./api";
afterEach(() => vi.unstubAllGlobals());
describe("API transport", () => {
  it("passes the bearer token and serializes real request bodies", async () => {
    const request = vi
      .fn()
      .mockResolvedValue(
        new Response(JSON.stringify({ id: 1 }), { status: 201 }),
      );
    vi.stubGlobal("fetch", request);
    sessionStorage.setItem("krikbuzz-token", "test-only-token");
    await post("/matches/demo/predictions", {
      innings: 1,
      over: 5,
      bucket: "6-10",
    });
    const [url, options] = request.mock.calls[0];
    expect(url).toBe("/api/matches/demo/predictions");
    expect(options.headers.get("Authorization")).toBe("Bearer test-only-token");
    expect(JSON.parse(options.body)).toEqual({
      innings: 1,
      over: 5,
      bucket: "6-10",
    });
  });
  it("surfaces validation and rate-limit errors without successful fallback", async () => {
    vi.stubGlobal(
      "fetch",
      vi
        .fn()
        .mockResolvedValue(
          new Response(
            JSON.stringify({
              message: "Please wait before sending another message.",
            }),
            { status: 429 },
          ),
        ),
    );
    await expect(
      post("/matches/demo/chat", { text: "test" }),
    ).rejects.toMatchObject({
      status: 429,
      message: "Please wait before sending another message.",
    });
  });
  it("clears expired sessions and notifies the app", async () => {
    const listener = vi.fn();
    window.addEventListener("auth-expired", listener);
    sessionStorage.setItem("krikbuzz-token", "expired");
    vi.stubGlobal(
      "fetch",
      vi.fn().mockResolvedValue(new Response("{}", { status: 401 })),
    );
    await expect(api("/profile")).rejects.toBeInstanceOf(ApiError);
    expect(sessionStorage.getItem("krikbuzz-token")).toBeNull();
    expect(listener).toHaveBeenCalledOnce();
    window.removeEventListener("auth-expired", listener);
  });
});
