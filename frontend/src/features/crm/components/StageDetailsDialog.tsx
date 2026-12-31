import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { type FormEvent, type ReactNode, useState } from "react";
import { ErrorState } from "@/components/feedback/States";
import Calendar from "@/components/ui/Calendar";
import ChoiceTiles from "@/components/ui/ChoiceTiles";
import Dialog from "@/components/ui/Dialog";
import Icon from "@/components/ui/Icon";
import { crmApi } from "@/features/crm/api";
import { addMinutes, SLOTS, today, toIso } from "@/features/crm/bookingTime";
import DepositFields from "@/features/crm/components/DepositFields";
import HandoverDeposit from "@/features/crm/components/HandoverDeposit";
import StageForm from "@/features/crm/components/StageForm";
import VehicleClashNotice from "@/features/crm/components/VehicleClashNotice";
import {
  CONTACT_CHANNELS,
  type ContactChannel,
  covers,
  depositAmount,
  type DepositMethod,
  depositProblem,
  type MoveDetails,
  paidBy,
  STAGE_BOOKINGS,
  stageAsks,
} from "@/features/crm/stageDetails";
import type {
  BookedItem,
  OnRecord as LeadOnRecord,
  ReservationItem,
} from "@/features/crm/types";
import { ApiError } from "@/lib/api-client";
import {
  formatDate,
  formatDay,
  formatMoney,
  formatTime,
  londonDay,
} from "@/lib/format";

/** What a pop-up needs of the lead it moves; a board card and a lead's own page both have it. */
export type MovingLead = {
  publicId: string;
  customerName?: string | undefined;
  vehicleRegistration?: string | undefined;
  assignedUserName?: string | undefined;
  reservation?: { total?: string } | undefined;
};

const FORM = "stage-details";

type FormProps = { onSave: (details: MoveDetails) => void };

/**
 * The pop-up of the stage a lead is moved into (ADR-145, user 28 Dec 13:49): how the customer was
 * contacted, what was paid, or when they are booked in. The details are saved with the move in one
 * step, so closing the pop-up leaves the lead where it was. A payment or a booking the lead already
 * has is shown instead of being asked for again.
 */
export default function StageDetailsDialog({
  lead,
  stage,
  onClose,
  onMoved,
}: {
  lead: MovingLead;
  stage: { code: string; label: string };
  onClose: () => void;
  onMoved: () => void;
}) {
  const queryClient = useQueryClient();
  const ask = stageAsks(stage.code);
  const detail = useQuery({
    queryKey: ["crm", "lead", lead.publicId],
    queryFn: () => crmApi.lead(lead.publicId),
    enabled: ask !== "contact",
    // A colleague may have taken the payment since: always ask the server.
    staleTime: 0,
  });
  const move = useMutation({
    mutationFn: (details: MoveDetails) =>
      crmApi.moveStage(lead.publicId, stage.code, details),
    onSuccess: onMoved,
    onSettled: () => void queryClient.invalidateQueries({ queryKey: ["crm"] }),
  });
  const readsLead = ask !== "contact";
  const loading = readsLead && detail.isLoading;
  // Without what is on the lead already, a payment or booking would be asked for a second time.
  const unread = readsLead && !loading && !detail.data;
  const onRecord = detail.data?.onRecord;
  const save = (details: MoveDetails) =>
    move.mutate(
      details.deposit
        ? {
            ...details,
            deposit: {
              ...details.deposit,
              paymentsSeen: onRecord?.deposit?.payments ?? 0,
            },
          }
        : details,
    );

  return (
    <Dialog
      open
      title={`Move ${lead.customerName ?? "this lead"} to ${stage.label}`}
      onClose={onClose}
      footer={
        <div className="dialog-actions">
          <button type="button" className="button-secondary" onClick={onClose}>
            Cancel
          </button>
          <button
            type="submit"
            form={FORM}
            className="button-primary"
            disabled={(readsLead && detail.isFetching) || unread || move.isPending}
          >
            {move.isPending ? "Moving…" : `Move to ${stage.label}`}
          </button>
        </div>
      }
    >
      {loading ? (
        <p className="stage-form text-muted" role="status">
          Loading…
        </p>
      ) : unread ? (
        <ErrorState
          title="Could not load this lead"
          message="What is already paid or booked on it is not known, so nothing can be added yet."
          requestId={
            detail.error instanceof ApiError
              ? detail.error.problem.requestId
              : undefined
          }
          onRetry={() => void detail.refetch()}
        />
      ) : ask === "contact" ? (
        <ContactForm onSave={save} />
      ) : ask === "deposit" ? (
        <DepositForm paid={onRecord?.deposit} onSave={save} />
      ) : ask === "won" ? (
        <WonForm onRecord={onRecord} onSave={save} />
      ) : ask ? (
        <BookingForm
          kind={ask}
          lead={lead}
          booked={onRecord?.[ask]}
          received={onRecord?.deposit?.total}
          onSave={save}
        />
      ) : null}
      {move.isError && (
        <p className="form-error" role="alert">
          {move.error instanceof Error
            ? move.error.message
            : "The lead could not be moved."}
        </p>
      )}
    </Dialog>
  );
}

