import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { type FormEvent, useEffect, useMemo, useState } from "react";
import Dialog from "@/components/ui/Dialog";
import Icon, { type IconName } from "@/components/ui/Icon";
import { activitiesApi, type DiaryCustomer } from "@/features/crm/activities";
import { matchName, useCustomerFill } from "@/features/crm/customerFill";
import CustomerMatchNotice from "./CustomerMatchNotice";
import { api } from "@/lib/api-client";
import { formatTime } from "@/lib/format";
import { useCan, P } from "@/lib/permissions";

/** The Schedule tabs (ADR-137, user 21 Dec 16:25). Each type asks for different things. */
type Kind = "MEETING" | "TEST_DRIVE" | "CALL" | "HANDOVER" | "TASK" | "NOTE";

type KindConfig = {
  label: string;
  icon: IconName;
  /** The title field's label, or none when the type names the booking itself. */
  title?: string;
  titleRequired?: boolean;
  titlePlaceholder?: string;
  /** Bookings that last a while have an end time; calls and tasks are a moment. */
  hasEnd: boolean;
  /** Minutes from start to the suggested end. */
  length?: number;
  vehicle: "required" | "optional" | "none";
  hint?: string;
  submit: string;
};

const KINDS: Record<Kind, KindConfig> = {
  MEETING: {
    label: "Meeting",
    icon: "users",
    title: "Event title",
    titlePlaceholder: "Enter event title",
    hasEnd: true,
    length: 60,
    vehicle: "optional",
    submit: "Create event",
  },
  TEST_DRIVE: {
    label: "Test drive",
    icon: "car",
    hasEnd: true,
    length: 30,
    vehicle: "required",
    hint: "Ask the customer to bring their driving licence.",
    submit: "Book test drive",
  },
  CALL: {
    label: "Follow-up call",
    icon: "phone",
    title: "What is the call about?",
    titlePlaceholder: "e.g. Call back about finance",
    hasEnd: false,
    vehicle: "none",
    submit: "Schedule call",
  },
  HANDOVER: {
    label: "Vehicle handover",
    icon: "key-round",
    hasEnd: true,
    length: 60,
    vehicle: "required",
    submit: "Book handover",
  },
  TASK: {
    label: "Task",
    icon: "calendar-check",
    title: "Task title",
    titleRequired: true,
    titlePlaceholder: "Enter task title",
    hasEnd: false,
    vehicle: "none",
    submit: "Create task",
  },
  // A note is a task in the diary (user 2026-12-21 16:55, ADR-138): written, dated, and seen by everyone.
  NOTE: {
    label: "Note",
    icon: "file-text",
    title: "Note title",
    titleRequired: false,
    titlePlaceholder: "Note",
    hasEnd: false,
    vehicle: "none",
    submit: "Save note",
  },
};

const ORDER: Kind[] = [
  "MEETING",
  "TEST_DRIVE",
  "CALL",
  "HANDOVER",
  "TASK",
  "NOTE",
];

const REMINDERS = [0, 5, 10, 15, 30, 60, 120, 1440];

function reminderText(minutes: number) {
  if (minutes === 0) return "At the time";
  if (minutes < 60) return `${minutes} minutes before`;
  if (minutes < 1440)
    return `${minutes / 60} hour${minutes === 60 ? "" : "s"} before`;
  return "1 day before";
}

/** Quarter-hour slots through the working day. */
const SLOTS: string[] = (() => {
  const out: string[] = [];
  for (let h = 7; h <= 21; h++) {
    for (const m of [0, 15, 30, 45]) {
      if (h === 21 && m > 0) break;
      out.push(`${String(h).padStart(2, "0")}:${String(m).padStart(2, "0")}`);
    }
  }
  return out;
})();

function addMinutes(time: string, minutes: number): string {
  const [h = 0, m = 0] = time.split(":").map(Number);
  const total = Math.min(h * 60 + m + minutes, 23 * 60 + 45);
  return `${String(Math.floor(total / 60)).padStart(2, "0")}:${String(total % 60).padStart(2, "0")}`;
}

function today(): string {
  const d = new Date();
  const pad = (n: number) => String(n).padStart(2, "0");
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
}

/** A date and a time on the staff member's clock (London) as an instant. */
function toIso(date: string, time: string): string {
  return new Date(`${date}T${time}`).toISOString();
}

export type ScheduleTarget = {
  /** The lead the booking is for; absent when booking on a customer. */
  leadPublicId?: string | undefined;
  customerPublicId?: string | undefined;
  name: string;
  /** The primary registration, filled in for the vehicle. */
  vehicleRegistration?: string | undefined;
  /** Every registration on the lead, offered for the vehicle. */
  registrations?: string[] | undefined;
};

