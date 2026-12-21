/**
 * The "Received" date filter shared by the leads list and the board (client 17 and 21 Dec): a quick
 * choice, one date, or a range. The values live in the URL as `received`, `from` and `to`; the
 * page turns them into a range with {@link receivedRange} and counts each choice with `countFor`.
 */
export default function ReceivedFilter({
  idPrefix,
  received,
  fromDay,
  toDay,
  countFor,
  onChange,
}: {
  idPrefix: string;
  received: string;
  fromDay: string;
  toDay: string;
  countFor: (choice: string) => number;
  onChange: (key: "received" | "from" | "to", value: string) => void;
}) {
  return (
    <>
      <div className="field toolbar-field">
        <label htmlFor={`${idPrefix}-received`}>Received</label>
        <select
          id={`${idPrefix}-received`}
          value={received}
          onChange={(e) => onChange("received", e.target.value)}
        >
          <option value="">Any time ({countFor("")})</option>
          <option value="today">Today ({countFor("today")})</option>
          <option value="yesterday">Yesterday ({countFor("yesterday")})</option>
          <option value="7d">Last 7 days ({countFor("7d")})</option>
          <option value="month">This month ({countFor("month")})</option>
          <option value="day">On a date…</option>
          <option value="range">Between dates…</option>
        </select>
      </div>
      {received === "day" && (
        <div className="field toolbar-field">
          <label htmlFor={`${idPrefix}-on`}>Date</label>
          <input
            id={`${idPrefix}-on`}
            type="date"
            value={fromDay}
            onChange={(e) => onChange("from", e.target.value)}
          />
        </div>
      )}
      {received === "range" && (
        <>
          <div className="field toolbar-field">
            <label htmlFor={`${idPrefix}-from`}>From</label>
            <input
              id={`${idPrefix}-from`}
              type="date"
              value={fromDay}
              max={toDay || undefined}
              onChange={(e) => onChange("from", e.target.value)}
            />
          </div>
          <div className="field toolbar-field">
            <label htmlFor={`${idPrefix}-to`}>To</label>
            <input
              id={`${idPrefix}-to`}
              type="date"
              value={toDay}
              min={fromDay || undefined}
              onChange={(e) => onChange("to", e.target.value)}
            />
          </div>
        </>
      )}
    </>
  );
}