/** Into Commu. Started: one or more ways the customer was contacted, and an optional note. */
function ContactForm({ onSave }: FormProps) {
  const [channels, setChannels] = useState<ContactChannel[]>([]);
  const [note, setNote] = useState("");
  const [tried, setTried] = useState(false);
  const problem =
    channels.length === 0
      ? "Tick at least one way you contacted the customer."
      : null;

  function onSubmit(e: FormEvent) {
    e.preventDefault();
    setTried(true);
    if (problem) return;
    onSave({
      contact: { channels, ...(note.trim() ? { note: note.trim() } : {}) },
    });
  }

  return (
    <StageForm id={FORM} problem={tried ? problem : null} onSubmit={onSubmit}>
      <ChoiceTiles
        legend="How did you contact the customer?"
        name="contact-channel"
        several
        options={CONTACT_CHANNELS}
        chosen={channels}
        onChange={setChannels}
      />
      <div className="field">
        <label htmlFor="stage-note">Note (optional)</label>
        <textarea
          id="stage-note"
          rows={3}
          maxLength={1000}
          value={note}
          placeholder="What was said, or what happens next"
          onChange={(e) => setNote(e.target.value)}
        />
      </div>
    </StageForm>
  );
}

/** Into Reserved / Deposit: any amount above £0 and how it was paid. */
function DepositForm({
  paid,
  onSave,
}: FormProps & { paid: ReservationItem | undefined }) {
  const [another, setAnother] = useState(false);
  const [typed, setTyped] = useState("");
  const [method, setMethod] = useState<DepositMethod | null>(null);
  const [tried, setTried] = useState(false);
  const asking = !paid || another;
  const amount = depositAmount(typed);
  const problem = asking ? depositProblem(typed, method) : null;

  function onSubmit(e: FormEvent) {
    e.preventDefault();
    setTried(true);
    if (!asking) onSave({});
    else if (amount && method) onSave({ deposit: { amount, method } });
  }

  return (
    <StageForm id={FORM} problem={tried ? problem : null} onSubmit={onSubmit}>
      {paid && (
        <OnRecord
          again="Add another payment"
          checked={another}
          onChange={setAnother}
        >
          <strong>{formatMoney(paid.total)}</strong> is already recorded
          {paid.payments > 1
            ? ` in ${paid.payments} payments, the latest ${formatMoney(paid.amount)}`
            : ""}
          : {paidBy(paid.method)}, {formatDate(paid.reservedAt)}.
        </OnRecord>
      )}
      {asking && (
        <DepositFields
          typed={typed}
          onTyped={setTyped}
          method={method}
          onMethod={setMethod}
        />
      )}
    </StageForm>
  );
}

/**
 * Into Won (ADR-148, user 29 Dec 09:49): the lead closes, and it needs a deposit of £401 or more
 * besides the £99 reservation. When some of it is missing it can be recorded here.
 */
function WonForm({
  onRecord,
  onSave,
}: FormProps & { onRecord: LeadOnRecord | undefined }) {
  const [typed, setTyped] = useState("");
  const [method, setMethod] = useState<DepositMethod | null>(null);
  const [tried, setTried] = useState(false);
  const needed = onRecord?.neededForWon;
  const amount = depositAmount(typed);
  const problem = !needed
    ? null
    : (depositProblem(typed, method) ??
      (covers(amount!, needed)
        ? null
        : `Enter ${formatMoney(needed)} or more. Record a smaller payment under Reserved / Deposit.`));

  function onSubmit(e: FormEvent) {
    e.preventDefault();
    setTried(true);
    if (!needed) onSave({});
    else if (!problem && amount && method)
      onSave({ deposit: { amount, method } });
  }

  return (
    <StageForm id={FORM} problem={tried ? problem : null} onSubmit={onSubmit}>
      {needed ? (
        <>
          <p className="notice notice-warning">
            Won needs a deposit of £401 or more besides the £99 reservation.{" "}
            <strong>{formatMoney(needed)}</strong> is still to be recorded.
          </p>
          <DepositFields
            typed={typed}
            onTyped={setTyped}
            method={method}
            onMethod={setMethod}
          />
        </>
      ) : (
        <div className="stage-on-record">
          <p>
            <Icon name="check" size={18} />
            <span>The deposit is recorded.</span>
          </p>
        </div>
      )}
      <p className="text-muted">
        The lead closes. Only a Sales Manager or System Admin can reopen it.
      </p>
    </StageForm>
  );
}

