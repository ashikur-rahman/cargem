import { useMutation, useQueryClient } from "@tanstack/react-query";
import { type FormEvent, useEffect, useId, useRef, useState } from "react";
import Icon from "@/components/ui/Icon";
import { crmApi } from "@/features/crm/api";
import {
  needsReason,
  temperatureOf,
  TEMPERATURES,
  temperatureWhy,
} from "@/features/crm/temperature";
import type { LeadCard, Temperature } from "@/features/crm/types";
import { useCan, P } from "@/lib/permissions";
import "@/styles/temperature.css";

const WIDTH = 248;
const HEIGHT = 190;
/** Long enough for the pointer to cross from the mark to its panel. */
const LEAVE_MS = 200;

/**
 * Three light bars, hot (red), warm (yellow) and cold (blue), of which the lead's own is longer and
 * stronger, so its place and length say it as well as its colour (ADR-149, user 29 Dec 11:59). Hovering, focusing or tapping it opens a
 * small panel with the state, why, and buttons to change it; moving the pointer away or Escape closes
 * it. `labelled` shows the word with a coloured dot instead, as a pill at the top of the lead's page.
 */
export default function TemperatureMark({
  lead,
  labelled = false,
}: {
  lead: Pick<LeadCard, "publicId" | "temperature" | "temperatureInfo"> & {
    customerName?: string | undefined;
  };
  labelled?: boolean;
}) {
  const canMark = useCan(P.crmMoveLead);
  const queryClient = useQueryClient();
  const panelId = useId();
  const box = useRef<HTMLSpanElement>(null);
  const button = useRef<HTMLButtonElement>(null);
  const leaving = useRef<number | undefined>(undefined);
  const [at, setAt] = useState<{ left: number; top: number } | null>(null);
  // Opened by a click: stays until closed, so a touch screen and the keyboard can use it.
  const [pinned, setPinned] = useState(false);
  const [asking, setAsking] = useState<Temperature | null>(null);
  const [reason, setReason] = useState("");
  const mark = useMutation({
    mutationFn: (body: { temperature?: Temperature; reason?: string }) =>
      crmApi.markTemperature(lead.publicId, body),
    onSuccess: () => {
      close();
      void queryClient.invalidateQueries({ queryKey: ["crm"] });
    },
  });
  const open = at !== null;

  function show() {
    window.clearTimeout(leaving.current);
    const r = button.current?.getBoundingClientRect();
    if (!r || open) return;
    // Fixed to the window, so no scrolling column cuts it off; above the mark when there is no room.
    setAt({
      left: Math.max(8, Math.min(r.left, window.innerWidth - WIDTH - 8)),
      top:
        r.bottom + HEIGHT > window.innerHeight
          ? Math.max(8, r.top - HEIGHT - 4)
          : r.bottom + 4,
    });
  }
  function close() {
    window.clearTimeout(leaving.current);
    setAt(null);
    setPinned(false);
    setAsking(null);
    setReason("");
    mark.reset();
  }

  useEffect(() => () => window.clearTimeout(leaving.current), []);
  useEffect(() => {
    if (!open) return;
    const onDown = (e: MouseEvent) => {
      if (!box.current?.contains(e.target as Node)) close();
    };
    const onKey = (e: KeyboardEvent) => {
      if (e.key !== "Escape") return;
      if (box.current?.contains(document.activeElement)) button.current?.focus();
      close();
    };
    // The panel does not follow the page, so scrolling closes it. A long reason scrolls inside its
    // own box, which is not the page moving.
    const onScroll = (e: Event) => {
      if (!box.current?.contains(e.target as Node)) close();
    };
    document.addEventListener("mousedown", onDown);
    document.addEventListener("keydown", onKey);
    window.addEventListener("scroll", onScroll, true);
    return () => {
      document.removeEventListener("mousedown", onDown);
      document.removeEventListener("keydown", onKey);
      window.removeEventListener("scroll", onScroll, true);
    };
    // close only sets state and is safe from any render.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [open]);

  if (!lead.temperature || !lead.temperatureInfo) return null;
  const now = temperatureOf(lead.temperature);
  const info = lead.temperatureInfo;

  function choose(to: Temperature) {
    if (needsReason(now.code, to)) {
      setPinned(true);
      setAsking(to);
    } else mark.mutate({ temperature: to });
  }
  function onReason(e: FormEvent) {
    e.preventDefault();
    if (asking && reason.trim())
      mark.mutate({ temperature: asking, reason: reason.trim() });
  }

  return (
    <span
      ref={box}
      className="temp"
      onPointerEnter={(e) => {
        if (e.pointerType === "mouse") show();
      }}
      onPointerLeave={(e) => {
        if (e.pointerType !== "mouse" || pinned) return;
        leaving.current = window.setTimeout(close, LEAVE_MS);
      }}
    >
      <button
        ref={button}
        type="button"
        className={labelled ? "pill" : "temp-bars"}
        draggable={false}
        aria-expanded={open}
        aria-controls={open ? panelId : undefined}
        aria-label={`${now.label}${info.marked ? ", marked by hand" : ""}${lead.customerName ? `: ${lead.customerName}` : ""}`}
        onClick={() => {
          if (pinned) close();
          else {
            show();
            setPinned(true);
          }
        }}
      >
        {labelled ? (
          <>
            <span className={`temp-dot is-${now.code.toLowerCase()}`} />
            <span>{now.label}</span>
            <Icon name="chevron-down" size={14} className="pill-chevron" />
          </>
        ) : (
          TEMPERATURES.map((t) => (
            <span
              key={t.code}
              className={`temp-bar is-${t.code.toLowerCase()}${t.code === now.code ? " is-now" : ""}`}
            />
          ))
        )}
      </button>
      {at && (
        <span
          id={panelId}
          className="temp-panel"
          role="group"
          aria-label="Hot, warm or cold"
          style={{ left: at.left, top: at.top, width: WIDTH }}
        >
          <strong>{now.label} lead</strong>
          {temperatureWhy(info).map((line) => (
            <span key={line} className="temp-why">
              {line}
            </span>
          ))}
          {canMark && !asking && (
            <>
              <span className="temp-choices">
                {TEMPERATURES.map((t) => (
                  <button
                    key={t.code}
                    type="button"
                    className={`temp-choice is-${t.code.toLowerCase()}`}
                    aria-pressed={t.code === now.code}
                    disabled={mark.isPending}
                    onClick={() => choose(t.code)}
                  >
                    <Icon name={t.icon} size={14} /> {t.label}
                  </button>
                ))}
              </span>
              {info.marked && (
                <button
                  type="button"
                  className="temp-auto"
                  disabled={mark.isPending}
                  onClick={() => mark.mutate({})}
                >
                  Back to automatic
                </button>
              )}
            </>
          )}
          {asking && (
            <form className="temp-reason" onSubmit={onReason}>
              <label htmlFor={`${panelId}-why`}>
                Why is this hot lead cold?
              </label>
              <input
                id={`${panelId}-why`}
                ref={(el) => el?.focus()}
                maxLength={500}
                value={reason}
                onChange={(e) => setReason(e.target.value)}
              />
              <button
                type="submit"
                className="button-secondary"
                disabled={!reason.trim() || mark.isPending}
              >
                Mark cold
              </button>
            </form>
          )}
          {mark.isError && (
            <span className="form-error" role="alert">
              {mark.error instanceof Error ? mark.error.message : "Not saved."}
            </span>
          )}
        </span>
      )}
    </span>
  );
}
