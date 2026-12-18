import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import Dialog from "@/components/ui/Dialog";
import {
  chatApi,
  type ConversationDetail,
  type Person,
} from "@/features/chat/api";
import PeoplePicker from "@/features/chat/components/PeoplePicker";
import { ApiError } from "@/lib/api-client";

function errorText(e: unknown, fallback: string): string {
  return e instanceof ApiError ? (e.problem.detail ?? fallback) : fallback;
}

/** Start or reopen a private conversation with one colleague (EP-CHAT-003). */
export function NewConversationDialog({
  open,
  onClose,
  onOpened,
}: {
  open: boolean;
  onClose: () => void;
  onOpened: (c: ConversationDetail) => void;
}) {
  const qc = useQueryClient();
  const start = useMutation({
    mutationFn: (p: Person) => chatApi.startPrivate(p.id),
    onSuccess: (c) => {
      void qc.invalidateQueries({ queryKey: ["chat", "conversations"] });
      onOpened(c);
    },
  });
  return (
    <Dialog open={open} title="New conversation" onClose={onClose}>
      <p className="text-subtle">Choose a colleague to message privately.</p>
      <PeoplePicker
        id="new-chat-search"
        selected={[]}
        multiple={false}
        onToggle={(p) => start.mutate(p)}
      />
      {start.isError && (
        <p className="form-error" role="alert">
          {errorText(start.error, "Could not start the conversation.")}
        </p>
      )}
    </Dialog>
  );
}

/** Create a group (EP-CHAT-004); shown only to chat.create_group holders, refused by the API otherwise. */
export function NewGroupDialog({
  open,
  onClose,
  onCreated,
}: {
  open: boolean;
  onClose: () => void;
  onCreated: (c: ConversationDetail) => void;
}) {
  const qc = useQueryClient();
  const [name, setName] = useState("");
  const [description, setDescription] = useState("");
  const [members, setMembers] = useState<Person[]>([]);
  const create = useMutation({
    mutationFn: () =>
      chatApi.createGroup(
        name.trim(),
        description.trim(),
        members.map((m) => m.id),
      ),
    onSuccess: (c) => {
      void qc.invalidateQueries({ queryKey: ["chat", "conversations"] });
      setName("");
      setDescription("");
      setMembers([]);
      onCreated(c);
    },
  });
  const toggle = (p: Person) =>
    setMembers((m) =>
      m.some((x) => x.id === p.id) ? m.filter((x) => x.id !== p.id) : [...m, p],
    );
  return (
    <Dialog
      open={open}
      title="New group"
      onClose={onClose}
      footer={
        <>
          <button type="button" className="button-secondary" onClick={onClose}>
            Cancel
          </button>
          <button
            type="button"
            className="button-primary"
            disabled={!name.trim() || create.isPending}
            onClick={() => create.mutate()}
          >
            {create.isPending ? "Creating…" : "Create group"}
          </button>
        </>
      }
    >
      <div className="field">
        <label htmlFor="group-name">Group name</label>
        <input
          id="group-name"
          maxLength={120}
          value={name}
          onChange={(e) => setName(e.target.value)}
        />
      </div>
      <div className="field">
        <label htmlFor="group-description">Description (optional)</label>
        <textarea
          id="group-description"
          maxLength={500}
          rows={2}
          value={description}
          onChange={(e) => setDescription(e.target.value)}
        />
      </div>
      <p className="field-label">
        Members{members.length > 0 ? ` (${members.length})` : ""}
      </p>
      {members.length > 0 && (
        <ul className="chat-chosen" aria-label="Chosen members">
          {members.map((m) => (
            <li key={m.id}>
              <button
                type="button"
                className="chip"
                onClick={() => toggle(m)}
                aria-label={`Remove ${m.name}`}
              >
                {m.name} ×
              </button>
            </li>
          ))}
        </ul>
      )}
      <PeoplePicker
        id="group-people"
        multiple
        selected={members.map((m) => m.id)}
        onToggle={toggle}
      />
      {create.isError && (
        <p className="form-error" role="alert">
          {errorText(create.error, "Could not create the group.")}
        </p>
      )}
    </Dialog>
  );
}
