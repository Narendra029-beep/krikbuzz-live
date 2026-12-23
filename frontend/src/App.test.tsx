import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import App from "./App";
vi.mock("./live", () => ({
  useLive: () => ({
    snapshot: undefined,
    balls: [],
    connection: "connecting",
    error: "",
  }),
}));
function page(path: string) {
  const client = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  });
  return render(
    <QueryClientProvider client={client}>
      <MemoryRouter initialEntries={[path]}>
        <App />
      </MemoryRouter>
    </QueryClientProvider>,
  );
}
describe("fan account screens", () => {
  it("shows accessible signup fields without a role selector", () => {
    page("/signup");
    expect(screen.getByLabelText("Your name")).toBeRequired();
    expect(screen.getByLabelText("Email address")).toHaveAttribute(
      "type",
      "email",
    );
    expect(screen.getByLabelText(/Password/)).toHaveAttribute(
      "minlength",
      "12",
    );
    expect(screen.queryByLabelText("Role")).not.toBeInTheDocument();
    expect(
      screen.getByRole("link", { name: /watch the match as a guest/ }),
    ).toHaveAttribute("href", "/");
  });
  it("submits credentials and reports actual backend errors", async () => {
    vi.stubGlobal(
      "fetch",
      vi
        .fn()
        .mockResolvedValue(
          new Response(
            JSON.stringify({ message: "Invalid email or password" }),
            { status: 401 },
          ),
        ),
    );
    page("/login");
    fireEvent.change(screen.getByLabelText("Email address"), {
      target: { value: "fan@example.com" },
    });
    fireEvent.change(screen.getByLabelText("Password"), {
      target: { value: "WrongPassword123!" },
    });
    fireEvent.click(screen.getByRole("button", { name: "Sign in" }));
    await waitFor(() =>
      expect(screen.getByRole("alert")).toHaveTextContent(
        "Invalid email or password",
      ),
    );
    expect(sessionStorage.getItem("krikbuzz-token")).toBeNull();
    vi.unstubAllGlobals();
  });
  it("keeps profile data private for guests", () => {
    page("/profile");
    expect(screen.getByText("Join the crowd")).toBeInTheDocument();
    expect(
      screen.getByRole("link", { name: "Sign in to your profile" }),
    ).toHaveAttribute("href", "/login");
  });
  it("exposes push support limitations honestly", () => {
    page("/settings");
    expect(screen.getByRole("alert")).toHaveTextContent(
      "does not support Web Push",
    );
    expect(
      screen.queryByRole("button", { name: "Enable wicket alerts" }),
    ).not.toBeInTheDocument();
  });
});
