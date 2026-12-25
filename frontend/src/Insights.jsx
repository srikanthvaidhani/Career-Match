import React from "react";
import { demand } from "./jobs";
import { ChartNoAxesColumn, FlaskConical, ChevronDown } from "lucide-react";
export function Demand({ jobs }) {
  const { total, known, items } = demand(jobs);
  if (!total) return null;
  const top = items[0];
  return (
    <details className="insight panel">
      <summary>
        <ChartNoAxesColumn />
        Smart Skill Demand Analyser
        <ChevronDown />
      </summary>
      <div className="insightBody">
        {!top ? (
          <p>
            {known
              ? "No missing skills found in the listed requirements."
              : "These listings don’t specify enough required skills."}
          </p>
        ) : (
          <>
            <p>
              <strong>Learn {top.name} first.</strong> It’s missing from your
              profile and appears in {top.count} of {total} distinct roles in
              these results.
            </p>
            <div className="skillRows">
              {items.map((x) => (
                <div key={x.name}>
                  <div className="skillLine">
                    <strong>{x.name}</strong>
                    <span>
                      {x.count}/{total} · {x.percent}%
                    </span>
                    <small>{x.priority} priority</small>
                  </div>
                  <progress value={x.count} max={total} aria-label={x.name} />
                </div>
              ))}
            </div>
            <small>
              High starts at 50% and medium at 25%. These percentages reflect
              filtered results only. Likely reposts across platforms count once.
            </small>
          </>
        )}
        {known < total && (
          <small>
            {total - known} of {total} roles have no identified skill
            requirements.
          </small>
        )}
      </div>
    </details>
  );
}
export function Simulator({ job, selected, set }) {
  const score = job.projections?.[selected.length];
  return (
    <details className="insight panel">
      <summary>
        <FlaskConical />
        What-If Skill Simulator
        <ChevronDown />
      </summary>
      <div className="insightBody">
        {job.score == null || score == null ? (
          <p>Too few requirements to estimate a score for this role.</p>
        ) : (
          <>
            <div className="scorePair">
              <div>
                Current match<strong>{job.score}%</strong>
              </div>
              <div>
                Potential match<strong>{score}%</strong>
              </div>
            </div>
            {job.missing.length ? (
              <>
                <p>
                  Choose skills you plan to learn. Your resume and actual match
                  stay unchanged.
                </p>
                <div className="flex flex-wrap gap-2">
                  {job.missing.map((s) => (
                    <button
                      key={s}
                      aria-pressed={selected.includes(s)}
                      className="trial"
                      onClick={() =>
                        set(
                          selected.includes(s)
                            ? selected.filter((v) => v !== s)
                            : [...selected, s],
                        )
                      }
                    >
                      {selected.includes(s) ? "✓ " : "+ "}
                      {s}
                    </button>
                  ))}
                </div>
                <div className="skillLine">
                  <strong aria-live="polite">
                    +{score - job.score} percentage points
                  </strong>
                  <button
                    className="link"
                    disabled={!selected.length}
                    onClick={() => set([])}
                  >
                    Reset
                  </button>
                </div>
              </>
            ) : (
              <p>You already match all identified required skills.</p>
            )}
            <small>
              Experience and education stay fixed. This estimates skill fit and
              cannot predict shortlisting.
            </small>
          </>
        )}
      </div>
    </details>
  );
}
