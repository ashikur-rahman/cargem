import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { renderToStaticMarkup } from "react-dom/server";
import { describe, expect, it } from "vitest";
import ScheduleDialog from "./ScheduleDialog";

/** The Vehicle field for a lead with these cars, the first one primary. */
function vehicleField(registrations: string[]) {
  const html = renderToStaticMarkup(
    <QueryClientProvider client={new QueryClient()}>
      <ScheduleDialog
        open
        onClose={() => undefined}
        initialKind="TEST_DRIVE"
        target={{ leadPublicId: "l-1", name: "Sam Fixture", vehicleRegistration: registrations[0], registrations }}
      />
    </QueryClientProvider>,
  );
  return html.match(/<(select|input)[^>]*id="sch-vehicle".*?(<\/select>|\/>)/)?.[0] ?? "";
}

describe("the car in the Schedule pop-up", () => {
  it("is a list of every car on the lead, the primary one chosen", () => {
    const field = vehicleField(["AB12CDE", "XY34 ZZZ"]);
    expect(field).toMatch(/^<select/);
    expect(field).toContain('<option value="AB12CDE" selected="">AB12CDE</option>');
    expect(field).toContain('<option value="XY34ZZZ">XY34 ZZZ</option>');
    expect(field).toContain("Another registration…");
  });

  it("stays a text box, filled in, when the lead has one car", () => {
    const field = vehicleField(["AB12CDE"]);
    expect(field).toMatch(/^<input/);
    expect(field).toContain('value="AB12CDE"');
  });
});
