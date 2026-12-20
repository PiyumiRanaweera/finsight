import { afterEach, expect, test, vi } from "vitest";
import { cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import client from "../api/client";
import ImportPreview from "./ImportPreview";

afterEach(cleanup);

test("leaves duplicates out and sends the user's corrections", async () => {
  const post = vi.spyOn(client, "post").mockResolvedValue({ data: { imported: 1 } });
  const onImported = vi.fn();
  const row = { transactionDate: "2026-03-10", amount: 100, type: "EXPENSE", categoryId: null };
  render(<ImportPreview categories={[{ id: 3, name: "Salary", type: "INCOME" }]} onClose={() => {}} onImported={onImported}
    preview={{ skipped: 0, warnings: [], rows: [
      { ...row, description: "Pay", duplicate: false },
      { ...row, description: "Keells", duplicate: true },
    ] }} />);

  fireEvent.change(screen.getByLabelText("Type for Pay"), { target: { value: "INCOME" } });
  fireEvent.change(screen.getByLabelText("Category for Pay"), { target: { value: "3" } });
  fireEvent.click(screen.getByText("Import 1 transaction"));

  await waitFor(() => expect(onImported).toHaveBeenCalled());
  expect(post).toHaveBeenCalledWith("/import/confirm", {
    rows: [{ ...row, description: "Pay", type: "INCOME", categoryId: 3, accountId: null }],
  });
});
