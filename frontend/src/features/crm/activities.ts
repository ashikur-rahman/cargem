import { api } from "@/lib/api-client";
import type { components } from "@/generated/openapi";

type Schemas = components["schemas"];

/** A follow-up (EP-ACT-001, ADR-106); overdue and remindAt are the server's. */
export type ActivityItem = Required<
  Omit<
    Schemas["ActivityItem"],
    "status" | "vehicleRegistration" | "completedAt" | "outcome" | "cancelReason"
  >
> & {
  status: "OPEN" | "COMPLETED" | "CANCELLED";
  vehicleRegistration?: string;
  completedAt?: string;
  outcome?: string;
  cancelReason?: string;
};

export type ActivityOptions = {
  types: { code: string; label: string }[];
  responsible: { id: number; name: string }[];
};

export type ScheduleBody = {
  leadPublicId: string;
  typeCode: string;
  subject: string;
  dueAt: string;
  reminderMinutes?: number;
  responsibleUserId?: number;
};

export type MyDay = Required<
  Omit<Schemas["MyDay"], "byStage" | "overdueAndToday" | "upcoming">
> & {
  byStage: { code: string; label: string; count: number }[];
  overdueAndToday: ActivityItem[];
  upcoming: ActivityItem[];
};

export const activitiesApi = {
  forLead: (leadPublicId: string) =>
    api.get<ActivityItem[]>(`/crm/activities?leadPublicId=${encodeURIComponent(leadPublicId)}`),
  /** The caller's open follow-ups due before `to`, for the reminder banner. */
  openBefore: (to: string) =>
    api.get<ActivityItem[]>(`/crm/activities?status=OPEN&to=${encodeURIComponent(to)}`),
  /** EP-ACT-001 over a due-date window, for the Activities page. */
  between: (from: string, to: string, status?: string, userId?: number) => {
    const q = new URLSearchParams({ from, to });
    if (status) q.set("status", status);
    if (userId) q.set("userId", String(userId));
    return api.get<ActivityItem[]>(`/crm/activities?${q.toString()}`);
  },
  options: () => api.get<ActivityOptions>("/crm/activities/options"),
  schedule: (body: ScheduleBody) => api.post<ActivityItem>("/crm/activities", body),
  reschedule: (a: ActivityItem, dueAt: string) =>
    api.patch<ActivityItem>(`/crm/activities/${a.id}`, {
      subject: a.subject,
      dueAt,
      reminderMinutes: a.reminderMinutes,
      version: a.version,
    }),
  complete: (id: number, outcome?: string) =>
    api.post<ActivityItem>(`/crm/activities/${id}/complete`, outcome ? { outcome } : {}),
  cancel: (id: number, reason: string) =>
    api.post<ActivityItem>(`/crm/activities/${id}/cancel`, { reason }),
  myDay: (userId?: number) =>
    api.get<MyDay>(userId ? `/crm/my-day?userId=${userId}` : "/crm/my-day"),
};

/** A datetime-local value (the browser's time, which is London for staff) as an ISO instant. */
export function localInputToIso(value: string): string {
  return new Date(value).toISOString();
}

/** An ISO instant as a datetime-local value. */
export function isoToLocalInput(iso: string): string {
  const d = new Date(iso);
  const pad = (n: number) => String(n).padStart(2, "0");
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
}
