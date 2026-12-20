import { afterEach, beforeEach, expect, test, vi } from "vitest";
import { cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import client from "../api/client";
import TransactionSheet from "./TransactionSheet";

const DATA = {
  "/categories": [{ id: 1, name: "Food", type: "EXPENSE" }, { id: 2, name: "Salary", type: "INCOME" }],
  "/accounts": [{ id: 5, name: "Bank" }, { id: 6, name: "Cash" }],
};
let post;

beforeEach(() => {
  localStorage.clear();
  vi.spyOn(client, "get").mockImplementation(async (url) => ({ data: DATA[url] }));
  post = vi.spyOn(client, "post").mockResolvedValue({});
});
afterEach(cleanup);

const open = (tx = {}) => {
  const onClose = vi.fn();
  render(<MemoryRouter><TransactionSheet tx={{ transactionDate: "2026-12-20", ...tx }} onClose={onClose} onSaved={() => {}} /></MemoryRouter>);
  return onClose;
};

test("an amount and a category are enough, and the last account is remembered", async () => {
  localStorage.setItem("lastAccount", "6");
  const onClose = open();
  fireEvent.click(await screen.findByRole("button", { name: "Food" }));
  expect(screen.queryByRole("button", { name: "Salary" })).toBeNull(); // income categories are kept apart
  fireEvent.change(screen.getByLabelText("Amount"), { target: { value: "450.50" } });
  fireEvent.click(screen.getByText("Save"));

  await waitFor(() => expect(onClose).toHaveBeenCalled());
  expect(post).toHaveBeenCalledWith("/transactions",
    { amount: 450.5, type: "EXPENSE", transactionDate: "2026-12-20", categoryId: 1, accountId: 6, description: "Food" });
});

test("a transfer is saved as a transfer, not as a transaction", async () => {
  const onClose = open({ type: "TRANSFER" });
  fireEvent.change(await screen.findByLabelText("From"), { target: { value: "5" } });
  fireEvent.change(screen.getByLabelText("To"), { target: { value: "6" } });
  fireEvent.change(screen.getByLabelText("Amount"), { target: { value: "1000" } });
  fireEvent.click(screen.getByText("Save"));

  await waitFor(() => expect(onClose).toHaveBeenCalled());
  expect(post).toHaveBeenCalledExactlyOnceWith("/transfers",
    { amount: 1000, transferDate: "2026-12-20", fromAccountId: 5, toAccountId: 6, note: null });
});
