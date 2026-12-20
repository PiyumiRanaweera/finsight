import { afterEach, expect, test, vi } from "vitest";
import { cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import client from "../api/client";
import Categories from "./Categories";

afterEach(cleanup);

// Regression: this page used to call DELETE /transactions/{id} with a category's ID
test("deleting a category calls the categories endpoint", async () => {
  vi.spyOn(client, "get").mockResolvedValue({ data: [{ id: 7, name: "Food", type: "EXPENSE" }] });
  const del = vi.spyOn(client, "delete").mockResolvedValue({});
  render(<MemoryRouter><Categories /></MemoryRouter>);

  fireEvent.click(await screen.findByLabelText("Edit Food"));
  fireEvent.click(await screen.findByLabelText("Delete Food"));
  fireEvent.click(await screen.findByText("Delete"));

  await waitFor(() => expect(del).toHaveBeenCalledExactlyOnceWith("/categories/7"));
});