/**
 * Schedule (ADR-137): one dialog with a tab per kind of booking — meeting, test drive, follow-up
 * call, vehicle handover, task — plus a note on the lead. Each tab asks for what that kind needs;
 * the customer and their primary car are filled in. Without a target (the diary), the customer is
 * found by name, phone or registration first.
 */
export default function ScheduleDialog({
  open,
  onClose,
  target,
  initialKind = "MEETING",
  initialDate,
}: {
  open: boolean;
  onClose: () => void;
  target?: ScheduleTarget | undefined;
  initialKind?: Kind;
  initialDate?: string | undefined;
}) {
  const queryClient = useQueryClient();
  const options = useQuery({
    queryKey: ["crm", "activity-options"],
    queryFn: () => activitiesApi.options(),
    enabled: open,
  });
  const [kind, setKind] = useState<Kind>(initialKind);
  const [picked, setPicked] = useState<ScheduleTarget | undefined>(target);
  const [title, setTitle] = useState("");
  const [date, setDate] = useState(initialDate ?? today());
  const [start, setStart] = useState("");
  const [end, setEnd] = useState("");
  const [description, setDescription] = useState("");
  const [vehicle, setVehicle] = useState(target?.vehicleRegistration ?? "");
  const [responsible, setResponsible] = useState("");
  const [reminder, setReminder] = useState("");
  const [error, setError] = useState<string | null>(null);

  // Opening again starts clean, on the target given.
  useEffect(() => {
    if (!open) return;
    setKind(initialKind);
    setPicked(target);
    setTitle("");
    setDate(initialDate ?? today());
    setStart("");
    setEnd("");
    setDescription("");
    setVehicle(target?.vehicleRegistration ?? "");
    setResponsible("");
    setReminder("");
    setError(null);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [open]);

  const config = KINDS[kind];
  const who = picked;
  const responsibleChoices = options.data?.responsible ?? [];
  const onPremises = (
    options.data?.onPremisesTypes ?? ["MEETING", "TEST_DRIVE", "HANDOVER"]
  ).includes(kind);
  const vrm = vehicle.replace(/\s+/g, "").toUpperCase();

  const startIso = date && start ? toIso(date, start) : undefined;
  const endIso = config.hasEnd && date && end ? toIso(date, end) : undefined;

  // ADR-137: the same car booked at the same time is a warning, not a refusal.
  const clashes = useQuery({
    queryKey: ["crm", "vehicle-clashes", vrm, startIso, endIso],
    queryFn: () => activitiesApi.clashes(vrm, startIso!, endIso),
    enabled:
      open &&
      onPremises &&
      config.vehicle !== "none" &&
      vrm.length >= 2 &&
      Boolean(startIso),
  });

  function chooseStart(value: string) {
    setStart(value);
    if (config.hasEnd && value && (!end || end <= value)) {
      setEnd(addMinutes(value, config.length ?? 60));
    }
  }

  function chooseKind(next: Kind) {
    setKind(next);
    setError(null);
    if (KINDS[next].hasEnd && start && (!end || end <= start)) {
      setEnd(addMinutes(start, KINDS[next].length ?? 60));
    }
  }

  const done = () => {
    void queryClient.invalidateQueries({ queryKey: ["crm"] });
    onClose();
  };

  const save = useMutation({
    mutationFn: async () => {
      return activitiesApi.schedule({
        ...(who?.leadPublicId
          ? { leadPublicId: who.leadPublicId }
          : { customerPublicId: who!.customerPublicId! }),
        typeCode: kind === "NOTE" ? "TASK" : kind,
        ...(title.trim()
          ? { subject: title.trim() }
          : kind === "NOTE"
            ? { subject: "Note" }
            : {}),
        dueAt: startIso!,
        ...(endIso ? { endsAt: endIso } : {}),
        ...(description.trim() ? { description: description.trim() } : {}),
        ...(config.vehicle !== "none" && vrm
          ? { vehicleRegistration: vrm }
          : {}),
        ...(reminder ? { reminderMinutes: Number(reminder) } : {}),
        ...(responsible ? { responsibleUserId: Number(responsible) } : {}),
      });
    },
    onSuccess: done,
    onError: (e) => setError(e instanceof Error ? e.message : "Not saved."),
  });

  function problem(): string | null {
    if (!who) return "Choose the customer.";
    if (config.titleRequired && !title.trim())
      return `Enter the ${config.title?.toLowerCase()}.`;
    if (!date) return "Choose the date.";
    if (!start) return "Choose the start time.";
    if (config.hasEnd && !end) return "Choose the end time.";
    if (config.hasEnd && end <= start)
      return "The end must be after the start.";
    if (config.vehicle === "required" && !vrm)
      return "Enter the vehicle registration.";
    if (kind === "NOTE" && !description.trim()) return "Write the note.";
    return null;
  }

  function onSubmit(e: FormEvent) {
    e.preventDefault();
    const p = problem();
    if (p) {
      setError(p);
      return;
    }
    setError(null);
    save.mutate();
  }

  const formId = "schedule-form";
  const kinds = ORDER;

  return (
    <Dialog
      open={open}
      title={
        kind === "TASK"
          ? "Create task"
          : kind === "NOTE"
            ? "Add note"
            : "Schedule"
      }
      onClose={onClose}
      footer={
        <div className="dialog-actions">
          <button type="button" className="button-secondary" onClick={onClose}>
            Cancel
          </button>
          <button
            type="submit"
            form={formId}
            className="button-primary"
            disabled={save.isPending}
          >
            {save.isPending ? "Saving…" : config.submit}
          </button>
        </div>
      }
    >
      <form
        id={formId}
        className="schedule-form"
        onSubmit={onSubmit}
        noValidate
      >
        <fieldset className="schedule-kinds">
          <legend className="visually-hidden">Type</legend>
          {kinds.map((k) => (
            <label
              key={k}
              className={
                k === kind ? "schedule-kind is-selected" : "schedule-kind"
              }
            >
              <input
                type="radio"
                name="schedule-kind"
                value={k}
                checked={k === kind}
                onChange={() => chooseKind(k)}
              />
              <Icon name={KINDS[k].icon} size={16} />
              <span>{KINDS[k].label}</span>
            </label>
          ))}
        </fieldset>

        {!target && (
          <CustomerPicker
            value={picked}
            onChange={(c) => {
              setPicked(c);
              setVehicle(c?.vehicleRegistration ?? "");
            }}
          />
        )}

        <>
          {config.title && (
            <div className="field">
              <label htmlFor="sch-title">
                {config.title}
                {config.titleRequired ? " *" : ""}
              </label>
              <input
                id="sch-title"
                value={title}
                maxLength={200}
                placeholder={config.titlePlaceholder}
                onChange={(e) => setTitle(e.target.value)}
              />
            </div>
          )}

          <div
            className={
              config.hasEnd
                ? "schedule-when"
                : "schedule-when schedule-when-two"
            }
          >
            <div className="field">
              <label htmlFor="sch-date">Date *</label>
              <input
                id="sch-date"
                type="date"
                value={date}
                onChange={(e) => setDate(e.target.value)}
              />
            </div>
            <div className="field">
              <label htmlFor="sch-start">
                {config.hasEnd ? "Time start *" : "Time *"}
              </label>
              <select
                id="sch-start"
                value={start}
                onChange={(e) => chooseStart(e.target.value)}
              >
                <option value="">
                  {config.hasEnd ? "Select start time" : "Select time"}
                </option>
                {SLOTS.map((s) => (
                  <option key={s} value={s}>
                    {s}
                  </option>
                ))}
              </select>
            </div>
            {config.hasEnd && (
              <div className="field">
                <label htmlFor="sch-end">Time end *</label>
                <select
                  id="sch-end"
                  value={end}
                  onChange={(e) => setEnd(e.target.value)}
                >
                  <option value="">Select end time</option>
                  {SLOTS.filter((s) => !start || s > start).map((s) => (
                    <option key={s} value={s}>
                      {s}
                    </option>
                  ))}
                </select>
              </div>
            )}
          </div>

          <div className="field">
            <label htmlFor="sch-description">
              {kind === "NOTE" ? "Note *" : "Description"}
            </label>
            <textarea
              id="sch-description"
              rows={3}
              maxLength={2000}
              value={description}
              placeholder={
                kind === "NOTE"
                  ? "Write the note"
                  : kind === "TASK"
                    ? "Add task description"
                    : "Add event description"
              }
              onChange={(e) => setDescription(e.target.value)}
            />
            {config.hint && <p className="field-hint">{config.hint}</p>}
          </div>

          {target && (
            <div className="field">
              <span className="field-label">
                {target.leadPublicId ? "Lead" : "Customer"}
              </span>
              <p className="schedule-chip">
                <Icon name="user" /> {target.name}
              </p>
            </div>
          )}

          {config.vehicle !== "none" && (
            <div className="field">
              <label htmlFor="sch-vehicle">
                Vehicle {config.vehicle === "required" ? "*" : "(optional)"}
              </label>
              <input
                id="sch-vehicle"
                value={vehicle}
                maxLength={12}
                list="sch-vehicles"
                placeholder="Registration"
                autoComplete="off"
                onChange={(e) => setVehicle(e.target.value)}
              />
              {(who?.registrations?.length ?? 0) > 0 && (
                <datalist id="sch-vehicles">
                  {who!.registrations!.map((r) => (
                    <option key={r} value={r} />
                  ))}
                </datalist>
              )}
              {(clashes.data?.length ?? 0) > 0 && (
                <div className="notice notice-warning" role="status">
                  {vrm} is already booked then:
                  <ul>
                    {clashes.data!.map((c) => (
                      <li key={c.id}>
                        {c.typeLabel}, {formatTime(c.dueAt)}
                        {c.endsAt ? `–${formatTime(c.endsAt)}` : ""} with{" "}
                        {c.responsibleName}
                      </li>
                    ))}
                  </ul>
                  You can still book it.
                </div>
              )}
            </div>
          )}

          <div className="form-grid">
            {responsibleChoices.length > 0 && (
              <div className="field">
                <label htmlFor="sch-who">With</label>
                <select
                  id="sch-who"
                  value={responsible}
                  onChange={(e) => setResponsible(e.target.value)}
                >
                  <option value="">
                    {who?.leadPublicId
                      ? "Me, or the lead's salesperson"
                      : "Choose a person"}
                  </option>
                  {responsibleChoices.map((p) => (
                    <option key={p.id} value={p.id}>
                      {p.name}
                    </option>
                  ))}
                </select>
              </div>
            )}
            <div className="field">
              <label htmlFor="sch-reminder">Remind</label>
              <select
                id="sch-reminder"
                value={reminder}
                onChange={(e) => setReminder(e.target.value)}
              >
                <option value="">Usual for the type</option>
                {REMINDERS.map((m) => (
                  <option key={m} value={m}>
                    {reminderText(m)}
                  </option>
                ))}
              </select>
            </div>
          </div>
        </>

        {error && (
          <p className="form-error" role="alert">
            {error}
          </p>
        )}
      </form>
    </Dialog>
  );
}

/** Find the customer to book, by name, phone, email or registration (EP-ACT-011). */
function CustomerPicker({
  value,
  onChange,
}: {
  value?: ScheduleTarget | undefined;
  onChange: (c: ScheduleTarget | undefined) => void;
}) {
  const [q, setQ] = useState("");
  const [term, setTerm] = useState("");
  const [adding, setAdding] = useState(false);
  // Reception books for walk-ins (user 2026-12-21 16:55): a new customer is made here, with the same
  // rules as anywhere else (a name and one way to reach them, duplicates refused).
  const canCreate = useCan(P.customersManage);
  useEffect(() => {
    const t = window.setTimeout(() => setTerm(q.trim()), 250);
    return () => window.clearTimeout(t);
  }, [q]);
  const found = useQuery({
    queryKey: ["crm", "diary-customers", term],
    queryFn: () => activitiesApi.findCustomers(term),
    enabled: term.length >= 2 && !value,
  });
  const results: DiaryCustomer[] = useMemo(
    () => found.data ?? [],
    [found.data],
  );

  if (value) {
    return (
      <div className="field">
        <span className="field-label">Customer</span>
        <p className="schedule-chip">
          <Icon name="user" /> {value.name}
          <button
            type="button"
            className="button-ghost"
            onClick={() => onChange(undefined)}
          >
            Change
          </button>
        </p>
      </div>
    );
  }
  return (
    <div className="field">
      {/* New walk-in beside the label, in colour (client 24 Dec, 11:24). */}
      <div className="schedule-customer-label">
        <label htmlFor="sch-customer">Customer *</label>
        {canCreate && !adding && (
          <button
            type="button"
            className="schedule-walkin-button"
            onClick={() => setAdding(true)}
          >
            <Icon name="user-plus" size={14} /> New walk-in customer
          </button>
        )}
      </div>
      <input
        id="sch-customer"
        value={q}
        placeholder="Name, phone, email or registration"
        autoComplete="off"
        onChange={(e) => setQ(e.target.value)}
      />
      {term.length >= 2 && found.isSuccess && results.length === 0 && (
        <p className="field-hint">No customer found.</p>
      )}
      {canCreate && adding && (
        <WalkInForm
          initial={term}
          onCancel={() => setAdding(false)}
          onCreated={(c) => {
            setAdding(false);
            onChange(c);
          }}
        />
      )}
      {results.length > 0 && (
        <ul className="schedule-results" aria-label="Customers found">
          {results.map((c) => (
            <li key={c.publicId}>
              <button
                type="button"
                className="button-ghost"
                onClick={() =>
                  onChange({
                    customerPublicId: c.publicId,
                    name: c.name,
                    vehicleRegistration: c.vehicleRegistration,
                    registrations: c.vehicleRegistration
                      ? [c.vehicleRegistration]
                      : [],
                  })
                }
              >
                <strong>{c.name}</strong>
                <span className="text-muted">
                  {[c.phone, c.email, c.vehicleRegistration]
                    .filter(Boolean)
                    .join(" · ")}
                </span>
              </button>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}

/** A walk-in who is not a customer yet: the least the customer record needs (EP-CUST-001). */
function WalkInForm({
  initial,
  onCancel,
  onCreated,
}: {
  initial: string;
  onCancel: () => void;
  onCreated: (c: ScheduleTarget) => void;
}) {
  // What was searched for fills the matching field: a phone, an email, or a name.
  const looksLikePhone = /^[\d +]+$/.test(initial);
  const words =
    initial.includes("@") || looksLikePhone ? [] : initial.split(/\s+/);
  const [form, setForm] = useState({
    firstName: words[0] ?? "",
    lastName: words.slice(1).join(" "),
    mobile: looksLikePhone ? initial : "",
    email: initial.includes("@") ? initial : "",
  });
  const { firstName, lastName, mobile, email } = form;
  const set = (key: keyof typeof form) => (e: { target: { value: string } }) =>
    setForm({ ...form, [key]: e.target.value });
  // Someone who is already a customer is booked as that customer (client 28 Dec, ADR-142).
  const known = useCustomerFill<keyof typeof form>({
    form,
    setForm,
    keys: { email: "email", mobile: "mobile" },
    values: (c) => ({
      firstName: c.firstName,
      lastName: c.lastName,
      mobile: c.mobile,
      email: c.email,
    }),
  });
  const [error, setError] = useState<string | null>(null);
  const create = useMutation({
    mutationFn: () =>
      api.post<{ publicId: string; firstName?: string; lastName?: string }>(
        "/crm/customers",
        {
          firstName: firstName.trim(),
          lastName: lastName.trim(),
          ...(mobile.trim() ? { mobile: mobile.trim() } : {}),
          ...(email.trim() ? { email: email.trim() } : {}),
        },
      ),
    onSuccess: (c) =>
      onCreated({
        customerPublicId: c.publicId,
        name:
          [c.firstName, c.lastName].filter(Boolean).join(" ") ||
          `${firstName} ${lastName}`.trim(),
        registrations: [],
      }),
    onError: (e) => setError(e instanceof Error ? e.message : "Not saved."),
  });
  function add() {
    if (known.match)
      return onCreated({
        customerPublicId: known.match.publicId,
        name: matchName(known.match),
        registrations: [],
      });
    if (!firstName.trim() && !lastName.trim())
      return setError("Enter the customer's name.");
    if (!mobile.trim() && !email.trim())
      return setError("Enter a mobile or an email.");
    setError(null);
    create.mutate();
  }
  return (
    <fieldset className="schedule-walkin">
      <legend>New walk-in customer</legend>
      <div className="schedule-when schedule-when-two">
        <div className="field">
          <label htmlFor="walkin-first">First name</label>
          <input
            id="walkin-first"
            value={firstName}
            autoComplete="off"
            onChange={set("firstName")}
          />
        </div>
        <div className="field">
          <label htmlFor="walkin-last">Last name</label>
          <input
            id="walkin-last"
            value={lastName}
            autoComplete="off"
            onChange={set("lastName")}
          />
        </div>
      </div>
      <div className="schedule-when schedule-when-two">
        <div className="field">
          <label htmlFor="walkin-mobile">Mobile</label>
          <input
            id="walkin-mobile"
            type="tel"
            value={mobile}
            autoComplete="off"
            onChange={set("mobile")}
          />
        </div>
        <div className="field">
          <label htmlFor="walkin-email">Email</label>
          <input
            id="walkin-email"
            type="email"
            value={email}
            autoComplete="off"
            onChange={set("email")}
          />
        </div>
      </div>
      <CustomerMatchNotice {...known} />
      {error && (
        <p className="form-error" role="alert">
          {error}
        </p>
      )}
      <div className="schedule-walkin-actions">
        <button type="button" className="button-secondary" onClick={onCancel}>
          Cancel
        </button>
        <button
          type="button"
          className="button-primary"
          disabled={create.isPending}
          onClick={add}
        >
          {known.match ? "Use this customer" : "Add customer"}
        </button>
      </div>
    </fieldset>
  );
}
