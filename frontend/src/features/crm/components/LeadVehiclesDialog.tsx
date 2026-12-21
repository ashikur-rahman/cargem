import { useMutation, useQueryClient } from "@tanstack/react-query";
import { type FormEvent, useState } from "react";
import { crmApi } from "@/features/crm/api";
import type { LeadDetail } from "@/features/crm/types";
import Dialog from "@/components/ui/Dialog";
import { RegPlate, SourceTag } from "./LeadTags";

/**
 * ADR-134 (client 21 Dec): the registrations and sources of an open lead. Add another registration
 * the customer is now asking about, and choose which registration and which source is primary. The
 * lead is won with its primary registration, and the sale is credited to its primary source; every
 * other one stays on the record.
 */
export default function LeadVehiclesDialog({
  lead,
  onClose,
}: {
  lead: LeadDetail;
  onClose: () => void;
}) {
  const queryClient = useQueryClient();
  const registrations = (lead.registrations ?? []).map((r) => r.vrm);
  if (
    lead.vehicleRegistration &&
    !registrations.includes(lead.vehicleRegistration)
  ) {
    registrations.unshift(lead.vehicleRegistration);
  }
  const sources = [
    lead.sourceCode,
    ...lead.sourceTouches.map((t) => t.sourceCode),
  ].filter((s, i, all) => all.indexOf(s) === i);
  const primarySource = lead.primarySourceCode ?? lead.sourceCode;

  const [newVrm, setNewVrm] = useState("");
  const [makePrimary, setMakePrimary] = useState(true);
  const [registration, setRegistration] = useState(
    lead.vehicleRegistration ?? "",
  );
  const [source, setSource] = useState(primarySource);

  const done = (updated: LeadDetail) => {
    queryClient.setQueryData(["crm", "lead", lead.publicId], updated);
    void queryClient.invalidateQueries({ queryKey: ["crm"] });
  };

  const add = useMutation({
    mutationFn: () =>
      crmApi.addRegistration(lead.publicId, newVrm.trim(), makePrimary),
    onSuccess: (updated) => {
      done(updated);
      setNewVrm("");
      if (updated.vehicleRegistration)
        setRegistration(updated.vehicleRegistration);
    },
  });

  const choose = useMutation({
    mutationFn: () =>
      crmApi.choosePrimary(lead.publicId, {
        registration:
          registration && registration !== lead.vehicleRegistration
            ? registration
            : undefined,
        sourceCode: source !== primarySource ? source : undefined,
      }),
    onSuccess: (updated) => {
      done(updated);
      onClose();
    },
  });

  const changed =
    (registration !== "" && registration !== lead.vehicleRegistration) ||
    source !== primarySource;

  function onAdd(e: FormEvent) {
    e.preventDefault();
    if (newVrm.trim()) add.mutate();
  }

  const error = add.error ?? choose.error;

  return (
    <Dialog open title="Registrations and sources" onClose={onClose}>
      <p className="text-subtle">
        The lead is won with its primary registration, and the sale is credited
        to its primary source. The others stay on the record.
      </p>

      <form onSubmit={onAdd} noValidate className="toolbar-search">
        <div className="field">
          <label htmlFor="lead-add-vrm">Add a registration</label>
          <input
            id="lead-add-vrm"
            value={newVrm}
            maxLength={12}
            autoComplete="off"
            onChange={(e) => setNewVrm(e.target.value.toUpperCase())}
          />
        </div>
        <label className="checkbox-inline">
          <input
            type="checkbox"
            checked={makePrimary}
            onChange={(e) => setMakePrimary(e.target.checked)}
          />{" "}
          Make it primary
        </label>
        <button
          type="submit"
          className="button-secondary"
          disabled={!newVrm.trim() || add.isPending}
        >
          {add.isPending ? "Adding…" : "Add"}
        </button>
      </form>

      <fieldset className="choice-list">
        <legend>Primary registration</legend>
        {registrations.length === 0 && (
          <p className="text-subtle">No registration yet.</p>
        )}
        {registrations.map((v) => (
          <label key={v}>
            <input
              type="radio"
              name="primary-registration"
              value={v}
              checked={registration === v}
              onChange={() => setRegistration(v)}
            />
            <RegPlate vrm={v} primary={v === lead.vehicleRegistration} />
            {v === lead.receivedRegistration && (
              <span className="text-subtle">as received</span>
            )}
          </label>
        ))}
      </fieldset>

      <fieldset className="choice-list">
        <legend>Primary source</legend>
        {sources.map((s) => (
          <label key={s}>
            <input
              type="radio"
              name="primary-source"
              value={s}
              checked={source === s}
              onChange={() => setSource(s)}
            />
            <SourceTag code={s} primary={s === primarySource} />
            {s === lead.sourceCode && (
              <span className="text-subtle">came in on</span>
            )}
          </label>
        ))}
      </fieldset>

      {error && (
        <p className="form-error" role="alert">
          {error instanceof Error ? error.message : "Could not save."}
        </p>
      )}
      <div className="detail-actions">
        <button
          type="button"
          className="button-primary"
          disabled={!changed || choose.isPending}
          onClick={() => choose.mutate()}
        >
          {choose.isPending ? "Saving…" : "Save primary"}
        </button>
        <button type="button" className="button-secondary" onClick={onClose}>
          Close
        </button>
      </div>
    </Dialog>
  );
}
