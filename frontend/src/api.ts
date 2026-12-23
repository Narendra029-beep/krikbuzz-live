export class ApiError extends Error {
  status: number;
  constructor(message: string, status: number) {
    super(message);
    this.status = status;
  }
}
export async function api<T>(
  path: string,
  options: RequestInit = {},
): Promise<T> {
  const token = sessionStorage.getItem("krikbuzz-token");
  const headers = new Headers(options.headers);
  headers.set("Content-Type", "application/json");
  if (token) headers.set("Authorization", `Bearer ${token}`);
  const response = await fetch(`/api${path}`, {
    ...options,
    headers,
    signal: options.signal ?? AbortSignal.timeout(15000),
  });
  const data = await response
    .json()
    .catch(() => ({ message: "The server returned an unreadable response." }));
  if (!response.ok) {
    if (response.status === 401) {
      sessionStorage.removeItem("krikbuzz-token");
      sessionStorage.removeItem("krikbuzz-user");
      window.dispatchEvent(new Event("auth-expired"));
    }
    throw new ApiError(
      data.message ?? data.error ?? `Request failed (${response.status})`,
      response.status,
    );
  }
  return data as T;
}
export const post = <T>(path: string, body: unknown) =>
  api<T>(path, { method: "POST", body: JSON.stringify(body) });
