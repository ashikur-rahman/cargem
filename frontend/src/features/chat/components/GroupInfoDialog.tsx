import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import Dialog from "@/components/ui/Dialog";
import {
  chatApi,
  historyText,
  initials,
  type ConversationDetail,
  type Person,
} from "@/features/chat/api";
import PeoplePicker from "@/features/chat/components/PeoplePicker";
import { ApiError } from "@/lib/api-client";
import { formatDate } from "@/lib/format";
import { useSession } from "@/lib/permissions";

/**
 * A group's details, members and history (EP-CHAT-005). Its managers rename it, edit the
 * description, add and remove members and appoint managers (EP-CHAT-010…013); anyone may leave.
 * Removed members stay listed with the date they left.
 */
export default function GroupInfoDialog({
  open,
  onClose,
  group,
}: {
  open: boolean;
  onClose: () => void;
  group: ConversationDetail;
}) {
  const qc = useQueryClient();
  const session = useSession();
  const [editing, setEditing] = useState(false);
  const [adding, setAdding] = useState(false);
  const [name, setName] = useState(group.name);
  const [description, setDescription] = useState(group.description ?? "");
  const refresh = (c: ConversationDetail) => {
    qc.setQueryData(["chat", "conversation", c.id], c);
    void qc.invalidateQueries({ queryKey: ["chat", "conversations"] });
    void qc.invalidateQueries({ queryKey: ["chat", "latest", c.id] });
  };
  const act = useMutation({
    mutationFn: (fn: () => Promise<ConversationDetail>) => fn(),
    onSuccess: refresh,
  });
  const current = group.participants.filter((p) => !p.leftAt);
  const former = group.participants.filter((p) => p.leftAt);
  const me = current.find((p) => p.userId === session.user.id);

  return (
    <Dialog open={open} title={group.name} onClose={onClose} wide>
      {!editing ? (
        <div className="chat-group-head">
          <div>
            {group.description && <p>{group.description}</p>}
            <p className="text-subtle">
              Created by {group.createdByName} on {formatDate(group.createdAt)}
            </p>
          </div>
          {group.canManage && (
            <button
              type="button"
              className="button-secondary"
              onClick={() => {
                setName(group.name);
                setDescription(group.description ?? "");
                setEditing(true);
              }}
            >
              Rename or describe
            </button>
          )}
        </div>
      ) : (
        <form
          className="chat-group-edit"
          onSubmit={(e) => {
            e.preventDefault();
            act.mutate(() =>
              chatApi.updateGroup(group.id, {
                name: name.trim(),
                description: description.trim(),
                version: group.version,
              }),
            );
            setEditing(false);
          }}
        >
          <div className="field">
            <label htmlFor="edit-group-name">Group name</label>
            <input
              id="edit-group-name"
              maxLength={120}
              value={name}
              onChange={(e) => setName(e.target.value)}
            />
          </div>
          <div className="field">
            <label htmlFor="edit-group-description">Description</label>
            <textarea
              id="edit-group-description"
              rows={2}
              maxLength={500}
              value={description}
              onChange={(e) => setDescription(e.target.value)}
            />
          </div>
          <div className="chat-inline-actions">
            <button
              type="submit"
              className="button-primary"
              disabled={!name.trim()}
            >
              Save
            </button>
            <button
              type="button"
              className="button-secondary"
              onClick={() => setEditing(false)}
            >
              Cancel
            </button>
          </div>
        </form>
      )}

      <section aria-labelledby="group-members-title">
        <div className="chat-group-head">
          <h3 id="group-members-title">Members ({current.length})</h3>
          {group.canManage && (
            <button
              type="button"
              className="button-secondary"
              onClick={() => setAdding((a) => !a)}
            >
              {adding ? "Done adding" : "Add people"}
            </button>
          )}
        </div>
        {adding && (
          <PeoplePicker
            id="group-add-search"
            multiple={false}
            selected={[]}
            exclude={current.map((p) => p.userId)}
            onToggle={(p: Person) =>
              act.mutate(() => chatApi.addMember(group.id, p.id))
            }
          />
        )}
        <ul className="chat-members">
          {current.map((p) => (
            <li key={p.userId}>
              <span className="chat-avatar" aria-hidden="true">
                {initials(p.name)}
              </span>
              <span className="chat-member-name">
                {p.name}
                {p.userId === session.user.id ? " (you)" : ""}
              </span>
              {p.manager && <span className="chip">Manager</span>}
              {group.canManage && p.userId !== session.user.id && (
                <span className="chat-inline-actions">
                  {!p.manager && (
                    <button
                      type="button"
                      className="button-ghost"
                      onClick={() =>
                        act.mutate(() =>
                          chatApi.makeManager(group.id, p.userId),
                        )
                      }
                    >
                      Make manager
                    </button>
                  )}
                  <button
                    type="button"
                    className="button-ghost"
                    onClick={() =>
                      act.mutate(() => chatApi.removeMember(group.id, p.userId))
                    }
                  >
                    Remove
                  </button>
                </span>
              )}
            </li>
          ))}
        </ul>
        {former.length > 0 && (
          <>
            <h4 className="chat-subhead">Former members</h4>
            <ul className="chat-members is-former">
              {former.map((p) => (
                <li key={p.userId}>
                  <span className="chat-avatar" aria-hidden="true">
                    {initials(p.name)}
                  </span>
                  <span className="chat-member-name">{p.name}</span>
                  <span className="text-subtle">
                    left {formatDate(p.leftAt!)}
                  </span>
                </li>
              ))}
            </ul>
          </>
        )}
      </section>

      <section aria-labelledby="group-history-title">
        <h3 id="group-history-title">History</h3>
        <ol className="chat-history">
          {group.history.map((h, i) => (
            <li key={i}>
              <span>{historyText(h)}</span>{" "}
              <time className="text-subtle">{formatDate(h.at)}</time>
            </li>
          ))}
        </ol>
      </section>

      {act.isError && (
        <p className="form-error" role="alert">
          {act.error instanceof ApiError
            ? act.error.problem.detail
            : "That did not work."}
        </p>
      )}
      {me && (
        <p>
          <button
            type="button"
            className="button-ghost chat-leave"
            onClick={() => {
              if (
                window.confirm(
                  `Leave ${group.name}? You will keep what was said while you were in it.`,
                )
              ) {
                act.mutate(() =>
                  chatApi.removeMember(group.id, session.user.id),
                );
              }
            }}
          >
            Leave group
          </button>
        </p>
      )}
    </Dialog>
  );
}
