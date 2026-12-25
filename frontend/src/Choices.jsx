import React, { useState, useRef, useEffect, useMemo } from "react";
import { ChevronDown, X } from "lucide-react";
import catalog from "./catalog.json";
import { autoRole, companyKey, cityName, aliases } from "./jobs";
const names = new Intl.DisplayNames(["en"], { type: "region" });
catalog.codes.sort((a, b) => names.of(a).localeCompare(names.of(b)));
export const countries = Object.fromEntries(
  catalog.codes.map((c) => [c, names.of(c)]),
);
countries.ALL = "All Countries";
export const regionList = ["ALL", ...catalog.codes];
export const roles = { Recommended: [autoRole], ...catalog.roles };
const fold = (s) =>
  s.normalize("NFD").replace(/\p{M}/gu, "").toLowerCase().trim();
const unique = (a) =>
  Array.from(new Map(a.filter(Boolean).map((v) => [fold(v), v])).values()).sort(
    (x, y) => x.localeCompare(y),
  );
export function Choice({
  label,
  value,
  on,
  items,
  groups,
  placeholder,
  other,
  custom,
  onCustom,
  error,
  region = false,
}) {
  const ref = useRef(),
    [q, query] = useState(""),
    [limit, more] = useState(100);
  const needle = fold(q);
  const options = useMemo(
    () =>
      groups
        ? Object.entries(groups).flatMap(([group, a]) =>
            a.map((v) => [v, v, group]),
          )
        : items.map((v) => [v, region ? countries[v] : v, ""]),
    [groups, items, region],
  );
  const hits = options.filter(
    ([v, n]) =>
      !needle ||
      fold(n).includes(needle) ||
      (region && fold(v) === needle) ||
      (label === "Location" &&
        Object.entries(aliases).some(
          ([a, b]) => a.includes(needle) && b === v,
        )),
  );
  function pick(v) {
    on(v);
    ref.current.close();
  }
  function keys(e) {
    if (!["ArrowDown", "ArrowUp", "Enter"].includes(e.key)) return;
    const list = [...ref.current.querySelectorAll("input,.pick")];
    if (e.key === "Enter") {
      if (e.target === list[0]) {
        e.preventDefault();
        list[1]?.click();
      }
      return;
    }
    e.preventDefault();
    list[
      Math.max(
        0,
        Math.min(
          list.length - 1,
          list.indexOf(e.target) + (e.key === "ArrowDown" ? 1 : -1),
        ),
      )
    ]?.focus();
  }
  return (
    <div className="choice">
      <span>{label}</span>
      <button
        aria-label={label}
        aria-invalid={!!error}
        className="pickTrigger"
        onClick={() => {
          query("");
          more(100);
          ref.current.showModal();
          ref.current.querySelector("input").focus();
          ref.current.querySelector(".options").scrollTop = 0;
        }}
      >
        {(region ? countries[value] : value) || placeholder}
        <ChevronDown size={15} />
      </button>
      {other && value === "Other" && (
        <input
          maxLength={70}
          aria-label={other}
          placeholder={other}
          value={custom || ""}
          onChange={(e) => onCustom(e.target.value)}
        />
      )}
      {error && <small className="invalid">{error}</small>}
      <dialog ref={ref} aria-label={label} onKeyDown={keys}>
        <div className="flex justify-between gap-2">
          <h3>{label}</h3>
          <button aria-label="Close menu" onClick={() => ref.current.close()}>
            <X />
          </button>
        </div>
        <input
          type="search"
          placeholder={placeholder}
          aria-label={"Search " + label}
          value={q}
          onChange={(e) => {
            query(e.target.value);
            more(100);
            ref.current.querySelector(".options").scrollTop = 0;
          }}
        />
        <div className="options">
          {hits.slice(0, limit).map(([v, n, g], i) => (
            <React.Fragment key={v}>
              {g && hits[i - 1]?.[2] !== g && <small>{g}</small>}
              <button
                className="pick"
                aria-pressed={value === v}
                onClick={() => pick(v)}
              >
                {n}
              </button>
            </React.Fragment>
          ))}
          {!hits.length && <p>No options found</p>}
          {hits.length > limit && (
            <button className="pick link" onClick={() => more(limit + 100)}>
              Show more
            </button>
          )}
        </div>
        <div className="flex justify-between gap-3 pt-3">
          <button className="link" onClick={() => pick("")}>
            {label.includes("*") ? "Clear selection" : placeholder}
          </button>
          {other && (
            <button
              className="secondary pickOther"
              onClick={() => pick("Other")}
            >
              Other
            </button>
          )}
        </div>
      </dialog>
    </div>
  );
}
export function Filters({ live, jobs, country, f, change }) {
  const [cities, set] = useState([]);
  useEffect(() => {
    let active = true;
    set([]);
    if (country === "ALL") return;
    fetch("/cities/" + country + ".json")
      .then((r) => r.json())
      .then((v) => {
        if (active) set(v);
      })
      .catch(() => {});
    return () => {
      active = false;
    };
  }, [country]);
  const allCompanies = useMemo(
    () =>
      unique([
        ...new Map(
          [...jobs.map((j) => j.company), ...catalog.companies]
            .filter(Boolean)
            .map((v) => [companyKey(v), v]),
        ).values(),
      ]),
    [jobs],
  );
  const companies = allCompanies;
  const locations = useMemo(
    () => [
      "Remote",
      ...unique(
        [...cities, ...jobs.map((j) => j.location?.split(",")[0])].map(
          cityName,
        ),
      ).filter((v) => v !== "Remote"),
    ],
    [cities, jobs],
  );
  return [
    ["company", "Company", companies, "All Companies"],
    ["location", "Location", locations, "All Locations"],
  ].map(([k, label, items, placeholder]) => (
    <Choice
      key={k}
      {...{ label, items, placeholder }}
      value={f[k]}
      on={(v) => change({ ...f, [k]: v, [k + "Text"]: "" })}
      other={k === "company" ? "Enter company name" : "Enter location"}
      custom={f[k + "Text"]}
      onCustom={(v) => change({ ...f, [k + "Text"]: v })}
    />
  ));
}
