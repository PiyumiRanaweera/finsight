import client, { PUSH_CHOICE } from "../api/client";

// "on" or "off" for this device. Missing until the person has answered, and again after signing out.
export const getChoice = () => localStorage.getItem(PUSH_CHOICE);
export const decline = () => localStorage.setItem(PUSH_CHOICE, "off");

/** iPhones only support this once the app is on the home screen. */
export const supported = () => "serviceWorker" in navigator && "PushManager" in window && "Notification" in window;
export const blocked = () => supported() && Notification.permission === "denied";
export const isOn = () => supported() && getChoice() === "on" && Notification.permission === "granted";
export const shouldAsk = () => supported() && getChoice() === null && !blocked();

const toBytes = (base64) => Uint8Array.from(atob(base64.replace(/-/g, "+").replace(/_/g, "/")), (c) => c.charCodeAt(0));
const toBase64 = (buffer) => btoa(String.fromCharCode(...new Uint8Array(buffer))).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");

async function connect() {
  await navigator.serviceWorker.register("/sw.js");
  const { pushManager } = await navigator.serviceWorker.ready;
  const { publicKey } = (await client.get("/notifications/push-key")).data;
  if (!localStorage.getItem("token")) throw new Error("Signed out in the meantime");
  let subscription = await pushManager.getSubscription();
  if (subscription && toBase64(subscription.options.applicationServerKey) !== publicKey) {
    await subscription.unsubscribe(); // made for another server
    subscription = null;
  }
  subscription ??= await pushManager.subscribe({ userVisibleOnly: true, applicationServerKey: toBytes(publicKey) });
  const { endpoint, keys } = subscription.toJSON();
  await client.put("/notifications/push", { endpoint, keys });
}

/** Must run from a tap: browsers ignore the question otherwise. Returns false if the person said no. */
export async function enable() {
  if ((await Notification.requestPermission()) !== "granted") {
    decline();
    return false;
  }
  await connect();
  localStorage.setItem(PUSH_CHOICE, "on");
  const registration = await navigator.serviceWorker.ready;
  await registration.showNotification("Notifications are on", {
    body: "You'll hear about bills and budgets here.", icon: "/icons/icon-192.png", badge: "/icons/badge-96.png", tag: "welcome",
  });
  return true;
}

export async function disable() {
  const registration = await navigator.serviceWorker.getRegistration();
  const subscription = await registration?.pushManager.getSubscription();
  if (subscription) {
    await subscription.unsubscribe();
    await client.delete("/notifications/push", { params: { endpoint: subscription.endpoint } });
  }
  decline();
}

/** Browsers replace subscriptions now and then, so tell the server the current one whenever the app opens. */
export async function sync() {
  if (!isOn()) return;
  try { await connect(); } catch { /* tried again next time */ }
}
