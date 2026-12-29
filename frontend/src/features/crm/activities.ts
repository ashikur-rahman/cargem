import { api } from "@/lib/api-client";
import { formatDate, formatTime } from "@/lib/format";
import type { components } from "@/generated/openapi";

type Schemas = components["schemas"];

/**
 * A follow-up or booking (EP-ACT-001, ADR-106, ADR-137); overdue and remindAt are the server's.
 * A booking on a customer with no open lead has no leadPublicId.
 */
export type ActivityItem = Required<
  Omit<
    Schemas["ActivityItem"],
    | "status"
    | "leadPublicId"
    | "vehicleRegistration"
    | "completedAt"
    | "outcome"
    | "cancelReason"
    | "customerPublicId"
    | "endsAt"
    | "description"
    | "vehicleDescription"
    | "arrivedAt"
    | "arrivedByName"
    | "createdByName"
  >
> & {
  status: "OPEN" | "COMPLETED" | "CANCELLED";
  leadPublicId?: string;
  vehicleRegistration?: string;
  completedAt?: string;
  outcome?: string;
  cancelReason?: string;
  customerPublicId?: string;
  endsAt?: string;
  description?: string;
  vehicleDescription?: string;
  arrivedAt?: string;
  arrivedByName?: string;
  createdByName?: string;
};

/** What an edit sends (ADR-139); the notes and vehicle stay as they are when left out. */
export type BookingEdit = {
  dueAt: string;
  endsAt?: string;
  vehicleRegistration?: string;
  description?: string;
  reason: string;
};

/** EP-ACT-012: one kept edit of a booking. */
export type ActivityEdit = {
  editedAt: string;
  editedByName?: string;
  reason: string;
  oldDueAt: string;
  newDueAt: string;
  oldEndsAt?: string;
  newEndsAt?: string;
  oldVehicleRegistration?: string;
  newVehicleRegistration?: string;
  oldSubject: string;
  newSubject: string;
  descriptionChanged: boolean;
};

export type ActivityOptions = {
  types: { code: string; label: string }[];
  responsible: { id: number; name: string }[];
  /** The types where the customer comes in, so an arrival can be marked (ADR-137). */
  onPremisesTypes: string[];
};

export type ScheduleBody = {
  leadPublicId?: string;
  customerPublicId?: string;
  typeCode: string;
  subject?: string;
  dueAt: string;
  endsAt?: string;
  description?: string;
  vehicleRegistration?: string;
  vehicleDescription?: string;
  reminderMinutes?: number;
  responsibleUserId?: number;
};

export type VehicleClash = {
  id: number;
  typeLabel: string;
  dueAt: string;
  endsAt?: string;
  responsibleName: string;
  /** False for another viewing of the car within 48 hours that does not overlap (ADR-150). */
  sameTime: boolean;
};

