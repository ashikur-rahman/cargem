import { describe, expect, it } from "vitest";
import {
  byDay,
  type ChatMessage,
  initials,
  mergeMessages,
  plainPreview,
} from "@/features/chat/api";

const m = (id: number, day: string): ChatMessage => ({
  id,
  senderId: 1,
  senderName: "Test User",
  body: `message ${id}`,
  sentAt: `${day}T10:00:00Z`,
  day,
  mine: false,
  readBy: 0,
});

describe("chat helpers", () => {
  it("groups messages under their day, in order", () => {
    const groups = byDay([
      m(1, "2026-12-17"),
      m(2, "2026-12-17"),
      m(3, "2026-12-18"),
    ]);
    expect(groups.map((g) => [g.day, g.messages.length])).toEqual([
      ["2026-12-17", 2],
      ["2026-12-18", 1],
    ]);
  });

  it("merges pages without duplicates, oldest first", () => {
    const merged = mergeMessages(
      [m(3, "2026-12-18"), m(4, "2026-12-18")],
      [m(1, "2026-12-17"), m(3, "2026-12-18")],
    );
    expect(merged.map((x) => x.id)).toEqual([1, 3, 4]);
  });

  it("makes initials from first and last name", () => {
    expect(initials("Jordan Lee Smith")).toBe("JS");
    expect(initials("Sam")).toBe("S");
    expect(initials("  ")).toBe("?");
  });
});

describe("plainPreview", () => {
  it("drops formatting marks and keeps the words", () => {
    expect(
      plainPreview(
        "**Car** is *ready*\n- wash\n- [photos](https://example.com) \\*",
      ),
    ).toBe("Car is ready wash photos *");
  });
});
