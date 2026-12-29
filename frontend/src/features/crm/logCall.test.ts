import { describe, expect, it, vi } from "vitest";
import type { ActivityItem } from "@/features/crm/activities";
import { CALL_NOTE_MAX, logCall } from "@/features/crm/logCall";

const booked = { id: 7 } as ActivityItem;

describe("logging a call that was just made", () => {
  it("books it for now and marks it done with what came of it", async () => {
    const api = { schedule: vi.fn().mockResolvedValue(booked), complete: vi.fn().mockResolvedValue(booked) };
    const onBooked = vi.fn();
    await logCall("l-1", { outcome: "  Coming on Friday ", noAnswer: false }, null, onBooked, api);
    expect(api.schedule).toHaveBeenCalledWith(
      expect.objectContaining({ leadPublicId: "l-1", typeCode: "CALL", reminderMinutes: 0 }),
    );
    const due = Date.parse(api.schedule.mock.calls[0]![0].dueAt);
    expect(Math.abs(Date.now() - due)).toBeLessThan(5_000);
    expect(onBooked).toHaveBeenCalledWith(7);
    expect(api.complete).toHaveBeenCalledWith(7, "Coming on Friday", false);
  });

  it("finishes the call an earlier try booked, and never books a second", async () => {
    const api = { schedule: vi.fn(), complete: vi.fn().mockResolvedValue(booked) };
    await logCall("l-1", { outcome: "", noAnswer: true }, 7, vi.fn(), api);
    expect(api.schedule).not.toHaveBeenCalled();
    expect(api.complete).toHaveBeenCalledWith(7, undefined, true);
  });

  it("says that nobody answered in front of the note", async () => {
    const api = { schedule: vi.fn().mockResolvedValue(booked), complete: vi.fn().mockResolvedValue(booked) };
    await logCall("l-1", { outcome: "Left a voicemail", noAnswer: true }, null, vi.fn(), api);
    expect(api.complete).toHaveBeenCalledWith(7, "No answer: Left a voicemail", true);
    expect(`No answer: ${"x".repeat(CALL_NOTE_MAX)}`).toHaveLength(255);
  });

  it("tells the caller which call was booked before it fails to mark it done", async () => {
    const api = { schedule: vi.fn().mockResolvedValue(booked), complete: vi.fn().mockRejectedValue(new Error("offline")) };
    const onBooked = vi.fn();
    await expect(logCall("l-1", { outcome: "", noAnswer: false }, null, onBooked, api)).rejects.toThrow("offline");
    expect(onBooked).toHaveBeenCalledWith(7);
  });
});