export type DiaryCustomer = {
  publicId: string;
  name: string;
  phone?: string;
  email?: string;
  vehicleRegistration?: string;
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
    api.get<ActivityItem[]>(
      `/crm/activities?leadPublicId=${encodeURIComponent(leadPublicId)}`,
    ),
  /** A customer's bookings, for the customer profile (ADR-137). */
  forCustomer: (customerPublicId: string) =>
    api.get<ActivityItem[]>(
      `/crm/activities?customerPublicId=${encodeURIComponent(customerPublicId)}`,
    ),
  /** The caller's open follow-ups due before `to`, for the reminder banner. */
  openBefore: (to: string) =>
    api.get<ActivityItem[]>(
      `/crm/activities?status=OPEN&to=${encodeURIComponent(to)}`,
    ),
  /** EP-ACT-001 over a due-date window, for the Activities page. */
  between: (from: string, to: string, status?: string, userId?: number) => {
    const q = new URLSearchParams({ from, to });
    if (status) q.set("status", status);
    if (userId) q.set("userId", String(userId));
    return api.get<ActivityItem[]>(`/crm/activities?${q.toString()}`);
  },
  options: () => api.get<ActivityOptions>("/crm/activities/options"),
  schedule: (body: ScheduleBody) =>
    api.post<ActivityItem>("/crm/activities", body),
  reschedule: (a: ActivityItem, dueAt: string) =>
    api.patch<ActivityItem>(`/crm/activities/${a.id}`, {
      subject: a.subject,
      dueAt,
      reminderMinutes: a.reminderMinutes,
      version: a.version,
    }),
  /** EP-ACT-003 with a reason (ADR-139): required for a handover, and the edit is kept. */
  edit: (a: ActivityItem, body: BookingEdit) =>
    api.patch<ActivityItem>(`/crm/activities/${a.id}`, {
      subject: a.subject,
      reminderMinutes: a.reminderMinutes,
      version: a.version,
      ...body,
    }),
  /** EP-ACT-012 (ADR-139): a booking's recorded edits, newest first. */
  edits: (id: number) => api.get<ActivityEdit[]>(`/crm/activities/${id}/edits`),
  /** `noAnswer`: a call the customer did not answer (ADR-149). */
  complete: (id: number, outcome?: string, noAnswer = false) =>
    api.post<ActivityItem>(`/crm/activities/${id}/complete`, {
      ...(outcome ? { outcome } : {}),
      ...(noAnswer ? { noAnswer } : {}),
    }),
  cancel: (id: number, reason: string) =>
    api.post<ActivityItem>(`/crm/activities/${id}/cancel`, { reason }),
  myDay: (userId?: number) =>
    api.get<MyDay>(userId ? `/crm/my-day?userId=${userId}` : "/crm/my-day"),
  /** EP-ACT-006: the shared diary over a window (diary.use). */
  diary: (from: string, to: string, type?: string) => {
    const q = new URLSearchParams({ from, to });
    if (type) q.set("type", type);
    return api.get<ActivityItem[]>(`/crm/diary?${q.toString()}`);
  },
  /** EP-ACT-011: customers to book from the diary. */
  findCustomers: (q: string) =>
    api.get<DiaryCustomer[]>(`/crm/diary/customers?q=${encodeURIComponent(q)}`),
  /** EP-ACT-007: reception marks the customer arrived. */
  arrived: (id: number) =>
    api.post<ActivityItem>(`/crm/activities/${id}/arrived`, {}),
  /**
   * EP-ACT-008: other bookings of the same car at overlapping times, and for a viewing the car's
   * other viewings within 48 hours (ADR-150).
   */
  clashes: (
    registration: string,
    from: string,
    to?: string,
    excludeId?: number,
    type?: string,
  ) => {
    const q = new URLSearchParams({ registration, from });
    if (to) q.set("to", to);
    if (excludeId) q.set("excludeId", String(excludeId));
    if (type) q.set("type", type);
    return api.get<VehicleClash[]>(
      `/crm/activities/vehicle-clashes?${q.toString()}`,
    );
  },
  /** EP-ACT-009: the caller's customers who have arrived. */
  arrivals: () => api.get<ActivityItem[]>("/crm/arrivals"),
  /** EP-ACT-010. */
  arrivalSeen: (id: number) =>
    api.post<void>(`/crm/activities/${id}/arrival-seen`, {}),
};

/** A booking's own title, or none when it only repeats its type. */
export function ownTitle(a: ActivityItem): string | undefined {
  // Test drives booked before 28 Dec carry the type's former title (ADR-145).
  const repeats =
    a.subject === a.typeLabel ||
    (a.typeCode === "TEST_DRIVE" && a.subject === "Test drive");
  return repeats ? undefined : a.subject;
}

/** Where a booking is opened from: its lead when it has one, otherwise its customer. */
export function bookingLink(a: ActivityItem): string | undefined {
  if (a.leadPublicId) return `/crm/leads/${a.leadPublicId}`;
  if (a.customerPublicId) return `/crm/customers/${a.customerPublicId}`;
  return undefined;
}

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

/** When a booking happens: its start, and its end when it has one (London time). */
export function bookingWhen(a: ActivityItem): string {
  return a.endsAt
    ? `${formatDate(a.dueAt)}–${formatTime(a.endsAt)}`
    : formatDate(a.dueAt);
}
