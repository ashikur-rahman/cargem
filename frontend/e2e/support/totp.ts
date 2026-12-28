import { createHmac } from "node:crypto";

/** RFC 6238 code (SHA-1, 6 digits, 30 s), the same algorithm as the server's Totp class. */
export function totp(base32Secret: string, at = Date.now()): string {
  const alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
  let bits = "";
  for (const ch of base32Secret.replace(/=+$/, "").toUpperCase()) {
    bits += alphabet.indexOf(ch).toString(2).padStart(5, "0");
  }
  const bytes = Buffer.from(bits.match(/.{8}/g)!.map((b) => parseInt(b, 2)));
  const step = Math.floor(at / 1000 / 30);
  const counter = Buffer.alloc(8);
  counter.writeBigUInt64BE(BigInt(step));
  const hmac = createHmac("sha1", bytes).update(counter).digest();
  const offset = hmac[hmac.length - 1]! & 0x0f;
  const binary = (hmac.readUInt32BE(offset) & 0x7fffffff) % 1_000_000;
  return String(binary).padStart(6, "0");
}

const used = new Map<string, number>();

/** The server takes a code once: a second sign-in by the same account waits for the next one. */
export async function freshTotp(account: string, base32Secret: string): Promise<string> {
  const step = () => Math.floor(Date.now() / 30_000);
  if (used.get(account) === step())
    await new Promise((done) => setTimeout(done, 30_000 - (Date.now() % 30_000) + 500));
  used.set(account, step());
  return totp(base32Secret);
}
