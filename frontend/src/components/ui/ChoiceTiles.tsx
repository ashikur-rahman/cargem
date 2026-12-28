import Icon, { type IconName } from "@/components/ui/Icon";

/**
 * A question answered by ticking tiles, each an icon and a word (user 28 Dec 13:49): checkboxes when
 * several may be ticked, radio buttons for one.
 */
export default function ChoiceTiles<T extends string>({
  legend,
  name,
  several = false,
  options,
  chosen,
  onChange,
}: {
  legend: string;
  name: string;
  several?: boolean;
  options: readonly { code: T; label: string; icon: IconName }[];
  chosen: readonly T[];
  onChange: (chosen: T[]) => void;
}) {
  function pick(code: T, on: boolean) {
    if (!several) onChange([code]);
    else onChange(on ? chosen.filter((c) => c !== code) : [...chosen, code]);
  }
  return (
    <fieldset className="choice-tiles">
      <legend>{legend}</legend>
      <div className="choice-tiles-row">
        {options.map((o) => {
          const on = chosen.includes(o.code);
          return (
            <label
              key={o.code}
              className={on ? "choice-tile is-selected" : "choice-tile"}
            >
              <input
                type={several ? "checkbox" : "radio"}
                name={name}
                value={o.code}
                checked={on}
                onChange={() => pick(o.code, on)}
              />
              <Icon name={o.icon} size={22} />
              <span>{o.label}</span>
            </label>
          );
        })}
      </div>
    </fieldset>
  );
}
