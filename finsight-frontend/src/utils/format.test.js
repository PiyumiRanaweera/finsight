import { expect, test } from "vitest";
import { todayISO, upcomingDates } from "./format";

test("todayISO uses the local date, even just after midnight", () => {
  expect(todayISO(new Date(2026, 2, 5, 0, 30))).toBe("2026-03-05");
});

test("a payment on the 31st uses the last day of shorter months, then returns", () => {
  expect(upcomingDates("2026-12-31", "MONTHLY", 4)).toEqual(["2026-12-31", "2027-01-31", "2027-02-28", "2027-03-31"]);
  expect(upcomingDates("2026-12-28", "WEEKLY", 2)).toEqual(["2026-12-28", "2027-01-04"]);
});