/**
 * Into Viewing or Handover: the day and the time, which go in the diary for reception to see. A
 * handover also takes a further payment, when there is one (ADR-159).
 */
function BookingForm({
  kind,
  lead,
  booked,
  received,
  onSave,
}: FormProps & {
  kind: "viewing" | "handover";
  lead: MovingLead;
  booked: BookedItem | undefined;
  received: string | undefined;
}) {
  const [another, setAnother] = useState(false);
  const [day, setDay] = useState("");
  const [time, setTime] = useState("");
  const [typed, setTyped] = useState("");
  const [method, setMethod] = useState<DepositMethod | null>(null);
  const [tried, setTried] = useState(false);
  const asking = !booked || another;
  const { title, minutes } = STAGE_BOOKINGS[kind];
  const chosen = day && time;
  const startIso = chosen ? toIso(day, time) : undefined;
  const endIso = chosen ? toIso(day, addMinutes(time, minutes)) : undefined;
  const vrm = (lead.vehicleRegistration ?? "")
    .replace(/\s+/g, "")
    .toUpperCase();
  const amount = depositAmount(typed);
  const paying = typed.trim() !== "" || method !== null;
  const unbooked = !asking
    ? null
    : !day
      ? `Choose the day of the ${kind}.`
      : !time
        ? `Choose the time of the ${kind}.`
        : null;
  const problem = unbooked ?? (paying ? depositProblem(typed, method) : null);

  function onSubmit(e: FormEvent) {
    e.preventDefault();
    setTried(true);
    if (problem) return;
    onSave({
      ...(asking && startIso && endIso
        ? { booking: { dueAt: startIso, endsAt: endIso } }
        : {}),
      ...(amount && method ? { deposit: { amount, method } } : {}),
    });
  }

  const deposit = kind === "handover" && (
    <HandoverDeposit
      received={received}
      typed={typed}
      onTyped={setTyped}
      method={method}
      onMethod={setMethod}
    />
  );

  return (
    <StageForm id={FORM} problem={tried ? problem : null} onSubmit={onSubmit}>
      {booked && (
        <OnRecord
          again="Book another time"
          checked={another}
          onChange={setAnother}
        >
          The {kind} is already in the diary:{" "}
          <strong>
            {formatDay(londonDay(booked.dueAt))},{" "}
            {formatTime(booked.dueAt)}
          </strong>
          {booked.responsibleName ? ` with ${booked.responsibleName}` : ""}.
        </OnRecord>
      )}
      {asking && (
        <div className="stage-when">
          <Calendar
            label={`Day of the ${kind}`}
            value={day}
            today={today()}
            onChange={setDay}
          />
          <div className="stage-when-side">
            <div className="field">
              <label htmlFor="stage-time">Time</label>
              <select
                id="stage-time"
                value={time}
                onChange={(e) => setTime(e.target.value)}
              >
                <option value="">Select time</option>
                {SLOTS.map((s) => (
                  <option key={s} value={s}>
                    {s}
                  </option>
                ))}
              </select>
            </div>
            <div className="stage-summary" role="status">
              <Icon name="calendar-check" size={18} />
              <p>
                {startIso && endIso ? (
                  <>
                    <strong>
                      {formatDay(day)}, {time} to {formatTime(endIso)}
                    </strong>
                    <br />
                    {title} with {lead.assignedUserName ?? "you"}
                    {vrm ? ` for ${vrm}` : ""}. It goes in the diary.
                  </>
                ) : (
                  <>Choose a day and a time. The booking goes in the diary.</>
                )}
              </p>
            </div>
            {startIso && Date.parse(startIso) < Date.now() && (
              <p className="notice notice-warning" role="status">
                That time has already passed. Check it before you save.
              </p>
            )}
            <VehicleClashNotice
              vrm={vrm}
              startIso={startIso}
              endIso={endIso}
              typeCode={kind === "viewing" ? "TEST_DRIVE" : "HANDOVER"}
            />
            {deposit}
          </div>
        </div>
      )}
      {!asking && deposit}
    </StageForm>
  );
}

/** What the lead already has, with a tick box to add to it. */
function OnRecord({
  again,
  checked,
  onChange,
  children,
}: {
  again: string;
  checked: boolean;
  onChange: (on: boolean) => void;
  children: ReactNode;
}) {
  return (
    <div className="stage-on-record">
      <p>
        <Icon name="check" size={18} />
        <span>{children}</span>
      </p>
      <label>
        <input
          type="checkbox"
          checked={checked}
          onChange={(e) => onChange(e.target.checked)}
        />
        {again}
      </label>
    </div>
  );
}
