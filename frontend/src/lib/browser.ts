/**
 * Browser features that exist only in a "secure context" (https, or localhost), with fallbacks so the
 * app also works when it is opened over plain http on the office network, e.g. http://192.168.128.216:8089.
 *
 * On an insecure origin both `crypto.randomUUID` and `navigator.clipboard` are undefined. That is why
 * chat messages could not be sent and the Copy buttons did nothing there (code review, finding 5).
 * `crypto.getRandomValues` and `document.execCommand("copy")` are available over http as well, so we fall
 * back to those. Once the app is served over https the fallbacks are never reached.
 */

/**
 * A random RFC 4122 version-4 UUID. Uses `crypto.randomUUID` where it exists, otherwise builds one from
 * `crypto.getRandomValues` (which, unlike `randomUUID`, is available on an insecure origin too).
 */
export function randomId(): string {
  const c = globalThis.crypto;
  if (typeof c?.randomUUID === "function") {
    return c.randomUUID();
  }
  const bytes = new Uint8Array(16);
  c.getRandomValues(bytes);
  const hex: string[] = [];
  for (let i = 0; i < 16; i++) {
    let v = bytes[i] ?? 0;
    if (i === 6) v = (v & 0x0f) | 0x40; // version 4
    if (i === 8) v = (v & 0x3f) | 0x80; // variant 10xx
    hex.push(v.toString(16).padStart(2, "0"));
  }
  return [
    hex.slice(0, 4).join(""),
    hex.slice(4, 6).join(""),
    hex.slice(6, 8).join(""),
    hex.slice(8, 10).join(""),
    hex.slice(10, 16).join(""),
  ].join("-");
}

/**
 * Copies `text` to the clipboard, returning whether it worked. Uses the async Clipboard API where it is
 * available (https/localhost); otherwise a hidden-textarea + `execCommand("copy")` fallback that also
 * works over http. Never throws.
 */
export async function copyText(text: string): Promise<boolean> {
  const clip = globalThis.navigator?.clipboard;
  if (typeof clip?.writeText === "function") {
    try {
      await clip.writeText(text);
      return true;
    } catch {
      // The API exists but was blocked (permissions, focus); fall back below.
    }
  }
  return copyWithTextarea(text);
}

function copyWithTextarea(text: string): boolean {
  if (typeof document === "undefined") {
    return false;
  }
  const field = document.createElement("textarea");
  field.value = text;
  field.setAttribute("readonly", "");
  field.style.position = "fixed";
  field.style.top = "-1000px";
  field.style.opacity = "0";
  document.body.appendChild(field);
  field.select();
  field.setSelectionRange(0, text.length);
  let ok = false;
  try {
    ok = document.execCommand("copy");
  } catch {
    ok = false;
  }
  document.body.removeChild(field);
  return ok;
}
