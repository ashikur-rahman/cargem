import { api } from "@/lib/api-client";

/** Internal chat (EP-CHAT-001…025, ADR-125…127). Messages are only ever added, never changed. */
export type Person = { id: number; name: string };
export type ConversationKind = "PRIVATE" | "GROUP";
export type ConversationFilter = "ALL" | "PRIVATE" | "GROUP" | "UNREAD";

export type ConversationSummary = {
  id: number;
  kind: ConversationKind;
  name: string;
  otherUserId?: number | null;
  lastSender?: string | null;
  lastMessage?: string | null;
  lastMessageAt?: string | null;
  unread: number;
  left: boolean;
};

export type Participant = {
  userId: number;
  name: string;
  manager: boolean;
  joinedAt: string;
  leftAt?: string | null;
};

export type HistoryEntry = {
  event: "CREATED" | "ADDED" | "REMOVED" | "LEFT" | "MADE_MANAGER";
  userId: number;
  userName: string;
  actorId: number;
  actorName: string;
  at: string;
};

export type ConversationDetail = {
  id: number;
  kind: ConversationKind;
  name: string;
  description?: string | null;
  createdAt: string;
  createdById: number;
  createdByName: string;
  version: number;
  participants: Participant[];
  history: HistoryEntry[];
  canManage: boolean;
  canPost: boolean;
  leftAt?: string | null;
};

export type ChatMessage = {
  id: number;
  senderId: number;
  senderName: string;
  body: string;
  sentAt: string;
  day: string;
  mine: boolean;
  readBy: number;
  attachments: Attachment[];
};

/** A file sent with a message (ADR-131). */
export type Attachment = {
  id: string;
  fileName: string;
  mimeType: string;
  sizeBytes: number;
  originalSizeBytes: number;
  image: boolean;
};

export type Messages = { messages: ChatMessage[]; hasEarlier: boolean };
export type Days = { days: { day: string; messages: number }[] };
export type Unread = {
  total: number;
  conversations: { id: number; unread: number }[];
};

export type MonitorConversation = {
  id: number;
  kind: ConversationKind;
  name: string;
  participants: Person[];
  createdAt: string;
  lastMessageAt?: string | null;
  messages: number;
};
export type MonitorConversations = {
  conversations: MonitorConversation[];
  page: number;
  totalPages: number;
  total: number;
};
export type SearchHit = {
  messageId: number;
  conversationId: number;
  conversationKind: ConversationKind;
  conversationName: string;
  senderName: string;
  body: string;
  sentAt: string;
};
export type SearchResults = {
  hits: SearchHit[];
  page: number;
  totalPages: number;
  total: number;
};
export type Archives = {
  days: {
    day: string;
    conversations: number;
    messages: number;
    archivedAt: string;
  }[];
  page: number;
  totalPages: number;
  total: number;
};

function query(
  params: Record<string, string | number | undefined | null>,
): string {
  const q = new URLSearchParams();
  for (const [k, v] of Object.entries(params)) {
    if (v !== undefined && v !== null && v !== "") q.set(k, String(v));
  }
  const s = q.toString();
  return s ? `?${s}` : "";
}

export const chatApi = {
  people: (q?: string) =>
    api.get<{ people: Person[] }>(`/chat/people${query({ q })}`),
  conversations: (filter: ConversationFilter) =>
    api.get<{ conversations: ConversationSummary[] }>(
      `/chat/conversations${query({ filter })}`,
    ),
  startPrivate: (userId: number) =>
    api.post<ConversationDetail>("/chat/conversations/private", { userId }),
  conversation: (id: number) =>
    api.get<ConversationDetail>(`/chat/conversations/${id}`),
  messages: (
    id: number,
    opts: {
      before?: number | undefined;
      after?: number | undefined;
      day?: string | undefined;
      limit?: number | undefined;
    } = {},
  ) => api.get<Messages>(`/chat/conversations/${id}/messages${query(opts)}`),
  send: (id: number, body: string, clientId: string) =>
    api.post<ChatMessage>(`/chat/conversations/${id}/messages`, {
      body,
      clientId,
    }),
  /** EP-CHAT-015: text (optional) and up to five files in one request. */
  sendWithFiles: (
    id: number,
    body: string,
    clientId: string,
    files: File[],
  ) => {
    const form = new FormData();
    if (body) form.append("body", body);
    form.append("clientId", clientId);
    for (const f of files) form.append("files", f, f.name);
    return api.upload<ChatMessage>(`/chat/conversations/${id}/messages`, form);
  },
  markRead: (id: number, lastMessageId: number) =>
    api.post<Unread>(`/chat/conversations/${id}/read`, { lastMessageId }),
  days: (id: number) => api.get<Days>(`/chat/conversations/${id}/days`),
  unread: () => api.get<Unread>("/chat/unread"),
  createGroup: (name: string, description: string, memberIds: number[]) =>
    api.post<ConversationDetail>("/chat/groups", {
      name,
      description,
      memberIds,
    }),
  updateGroup: (
    id: number,
    body: { name?: string; description?: string; version: number },
  ) => api.patch<ConversationDetail>(`/chat/groups/${id}`, body),
  addMember: (id: number, userId: number) =>
    api.put<ConversationDetail>(`/chat/groups/${id}/members/${userId}`),
  removeMember: (id: number, userId: number) =>
    api.del<ConversationDetail>(`/chat/groups/${id}/members/${userId}`),
  makeManager: (id: number, userId: number) =>
    api.put<ConversationDetail>(`/chat/groups/${id}/managers/${userId}`),
};

