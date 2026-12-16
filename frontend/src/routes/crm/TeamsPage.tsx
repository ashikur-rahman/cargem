import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { type FormEvent, useState } from "react";
import { EmptyState, ErrorState, TableSkeleton } from "@/components/feedback/States";
import { type Team, type Teams, teamsApi } from "@/features/crm/teams";
import { ApiError } from "@/lib/api-client";

const KEY = ["crm", "teams"];

/**
 * Sales teams (EP-TEAM-001…005, ADR-110): System Admin, Sales Manager and Sales Controller create
 * teams and put sales executives in them, one team each. Sales performance reads by team.
 */
export default function TeamsPage() {
  const queryClient = useQueryClient();
  const teams = useQuery({ queryKey: KEY, queryFn: () => teamsApi.list() });
  const [name, setName] = useState("");
  const done = (data: Teams) => {
    queryClient.setQueryData(KEY, data);
    void queryClient.invalidateQueries({ queryKey: ["crm", "reports"] });
  };
  const create = useMutation({
    mutationFn: () => teamsApi.create(name.trim()),
    onSuccess: (data) => {
      done(data);
      setName("");
    },
  });

  function onCreate(e: FormEvent) {
    e.preventDefault();
    if (name.trim()) create.mutate();
  }

  const data = teams.data;
  const unassigned = data?.executives.filter((e) => e.teamId === undefined || e.teamId === null) ?? [];

  return (
    <main className="page">
      <header className="page-header">
        <div>
          <h1>Teams</h1>
          <p className="page-subtitle">
            Put sales executives in teams to read Sales performance by team. Each person is in one team; adding them to
            another moves them.
          </p>
        </div>
      </header>

      <section className="card" aria-labelledby="team-new-title">
        <h2 id="team-new-title">New team</h2>
        <form className="inline-form" onSubmit={onCreate} noValidate>
          <div className="field">
            <label htmlFor="team-name">Team name</label>
            <input id="team-name" value={name} maxLength={120} onChange={(e) => setName(e.target.value)} />
          </div>
          <button type="submit" className="button-primary" disabled={create.isPending || !name.trim()}>
            {create.isPending ? "Creating…" : "Create team"}
          </button>
        </form>
        {create.isError && (
          <p className="form-error" role="alert">
            {create.error instanceof Error ? create.error.message : "Could not create the team."}
          </p>
        )}
      </section>

      {teams.isLoading ? (
        <TableSkeleton rows={3} columns={2} />
      ) : teams.isError || !data ? (
        <ErrorState
          message="Could not load the teams."
          requestId={teams.error instanceof ApiError ? teams.error.problem.requestId : undefined}
          onRetry={() => void teams.refetch()}
        />
      ) : data.teams.length === 0 ? (
        <EmptyState title="No teams yet" description="Create the first team above." />
      ) : (
        <div className="team-grid">
          {data.teams.map((t) => (
            <TeamCard key={t.id} team={t} data={data} onDone={done} />
          ))}
        </div>
      )}

      {data && unassigned.length > 0 && (
        <section className="card" aria-labelledby="team-none-title">
          <h2 id="team-none-title">Not in a team</h2>
          <p className="text-muted">{unassigned.map((e) => e.name).join(", ")}</p>
        </section>
      )}
    </main>
  );
}

function TeamCard({ team, data, onDone }: { team: Team; data: Teams; onDone: (d: Teams) => void }) {
  const [renaming, setRenaming] = useState(false);
  const [name, setName] = useState(team.name);
  const [pick, setPick] = useState("");
  const teamName = (id?: number) => data.teams.find((t) => t.id === id)?.name;
  const change = useMutation({
    mutationFn: (body: { name?: string; active?: boolean }) => teamsApi.update(team.id, { ...body, version: team.version }),
    onSuccess: (d) => {
      onDone(d);
      setRenaming(false);
    },
  });
  const add = useMutation({
    mutationFn: (userId: number) => teamsApi.addMember(team.id, userId),
    onSuccess: (d) => {
      onDone(d);
      setPick("");
    },
  });
  const remove = useMutation({ mutationFn: (userId: number) => teamsApi.removeMember(team.id, userId), onSuccess: onDone });
  const error = change.error ?? add.error ?? remove.error;
  const candidates = data.executives.filter((e) => e.teamId !== team.id);

  return (
    <section className={`card team-card${team.active ? "" : " is-off"}`} aria-labelledby={`team-${team.id}`}>
      <div className="card-title-row">
        {renaming ? (
          <form
            className="inline-form"
            onSubmit={(e) => {
              e.preventDefault();
              if (name.trim()) change.mutate({ name: name.trim() });
            }}
          >
            <label className="sr-only" htmlFor={`team-rename-${team.id}`}>
              Team name
            </label>
            <input id={`team-rename-${team.id}`} value={name} maxLength={120} onChange={(e) => setName(e.target.value)} />
            <button type="submit" className="button-primary" disabled={change.isPending}>
              Save
            </button>
            <button type="button" className="button-secondary" onClick={() => setRenaming(false)}>
              Cancel
            </button>
          </form>
        ) : (
          <h2 id={`team-${team.id}`}>
            {team.name} {!team.active && <span className="badge badge-muted">Switched off</span>}
          </h2>
        )}
        {!renaming && (
          <span className="team-card-actions">
            <button type="button" className="button-ghost" onClick={() => setRenaming(true)}>
              Rename
            </button>
            <button type="button" className="button-ghost" onClick={() => change.mutate({ active: !team.active })}>
              {team.active ? "Switch off" : "Switch on"}
            </button>
          </span>
        )}
      </div>
      {team.members.length === 0 ? (
        <p className="text-subtle">No members yet.</p>
      ) : (
        <ul className="team-members">
          {team.members.map((m) => (
            <li key={m.userId}>
              <span>{m.name}</span>
              <button
                type="button"
                className="button-ghost"
                aria-label={`Take ${m.name} out of ${team.name}`}
                disabled={remove.isPending}
                onClick={() => remove.mutate(m.userId)}
              >
                Remove
              </button>
            </li>
          ))}
        </ul>
      )}
      {team.active && candidates.length > 0 && (
        <div className="inline-form">
          <div className="field">
            <label htmlFor={`team-add-${team.id}`}>Add a sales executive</label>
            <select id={`team-add-${team.id}`} value={pick} onChange={(e) => setPick(e.target.value)}>
              <option value="">Choose…</option>
              {candidates.map((e) => (
                <option key={e.userId} value={e.userId}>
                  {e.name}
                  {e.teamId ? ` (now in ${teamName(e.teamId) ?? "another team"})` : ""}
                </option>
              ))}
            </select>
          </div>
          <button
            type="button"
            className="button-primary"
            disabled={!pick || add.isPending}
            onClick={() => add.mutate(Number(pick))}
          >
            Add
          </button>
        </div>
      )}
      {error && (
        <p className="form-error" role="alert">
          {error instanceof Error ? error.message : "That did not work."}
        </p>
      )}
    </section>
  );
}
