import { afterEach, expect, test, vi } from "vitest";
import { cleanup, fireEvent, render, screen } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import client from "../api/client";
import { AuthProvider } from "../context/AuthContext";
import Layout from "./Layout";

afterEach(cleanup);

// Regression: newer browsers return a promise from scrollTo, and an effect that passed it on crashed the app
test("switching tabs works when scrollTo returns a promise", () => {
  vi.spyOn(client, "get").mockResolvedValue({ data: { count: 0 } });
  window.scrollTo = vi.fn(() => Promise.resolve());
  render(
    <AuthProvider><MemoryRouter><Routes><Route element={<Layout />}>
      <Route path="/" element={<p>Home page</p>} />
      <Route path="/more" element={<p>More page</p>} />
    </Route></Routes></MemoryRouter></AuthProvider>,
  );

  fireEvent.click(screen.getByRole("link", { name: "More" }));

  expect(screen.getByText("More page")).toBeTruthy();
});
