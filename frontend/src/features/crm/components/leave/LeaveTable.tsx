import { type Leave, leaveDays, leaveText } from "@/features/crm/teams";

/** Booked leave with a Cancel button each (ADR-110). */
export default function LeaveTable({
  rows,
  showName,
  onCancel,
  cancelling,
}: {
  rows: Leave[];
  showName: boolean;
  onCancel: (l: Leave) => void;
  cancelling: boolean;
}) {
  return (
    <div className="table-wrap">
      <table className="data-table">
        <thead>
          <tr>
            {showName && <th scope="col">Name</th>}
            <th scope="col">Dates</th>
            <th scope="col">Days</th>
            <th scope="col">Now</th>
            <th scope="col">
              <span className="sr-only">Cancel</span>
            </th>
          </tr>
        </thead>
        <tbody>
          {rows.map((l) => (
            <tr key={l.id}>
              {showName && <td>{l.name}</td>}
              <td>{leaveText(l.startDate, l.endDate)}</td>
              <td>{leaveDays(l.startDate, l.endDate)}</td>
              <td>{l.current ? <span className="badge badge-warning">On leave</span> : ""}</td>
              <td>
                <button
                  type="button"
                  className="button-ghost"
                  disabled={cancelling}
                  onClick={() => {
                    if (window.confirm(`Cancel this leave (${leaveText(l.startDate, l.endDate)})?`)) onCancel(l);
                  }}
                >
                  Cancel leave
                </button>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
