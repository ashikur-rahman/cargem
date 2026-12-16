import { type FormEvent, useState } from "react";
import { londonToday, type Member } from "@/features/crm/teams";

/**
 * Book leave: one day or a date range (ADR-110). With {@code people} it asks whose leave it is (the
 * Staff leave page); without, it is the signed-in person's own (My profile).
 */
export default function LeaveForm({
  people,
  pending,
  error,
  onSubmit,
  idPrefix,
}: {
  people?: Member[];
  pending: boolean;
  error: string | null;
  onSubmit: (v: { userId?: number; startDate: string; endDate: string }) => void;
  idPrefix: string;
}) {
  const [range, setRange] = useState(false);
  const [userId, setUserId] = useState("");
  const [start, setStart] = useState(londonToday());
  const [end, setEnd] = useState(londonToday());
  const [problem, setProblem] = useState<string | null>(null);

  function submit(e: FormEvent) {
    e.preventDefault();
    const last = range ? end : start;
    if (people && !userId) return setProblem("Choose the sales executive.");
    if (!start || !last) return setProblem("Choose the dates.");
    if (last < start) return setProblem("The last day cannot be before the first.");
    setProblem(null);
    onSubmit({ ...(people ? { userId: Number(userId) } : {}), startDate: start, endDate: last });
  }

  return (
    <form onSubmit={submit} noValidate className="leave-form">
      {people && (
        <div className="field">
          <label htmlFor={`${idPrefix}-person`}>Sales executive</label>
          <select id={`${idPrefix}-person`} value={userId} onChange={(e) => setUserId(e.target.value)}>
            <option value="">Choose…</option>
            {people.map((p) => (
              <option key={p.userId} value={p.userId}>
                {p.name}
              </option>
            ))}
          </select>
        </div>
      )}
      <fieldset className="field leave-kind">
        <legend>Leave</legend>
        <label>
          <input type="radio" name={`${idPrefix}-kind`} checked={!range} onChange={() => setRange(false)} /> Single day
        </label>
        <label>
          <input type="radio" name={`${idPrefix}-kind`} checked={range} onChange={() => setRange(true)} /> Date range
        </label>
      </fieldset>
      <div className="field">
        <label htmlFor={`${idPrefix}-start`}>{range ? "First day" : "Day"}</label>
        <input
          id={`${idPrefix}-start`}
          type="date"
          value={start}
          onChange={(e) => {
            setStart(e.target.value);
            if (end < e.target.value) setEnd(e.target.value);
          }}
        />
      </div>
      {range && (
        <div className="field">
          <label htmlFor={`${idPrefix}-end`}>Last day</label>
          <input id={`${idPrefix}-end`} type="date" min={start} value={end} onChange={(e) => setEnd(e.target.value)} />
        </div>
      )}
      <div className="leave-submit">
        <button type="submit" className="button-primary" disabled={pending}>
          {pending ? "Saving…" : "Add leave"}
        </button>
      </div>
      {(problem || error) && (
        <p className="form-error leave-error" role="alert">
          {problem ?? error}
        </p>
      )}
    </form>
  );
}
