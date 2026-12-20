import { afterEach, expect, test, vi } from "vitest";
import { cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter, Outlet, Route, Routes } from "react-router-dom";
import client from "../api/client";
import Accounts from "./Accounts";

afterEach(cleanup);

test("correcting a card's debt keeps the transactions already counted", async () => {
  // Opened owing 300, and 50.25 was spent on it since
  vi.spyOn(client, "get").mockResolvedValue({ data: [{ id: 4, name: "Visa", type: "CREDIT_CARD", openingBalance: -300, balance: -350.25 }] });
  const put = vi.spyOn(client, "put").mockResolvedValue({});
  render(<MemoryRouter><Routes><Route element={<Outlet context={{ version: 0, changed: () => {} }} />}>
    <Route path="/" element={<Accounts />} />
  </Route></Routes></MemoryRouter>);

  fireEvent.click(await screen.findByText("Visa"));
  const owed = screen.getByLabelText(/Amount owed/);
  expect(owed.value).toBe("350.25");
  fireEvent.change(owed, { target: { value: "400" } });
  fireEvent.click(screen.getByText("Save"));

  await waitFor(() => expect(put).toHaveBeenCalledWith("/accounts/4", { name: "Visa", type: "CREDIT_CARD", openingBalance: -349.75 }));
});
