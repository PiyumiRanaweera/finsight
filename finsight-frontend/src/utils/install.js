// Chrome and Edge fire this once, early, when the app can be installed. Keep it for the Settings page.
let promptEvent = null;
const listeners = new Set();
const notify = () => listeners.forEach((l) => l());

window.addEventListener("beforeinstallprompt", (e) => {
  e.preventDefault();
  promptEvent = e;
  notify();
});
window.addEventListener("appinstalled", () => {
  promptEvent = null;
  notify();
});

export const subscribe = (listener) => {
  listeners.add(listener);
  return () => listeners.delete(listener);
};
export const getInstallPrompt = () => promptEvent;
export const isInstalled = () =>
  window.matchMedia("(display-mode: standalone)").matches || window.navigator.standalone === true;
export const isIOS = () => /iphone|ipad|ipod/i.test(navigator.userAgent);

export async function install() {
  const event = promptEvent;
  promptEvent = null; // can only be used once
  notify();
  await event?.prompt();
}
