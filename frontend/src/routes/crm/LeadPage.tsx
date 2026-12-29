import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { type ReactNode, useState } from "react";
import { Link, useParams, useSearchParams } from "react-router-dom";
import TableScroll from "@/components/ui/TableScroll";
import { copyText } from "@/lib/browser";
import { type CustomerChange, crmApi } from "@/features/crm/api";
import AddLeadCustomerDialog from "@/features/crm/components/AddLeadCustomerDialog";
import AgeingBadge from "@/features/crm/components/AgeingBadge";
import CorrectDepositDialog from "@/features/crm/components/CorrectDepositDialog";
import EditCustomerDialog from "@/features/crm/components/EditCustomerDialog";
import LeadVehiclesDialog from "@/features/crm/components/LeadVehiclesDialog";
import PreviousEnquiries from "@/features/crm/components/PreviousEnquiries";
import {
  OpenElsewhereMarker,
  ReservedMarker,
} from "@/features/crm/components/ReservationMarkers";
import LeadOverview from "@/features/crm/components/LeadOverview";
import Dialog from "@/components/ui/Dialog";
import Icon, { type IconName } from "@/components/ui/Icon";
import FollowUps from "@/features/crm/components/FollowUps";
import ScheduleButton from "@/features/crm/components/ScheduleButton";
import { RegPlate, SourceTag } from "@/features/crm/components/LeadTags";
import LeadActions from "@/features/crm/components/LeadActions";
import MarkLostDialog from "@/features/crm/components/MarkLostDialog";
import {
  LeadPhoneActions,
  LeadPhoneBar,
} from "@/features/crm/components/LeadPhone";
import { useNarrow } from "@/lib/useNarrow";
import LeadConversation from "@/features/crm/components/LeadConversation";
import LeadDocumentsCard from "@/features/documents/LeadDocumentsCard";
import type {
  CustomerDetail,
  CustomerMatch,
  LeadDetail,
} from "@/features/crm/types";
import { ErrorState, TableSkeleton } from "@/components/feedback/States";
import { ApiError } from "@/lib/api-client";
import { formatDate, formatMoney } from "@/lib/format";
import TemperatureMark from "@/features/crm/components/TemperatureMark";
import { useCan, P } from "@/lib/permissions";
import ForbiddenPage from "@/routes/errors/ForbiddenPage";
import NotFoundPage from "@/routes/errors/NotFoundPage";
import { describeHandOff, handOffContext, isSystemReason, stageStepBy } from "@/features/crm/reviews";
import HistoryTimeline, { type HistoryEvent } from "@/features/crm/components/HistoryTimeline";
import { correctionLines, typedDeposits } from "@/features/crm/deposits";

const MATCH_TEXT: Record<CustomerMatch, string> = {
  CREATED: "New customer created from this enquiry",
  MATCHED: "Matched to an existing customer",
  NONE: "No customer yet: the enquiry had no phone or email",
  AMBIGUOUS: "No customer linked: the details matched more than one customer",
};

/**
 * The lead screen (EP-LBC-002), laid out as the client asked after the phase 5 test:
 * Actions (for those who may move or assign the lead; a Sales Executive sees Move stage and Mark
 * lost, ADR-115), then the Enquiry,
 * then Sources and Previous enquiries (ADR-135), then History (narrow) beside Communication (wide).
 */
