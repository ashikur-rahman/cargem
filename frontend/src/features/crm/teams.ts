import { api } from "@/lib/api-client";

/** Sales teams and staff leave (ADR-110, EP-TEAM, EP-LEAVE). */
export type Member = { userId: number; name: string };
export type Team = { id: number; name: string; active: boolean; version: number; members: Member[] };
export type Executive = { userId: number; name: string; teamId?: number };
export type Teams = { teams: Team[]; executives: Executive[] };
export type Leave = {
  id: number;
  userId: number;
  name: string;
  startDate: string;
  endDate: string;
  current: boolean;
};
export type LeaveList = { leave: Leave[]; executives: Member[] };

export const teamsApi = {
  list: () => api.get<Teams>("/crm/teams"),
  create: (name: string) => api.post<Teams>("/crm/teams", { name }),
  update: (id: number, body: { name?: string; active?: boolean; version: number }) =>
    api.patch<Teams>(`/crm/teams/${id}`, body),
  addMember: (id: number, userId: number) => api.put<Teams>(`/crm/teams/${id}/members/${userId}`),
  removeMember: (id: number, userId: number) => api.del<Teams>(`/crm/teams/${id}/members/${userId}`),
};

export const leaveApi = {
  all: () => api.get<LeaveList>("/crm/leave"),
  add: (userId: number, startDate: string, endDate: string) =>
    api.post<LeaveList>("/crm/leave", { userId, startDate, endDate }),
  cancel: (id: number) => api.del<LeaveList>(`/crm/leave/${id}`),
  mine: () => api.get<Leave[]>("/crm/leave/mine"),
  addMine: (startDate: string, endDate: string) => api.post<Leave[]>("/crm/leave/mine", { startDate, endDate }),
  cancelMine: (id: number) => api.del<Leave[]>(`/crm/leave/mine/${id}`),
};

/** "Mon 22 Dec 2026", or "Mon 22 – Wed 24 Dec 2026" for a range. Dates are calendar days. */
export function leaveText(start: string, end: string): string {
  const fmt = (iso: string, opts: Intl.DateTimeFormatOptions) =>
    new Intl.DateTimeFormat("en-GB", { ...opts, timeZone: "UTC" }).format(new Date(`${iso}T00:00:00Z`));
  const full: Intl.DateTimeFormatOptions = { weekday: "short", day: "numeric", month: "short", year: "numeric" };
  if (start === end) return fmt(start, full);
  return `${fmt(start, full)} – ${fmt(end, full)}`;
}

/** Days in a leave, counting both ends. */
export function leaveDays(start: string, end: string): number {
  return Math.round((Date.parse(end) - Date.parse(start)) / 86_400_000) + 1;
}

/** Today in London as yyyy-mm-dd, the value a date input takes. */
export function londonToday(): string {
  return new Intl.DateTimeFormat("en-CA", { timeZone: "Europe/London" }).format(new Date());
}
