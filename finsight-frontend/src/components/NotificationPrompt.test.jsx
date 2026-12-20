import { afterEach, beforeEach, expect, test, vi } from "vitest";
import { cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import client, { clearSession } from "../api/client";
import NotificationPrompt from "./NotificationPrompt";

let put, requestPermission, subscription;

beforeEach(() => {
  localStorage.clear();
  subscription = {
    options: { applicationServerKey: new Uint8Array([4, 1, 2]).buffer },
    toJSON: () => ({ endpoint: "https://push.example/1", expirationTime: null, keys: { p256dh: "a", auth: "b" } }),
    unsubscribe: vi.fn().mockResolvedValue(true),
  };
  const pushManager = { getSubscription: vi.fn().mockResolvedValue(null), subscribe: vi.fn().mockResolvedValue(subscription) };
  const registration = { pushManager, showNotification: vi.fn().mockResolvedValue() };
  vi.stubGlobal("PushManager", class {});
  requestPermission = vi.fn().mockImplementation(async () => (Notification.permission = "granted"));
  vi.stubGlobal("Notification", { permission: "default", requestPermission });
  Object.defineProperty(navigator, "serviceWorker", { configurable: true, value: {
    register: vi.fn().mockResolvedValue(registration), ready: Promise.resolve(registration),
    getRegistration: vi.fn().mockImplementation(async () => ({ pushManager: { getSubscription: async () => subscription } })),
  } });
  vi.spyOn(client, "get").mockResolvedValue({ data: { publicKey: "BAEC" } });
  put = vi.spyOn(client, "put").mockResolvedValue({});
});
afterEach(() => {
  cleanup();
  delete navigator.serviceWorker;
  vi.unstubAllGlobals();
});

test("saying yes asks the browser and connects this device", async () => {
  localStorage.setItem("token", "t");
  render(<NotificationPrompt />);
  expect(requestPermission).not.toHaveBeenCalled();
  fireEvent.click(screen.getByText("Turn on"));

  await waitFor(() => expect(localStorage.getItem("notifications")).toBe("on"));
  expect(put).toHaveBeenCalledWith("/notifications/push", { endpoint: "https://push.example/1", keys: { p256dh: "a", auth: "b" } });
});

test("saying no isn't asked again until the next sign-in", () => {
  render(<NotificationPrompt />);
  fireEvent.click(screen.getByText("Not now"));
  expect(requestPermission).not.toHaveBeenCalled();
  cleanup();
  render(<NotificationPrompt />);
  expect(screen.queryByText("Turn on notifications?")).toBeNull();

  cleanup();
  clearSession();
  render(<NotificationPrompt />);
  expect(screen.getByText("Turn on notifications?")).toBeTruthy();
});

test("signing out disconnects the device, so the next person doesn't see these messages", async () => {
  clearSession();
  await waitFor(() => expect(subscription.unsubscribe).toHaveBeenCalled());
});