export const chatMonitorApi = {
  conversations: (f: {
    type?: string;
    person?: string;
    group?: string;
    day?: string;
    page?: number;
  }) => api.get<MonitorConversations>(`/chat/monitor/conversations${query(f)}`),
  conversation: (id: number) =>
    api.get<ConversationDetail>(`/chat/monitor/conversations/${id}`),
  messages: (
    id: number,
    opts: { day?: string | undefined; before?: number | undefined } = {},
  ) =>
    api.get<Messages>(
      `/chat/monitor/conversations/${id}/messages${query(opts)}`,
    ),
  search: (q: string, day?: string, page?: number) =>
    api.get<SearchResults>(`/chat/monitor/search${query({ q, day, page })}`),
  archives: (page?: number) =>
    api.get<Archives>(`/chat/monitor/archives${query({ page })}`),
  people: () => api.get<{ people: Person[] }>("/chat/monitor/people"),
};

/** "JS" from "Jordan Smith"; one letter for one name. */
export function initials(name: string): string {
  const parts = name.trim().split(/\s+/).filter(Boolean);
  return (
    (
      (parts[0]?.[0] ?? "") +
      (parts.length > 1 ? (parts[parts.length - 1]?.[0] ?? "") : "")
    ).toUpperCase() || "?"
  );
}

/** What a membership event says, for a group's history. */
export function historyText(h: HistoryEntry): string {
  switch (h.event) {
    case "CREATED":
      return `${h.userName} created the group`;
    case "ADDED":
      return `${h.actorName} added ${h.userName}`;
    case "REMOVED":
      return `${h.actorName} removed ${h.userName}`;
    case "LEFT":
      return `${h.userName} left`;
    case "MADE_MANAGER":
      return `${h.actorName} made ${h.userName} a manager`;
  }
}

/** Messages grouped under their London day, in order. */
export function byDay(
  messages: ChatMessage[],
): { day: string; messages: ChatMessage[] }[] {
  const out: { day: string; messages: ChatMessage[] }[] = [];
  for (const m of messages) {
    const last = out[out.length - 1];
    if (last && last.day === m.day) last.messages.push(m);
    else out.push({ day: m.day, messages: [m] });
  }
  return out;
}

/** Merge pages of one conversation: unique by id, oldest first. */
export function mergeMessages(...pages: ChatMessage[][]): ChatMessage[] {
  const map = new Map<number, ChatMessage>();
  for (const page of pages) for (const m of page) map.set(m.id, m);
  return [...map.values()].sort((a, b) => a.id - b.id);
}

/**
 * A message's words without its formatting marks, for a one-line preview: `**bold**`, `*italic*`,
 * `__underline__` lose their marks, `[text](url)` keeps the text, list markers and escapes go, and
 * lines join with spaces.
 */
export function plainPreview(markup: string): string {
  // Escaped characters are set aside first, so a literal \* survives the mark removal.
  const kept: string[] = [];
  const marked = markup.replace(
    /\\([\\*_[\]\-.])/g,
    (_, ch: string) => `\uE000${kept.push(ch) - 1}\uE001`,
  );
  return marked
    .split("\n")
    .map((line) => line.replace(/^\s*(?:[-*]|\d+\.)\s+/, ""))
    .join(" ")
    .replace(/\[([^\]]*)\]\([^)]*\)/g, "$1")
    .replace(/\*\*|__|\*/g, "")
    .replace(/\uE000(\d+)\uE001/g, (_, i: string) => kept[Number(i)] ?? "")
    .replace(/\s+/g, " ")
    .trim();
}

/** Where a chat file is read from: EP-CHAT-016 for participants, EP-CHAT-026 for monitoring. */
export function attachmentUrl(id: string, monitor = false): string {
  return `/api/v1/chat/${monitor ? "monitor/" : ""}attachments/${encodeURIComponent(id)}`;
}
