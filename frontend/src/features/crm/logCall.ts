import { activitiesApi } from "@/features/crm/activities";

/** What a salesperson writes down after a call. */
export type CallNote = { outcome: string; noAnswer: boolean };

const NO_ANSWER = "No answer";

/** The longest outcome a follow-up keeps, with room for "No answer: " before it. */
export const CALL_NOTE_MAX = 255 - `${NO_ANSWER}: `.length;

/**
 * Logs a call that was just made, with the two commands a follow-up call already has: booked for now
 * (EP-ACT-002), then marked done with what came of it (EP-ACT-004). The call therefore counts for the
 * lead's temperature and its last contact like any other. When only the second command fails, the
 * caller keeps the booked call's id and a retry finishes that one instead of booking another.
 * A call nobody answered says so in its outcome too, which is all a colleague reads of it later.
 */
export async function logCall(
  leadPublicId: string,
  note: CallNote,
  booked: number | null,
  onBooked: (id: number) => void,
  api: Pick<typeof activitiesApi, "schedule" | "complete"> = activitiesApi,
): Promise<void> {
  let id = booked;
  if (id == null) {
    const call = await api.schedule({
      leadPublicId,
      typeCode: "CALL",
      dueAt: new Date().toISOString(),
      reminderMinutes: 0,
    });
    id = call.id;
    onBooked(id);
  }
  const said = note.outcome.trim();
  // Without a note the server writes "No answer" itself.
  await api.complete(
    id,
    note.noAnswer && said ? `${NO_ANSWER}: ${said}` : said || undefined,
    note.noAnswer,
  );
}