export default function LeadPage() {
  const { publicId = "" } = useParams();
  const [params] = useSearchParams();
  const queryClient = useQueryClient();
  const canAssign = useCan(P.crmAssignLead);
  const canMove = useCan(P.crmMoveLead);
  // ADR-142: whoever assigns leads hides them; a Sales Manager or System Admin reopens them.
  const canHide = useCan(P.crmAssignLead);
  const canReopen = useCan(P.crmConfigure);
  // ADR-146: the same two put right a deposit that was typed wrongly.
  const canCorrect = canReopen;
  const lead = useQuery({
    queryKey: ["crm", "lead", publicId],
    queryFn: () => crmApi.lead(publicId),
  });
  const options = useQuery({
    queryKey: ["crm", "options"],
    queryFn: () => crmApi.options(),
  });
  const canSeeCustomer = useCan(P.customersView);
  const canFollowUp = useCan(P.crmManageActivity);
  const narrow = useNarrow();
  const [emailRequests, setEmailRequests] = useState(0);
  const [showHistory, setShowHistory] = useState(false);
  const [showReserved, setShowReserved] = useState(false);
  const [losing, setLosing] = useState(false);
  const [correcting, setCorrecting] = useState(false);
  const customerId = lead.data?.customerPublicId;
  const customer = useQuery({
    queryKey: ["crm", "customer", customerId],
    queryFn: () => crmApi.customer(customerId!),
    enabled: !!customerId && canSeeCustomer,
  });
  // Changes to the customer's profile join the lead's history (EP-CUST-006).
  const changes = useQuery({
    queryKey: ["crm", "customer", customerId, "changes"],
    queryFn: () => crmApi.customerChanges(customerId!),
    enabled: !!customerId && canSeeCustomer,
  });
  const visibility = useMutation({
    mutationFn: (hidden: boolean) =>
      crmApi.setBoardVisibility(publicId, hidden),
    onSettled: () => void queryClient.invalidateQueries({ queryKey: ["crm"] }),
  });

  const reopen = useMutation({
    mutationFn: () => crmApi.reopen(publicId),
    onSettled: () => void queryClient.invalidateQueries({ queryKey: ["crm"] }),
  });

  if (lead.isLoading) return <TableSkeleton rows={6} columns={2} />;
  if (lead.error instanceof ApiError && lead.error.isForbidden)
    return <ForbiddenPage />;
  if (lead.error instanceof ApiError && lead.error.status === 404)
    return <NotFoundPage />;
  if (lead.isError || !lead.data) {
    return (
      <ErrorState
        message="Could not load this lead."
        onRetry={() => void lead.refetch()}
      />
    );
  }

  const l = lead.data;
  const outcome = params.get("outcome");
  const stageLabel = (code?: string) =>
    options.data?.stages.find((s) => s.code === code)?.label ?? code ?? "—";
  const lostLabel = (code?: string) =>
    options.data?.lostReasons.find((r) => r.code === code)?.label ?? code;
  const isOpen = !l.wonAt && !l.lostAt;
  const correctable = canCorrect ? typedDeposits(l.deposits) : [];
  // One line per other lead and reservation: the same one could be listed twice (client 22 Dec).
  const reservedElsewhere = (l.reservedElsewhere ?? []).filter(
    (r, i, all) =>
      all.findIndex(
        (o) =>
          o.leadPublicId === r.leadPublicId &&
          o.registration === r.registration &&
          o.reservedAt === r.reservedAt,
      ) === i,
  );
  // The Actions box shows for an open lead to someone who moves or assigns leads.
  const actionsShown = (canAssign || canMove) && isOpen && !!options.data;
  const history = historyOf(l, stageLabel, changes.data ?? []);
  // The primary registration first, then the lead's others, then the customer's other cars (ADR-134).
  const plates = [
    ...(l.vehicleRegistration ? [l.vehicleRegistration] : []),
    ...(l.registrations ?? []).map((r) => r.vrm),
    ...(customer.data?.vrms ?? []),
  ].filter(
    (v, i, all) =>
      all.findIndex((x) => x.replace(/\s/g, "") === v.replace(/\s/g, "")) === i,
  );
  // ADR-135: the source the lead came in on is its primary source, first; then the others.
  const primarySource = l.sourceCode;
  // ADR-137: Schedule books on this lead, its customer and its primary car.
  const scheduleTarget = {
    leadPublicId: l.publicId,
    customerPublicId: l.customerPublicId ?? undefined,
    name: l.customerName ?? "This customer",
    vehicleRegistration: l.vehicleRegistration ?? undefined,
    registrations: plates,
  };
  const sources = [
    primarySource,
    ...l.sourceTouches.map((t) => t.sourceCode),
  ].filter((s, i, all): s is string => !!s && all.indexOf(s) === i);

  return (
    <main className="page page-wide">
      <Link to="/crm/leads" className="back-link">
        Back to leads
      </Link>
      {narrow && canMove && isOpen && options.data && (
        <LeadPhoneBar lead={l} options={options.data} />
      )}
      {/* The enquiry sits beside the customer's name, the stage badges on the right (client 18 Dec). */}
      <header className="page-header lead-head">
        <div className="lead-head-who">
          <h1>{l.customerName}</h1>
          {(plates.length > 0 || sources.length > 0) && (
            <div className="lead-tags" aria-label="Registrations and sources">
              {plates.map((v, i) => (
                <RegPlate
                  key={v}
                  vrm={v}
                  primary={i === 0 && !!l.vehicleRegistration}
                />
              ))}
              {sources.map((s) => (
                <SourceTag
                  key={s}
                  code={s}
                  primary={s === primarySource && sources.length > 1}
                />
              ))}
            </div>
          )}
          <p className="page-subtitle">
            {l.stageLabel} ·{" "}
            {l.assignedUserName
              ? `assigned to ${l.assignedUserName}`
              : "unassigned"}
          </p>
          {/* Off the board card and under the names (user 28 Dec 13:41); a phone has it in the bar
              at the foot of the page. */}
          {canMove && isOpen && !narrow && (
            <button
              type="button"
              className="lead-mark-lost"
              onClick={() => setLosing(true)}
            >
              <Icon name="x-circle" size={14} />
              Mark lost
            </button>
          )}
          {losing && (
            <MarkLostDialog
              lead={{
                publicId: l.publicId,
                customerName: l.customerName ?? "this customer",
              }}
              onClose={() => setLosing(false)}
            />
          )}
          {/* ADR-136: the customer paid a reservation (a reservation email said so); under the
              name, green, the amount only (user 14:02). */}
          {/* Time in stage beside the reservation markers (client 21 Dec, 15:45). */}
          {(isOpen || l.reservation || correctable.length > 0) && (
            <div className="doc-markers lead-head-markers">
              {isOpen && <TemperatureMark lead={l} labelled />}
              {l.reservation && <ReservedMarker r={l.reservation} />}
              {/* Beside the amount, and on a lead that shows none: moved back, or lost. */}
              {correctable.length > 0 && (
                <button
                  type="button"
                  className="lead-correct-deposit"
                  onClick={() => setCorrecting(true)}
                >
                  <Icon name="pencil" size={12} />
                  Correct deposit
                </button>
              )}
              {/* The other open leads on this car (user 21 Dec 15:29), on every open lead (22 Dec). */}
              {isOpen && <OpenElsewhereMarker open={l.openElsewhere ?? []} />}
              {isOpen && l.daysInStage != null && (
                <AgeingBadge ageing={l.ageing ?? "OK"} days={l.daysInStage} />
              )}
            </div>
          )}
          {correcting && correctable.length > 0 && (
            <CorrectDepositDialog
              leadPublicId={l.publicId}
              deposits={correctable}
              onClose={() => setCorrecting(false)}
            />
          )}
          {narrow && (
            <LeadPhoneActions
              lead={l}
              onEmail={
                canFollowUp ? () => setEmailRequests((n) => n + 1) : undefined
              }
              schedule={
                canFollowUp ? (
                  <ScheduleButton
                    target={scheduleTarget}
                    className="lead-quick-item"
                  />
                ) : undefined
              }
            />
          )}
        </div>
        <div className="lead-head-enquiry">
          <EnquiryCard
            lead={l}
            customer={customer.data}
            isOpen={isOpen}
            onShowHistory={() => setShowHistory(true)}
            // Also on a won or lost lead, as the follow-up form was: a handover comes after the sale.
            schedule={
              canFollowUp && !narrow ? (
                <ScheduleButton target={scheduleTarget} />
              ) : undefined
            }
          />
        </div>
        <div className="header-actions">
          {l.lostAt && (
            <span className="badge badge-danger">
              Lost: {lostLabel(l.lostReasonCode)}
            </span>
          )}
          {l.wonAt && <span className="badge badge-success">Won</span>}
          {l.boardHidden && (
            <span className="badge badge-muted">Hidden from board</span>
          )}
          {canReopen && !isOpen && (
            <button
              type="button"
              className="button-secondary"
              disabled={reopen.isPending}
              onClick={() => reopen.mutate()}
            >
              {reopen.isPending ? "Reopening…" : "Reopen lead"}
            </button>
          )}
          {/* In the Actions box when it shows (client 21 Dec, 15:45); here otherwise. */}
          {canHide && !l.lostAt && !actionsShown && (
            <button
              type="button"
              className="button-secondary"
              disabled={visibility.isPending}
              onClick={() => visibility.mutate(!l.boardHidden)}
            >
              {l.boardHidden ? "Show on board" : "Hide from board"}
            </button>
          )}
        </div>
      </header>

      <LeadOverview
        lead={l}
        historyCount={history.length}
        onHistory={() => setShowHistory(true)}
        showFollowUps={canFollowUp}
        reservedCount={isOpen ? reservedElsewhere.length : 0}
        onReserved={() => setShowReserved(true)}
      />
      {/* ADR-136: another lead holds a reservation for this lead's car; its customer is not named.
          A button beside History opens the details (client 22 Dec). */}
      <Dialog
        open={showReserved}
        title="Reserved on another lead"
        onClose={() => setShowReserved(false)}
      >
        <ul className="reserved-list">
          {reservedElsewhere.map((r, i) => (
            <li
              key={`${r.leadPublicId ?? ""}-${r.registration}-${r.reservedAt}-${i}`}
            >
              {r.registration} has a {formatMoney(r.amount)} reservation from{" "}
              {formatDate(r.reservedAt)}, on a lead{" "}
              {r.assignedUserName
                ? `held by ${r.assignedUserName}`
                : "not assigned yet"}
              .
              {r.leadPublicId && (
                <>
                  {" "}
                  <Link to={`/crm/leads/${r.leadPublicId}`}>
                    Open that lead
                  </Link>
                </>
              )}
            </li>
          ))}
        </ul>
      </Dialog>
      <Dialog
        open={showHistory}
        title="History"
        onClose={() => setShowHistory(false)}
      >
        <HistoryTimeline events={history} />
      </Dialog>

      {visibility.isError && (
        <p className="form-error" role="alert">
          {visibility.error instanceof Error
            ? visibility.error.message
            : "Not changed."}
        </p>
      )}
      {reopen.isError && (
        <p className="form-error" role="alert">
          {reopen.error instanceof Error
            ? reopen.error.message
            : "The lead could not be reopened."}
        </p>
      )}
      {outcome === "ATTACHED" && (
        <div className="notice" role="status">
          This customer already has this open lead, so the enquiry was added to
          it instead of opening a second one. Its source and any new
          registration are listed here; the lead keeps its first source as
          primary.
        </div>
      )}
      {outcome === "CREATED" && (
        <div className="notice" role="status">
          New lead created.
        </div>
      )}

      {actionsShown && options.data && (
        <LeadActions
          key={`${l.stageCode}-${l.assignedUserId ?? ""}`}
          lead={l}
          options={options.data}
          extra={
            canHide ? (
              <button
                type="button"
                className="button-secondary button-small"
                disabled={visibility.isPending}
                onClick={() => visibility.mutate(!l.boardHidden)}
              >
                {l.boardHidden ? "Show on board" : "Hide from board"}
              </button>
            ) : undefined
          }
        />
      )}

      {/* Communication and customer documents side by side, one column each (client 17 and 18 Dec). */}
      {/* Left: communication, follow-ups, sources and other enquiries; right: documents (client 18 Dec). */}
      <div className="lead-grid lead-grid-halves lead-top">
        <div className="lead-stack">
          <LeadConversation lead={l} emailRequests={emailRequests} />

          {canFollowUp && <FollowUps target={scheduleTarget} onLeadPage />}

          <section className="card" aria-labelledby="sources-title">
            <h2 id="sources-title">Sources on this lead</h2>
            <TableScroll label="Sources on this lead">
              <table className="data-table">
                <thead>
                  <tr>
                    <th scope="col">Source</th>
                    <th scope="col">Channel</th>
                    <th scope="col">When</th>
                  </tr>
                </thead>
                <tbody>
                  {l.sourceTouches.map((t, i) => (
                    <tr key={`${t.touchedAt}-${i}`}>
                      <td>
                        <SourceTag code={t.sourceCode} />
                      </td>
                      <td>{t.channel}</td>
                      <td>{formatDate(t.touchedAt)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </TableScroll>
          </section>

          <PreviousEnquiries lead={l} />
        </div>
        <LeadDocumentsCard
          leadPublicId={l.publicId}
          customerPhone={l.customerPhone}
        />
      </div>
    </main>
  );
}

function historyOf(
  l: LeadDetail,
  stageLabel: (code?: string) => string,
  changes: CustomerChange[],
): HistoryEvent[] {
  // A stage move is drawn by its kind (user 28 Dec 12:36): won, reopened, or a change of stage.
  // Not "onward" or "back": the stage order changed on 28 Dec (ADR-144), and an older move must not
  // be judged by today's order (CFG-R-18).
  const kindOf = (from?: string | null, to?: string | null): HistoryEvent["kind"] => {
    if (!from) return "start";
    if (to === "WON") return "won";
    if (from === "WON") return "reopen";
    return "move";
  };
  const events: HistoryEvent[] = [
    // ADR-146: what was typed first stays with its move; the correction is a step of its own.
    ...correctionLines(l.deposits).map((c) => ({
      at: c.at,
      kind: "deposit" as const,
      what: `Deposit corrected from ${c.from} to ${c.to}`,
      from: c.from,
      to: c.to,
      note: c.reason,
      by: `by ${c.by ?? "a former user"}`,
    })),
    ...changes.map((c) => ({
      at: c.at,
      kind: "customer" as const,
      what: `${c.what.charAt(0).toUpperCase()}${c.what.slice(1)}`,
      by: `by ${c.by}`,
    })),
    ...l.stageHistory.map((h) => {
      const kind = kindOf(h.fromStageCode, h.toStageCode);
      return {
        at: h.enteredAt,
        kind,
        what: h.fromStageCode
          ? `Moved from ${stageLabel(h.fromStageCode)} to ${stageLabel(h.toStageCode)}`
          : `Started in ${stageLabel(h.toStageCode)}`,
        from: h.fromStageCode ? stageLabel(h.fromStageCode) : undefined,
        to: stageLabel(h.toStageCode),
        // "created" says nothing the Lead created label does not. What the stage asked for, and the
        // note written about the contact (ADR-145).
        note:
          h.reason === "created" || isSystemReason(h.reason)
            ? undefined
            : [h.reason, h.note].filter(Boolean).join(": "),
        by: stageStepBy(h),
      };
    }),
    ...l.assignments.map((a) => ({
      at: a.assignedAt,
      kind: "assign" as const,
      what: describeHandOff(a),
      // ADR-116: who, in which role, at which site, and why.
      by: handOffContext(a),
    })),
  ];
  return events.sort((x, y) => y.at.localeCompare(x.at));
}

/** A phone, email or address with its icon and a copy button; "None" when blank. */
function ContactLine({
  icon,
  label,
  value,
}: {
  icon: IconName;
  label: string;
  value?: string | null | undefined;
}) {
  const [copied, setCopied] = useState(false);
  return (
    <li className="contact-line">
      <Icon name={icon} size={15} />
      <span className="visually-hidden">{label}: </span>
      {value ? (
        <>
          <span className="contact-value">{value}</span>
          <button
            type="button"
            className="contact-copy"
            aria-label={
              copied ? `${label} copied` : `Copy ${label.toLowerCase()}`
            }
            title={copied ? "Copied" : "Copy"}
            onClick={() => {
              void copyText(value).then((ok) => {
                setCopied(ok);
                if (ok) window.setTimeout(() => setCopied(false), 1500);
              });
            }}
          >
            <Icon name={copied ? "check" : "copy"} size={13} />
          </button>
        </>
      ) : (
        <span className="text-subtle">{label}: None</span>
      )}
    </li>
  );
}

function EnquiryCard({
  lead: l,
  customer,
  isOpen,
  onShowHistory,
  schedule,
}: {
  lead: LeadDetail;
  customer?: CustomerDetail | undefined;
  isOpen: boolean;
  onShowHistory: () => void;
  /** The Schedule button, in this card rather than the page header (client 22 Dec). */
  schedule?: ReactNode;
}) {
  const canCorrect = useCan(P.customersEditDetails);
  const canMove = useCan(P.crmMoveLead);
  const [vehicles, setVehicles] = useState(false);
  // customers.manage alone (a Sales Executive) may fill in what is blank, not change it (ADR-115).
  const canManage = useCan(P.customersManage);
  const canEdit = canCorrect || canManage;
  const canAddCustomer = canManage && isOpen && !l.customerPublicId;
  const [editing, setEditing] = useState(false);
  const [adding, setAdding] = useState(false);
  const address = customer
    ? [
        customer.addressLine1,
        customer.addressLine2,
        customer.city,
        customer.county,
        customer.postcode,
      ]
        .filter(Boolean)
        .join(", ")
    : "";
  return (
    <section className="card" aria-labelledby="enquiry-title">
      <div className="card-heading">
        <h2 id="enquiry-title">Customer profile</h2>
        {/* The lead's history opens in a dialog from here (client 18 Dec). */}
        <button
          type="button"
          className="icon-button card-heading-icon"
          aria-label="Show history"
          title="History"
          onClick={onShowHistory}
        >
          <Icon name="history" size={16} />
        </button>
        {schedule}
        {canMove && isOpen && (
          <button
            type="button"
            className="button-secondary"
            onClick={() => setVehicles(true)}
          >
            Registrations
          </button>
        )}
        {canEdit && customer && (
          <button
            type="button"
            className="button-secondary"
            onClick={() => setEditing(true)}
          >
            {canCorrect ? "Edit customer details" : "Add missing details"}
          </button>
        )}
        {canAddCustomer && (
          <button
            type="button"
            className="button-secondary"
            onClick={() => setAdding(true)}
          >
            Add customer details
          </button>
        )}
      </div>
      {/* Phone, email and address first, each with its icon and a copy button (client 18 Dec). */}
      <ul className="contact-lines">
        <ContactLine icon="phone" label="Phone" value={l.customerPhone} />
        <ContactLine icon="mail" label="Email" value={l.customerEmail} />
        {customer && (
          <ContactLine icon="map-pin" label="Address" value={address} />
        )}
      </ul>
      {canEdit && customer && editing && (
        <EditCustomerDialog
          customer={customer}
          open={editing}
          fillOnly={!canCorrect}
          onClose={() => setEditing(false)}
        />
      )}
      {vehicles && (
        <LeadVehiclesDialog lead={l} onClose={() => setVehicles(false)} />
      )}
      {canAddCustomer && adding && (
        <AddLeadCustomerDialog
          lead={l}
          open={adding}
          onClose={() => setAdding(false)}
        />
      )}
      <dl className="detail-list">
        <div>
          <dt>Name as received</dt>
          <dd>
            {[l.intakeFirstName, l.intakeLastName]
              .filter(Boolean)
              .join(" ") || <span className="text-subtle">Not given</span>}
          </dd>
        </div>
        <div>
          <dt>Registration as received</dt>
          <dd>
            {l.receivedRegistration ?? l.vehicleRegistration ?? (
              <span className="text-subtle">Not given</span>
            )}
          </dd>
        </div>
        <div>
          <dt>In stock</dt>
          <dd>
            {l.stockVehicleLinked
              ? "Linked to a stock vehicle"
              : "No stock match"}
          </dd>
        </div>
        <div>
          <dt>Customer</dt>
          <dd>
            {l.customerPublicId &&
            (l.customerMatch === "NONE" || l.customerMatch === "AMBIGUOUS")
              ? "Added after the enquiry arrived"
              : l.customerMatch
                ? MATCH_TEXT[l.customerMatch]
                : "Recorded before matching existed"}
            {l.customerPublicId && (
              <>
                {" · "}
                <Link to={`/crm/customers/${l.customerPublicId}`}>
                  Open customer
                </Link>
              </>
            )}
          </dd>
        </div>
        {customer && (
          <>
            {customer.contacts.length > 0 && (
              <div>
                <dt>Other phones and emails</dt>
                <dd>{customer.contacts.map((c) => c.value).join(", ")}</dd>
              </div>
            )}
          </>
        )}
        <div>
          <dt>Created</dt>
          <dd>{formatDate(l.createdAt)}</dd>
        </div>
      </dl>
    </section>
  );
}
