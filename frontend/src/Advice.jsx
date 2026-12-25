import React, { useState } from "react";
import { Copy, ExternalLink } from "lucide-react";
export function Advice({ j, p, apply }) {
  const [status, set] = useState("");
  const focus = j.matched.slice(0, 4).join(", ");
  const missing = j.missing.slice(0, 3).join(", ");
  const projects = (p.projects || "")
    .split("\n")
    .map((x) => x.trim())
    .filter(Boolean);
  const relevance = (line) =>
    j.matched.filter((s) => line.toLowerCase().includes(s.toLowerCase()))
      .length;
  const project = projects.sort((a, b) => relevance(b) - relevance(a))[0];
  const advice = [
    [
      "Summary",
      (p.summary
        ? "Shorten your opening to one sentence. "
        : "Start with one sentence. ") +
        "Try “" +
        p.degree +
        " candidate in " +
        p.branch +
        " seeking a " +
        j.title +
        " role" +
        (focus ? ", with skills in " + focus : "") +
        ".”",
    ],
    [
      "Skills",
      focus
        ? "Put " +
          focus +
          " first for " +
          (j.company || "this employer") +
          ". Use these terms in examples where you actually applied them."
        : "Check the full listing for relevant keywords. Keep only skills you can demonstrate.",
    ],
    ...(missing
      ? [
          [
            "Skill gaps",
            "Check whether you already know " +
              missing +
              ". Add only skills you can explain. Otherwise, practise " +
              j.missing[0] +
              " in a small project before listing it.",
          ],
        ]
      : []),
    [
      "Project evidence",
      project
        ? (relevance(project)
            ? "Lead with this example. "
            : "Check this example for relevance. ") +
          "Before — “" +
          project.slice(0, 155) +
          "”\nSuggested structure — “" +
          project.slice(0, 155).replace(/\.$/, "") +
          " — I [specific contribution] and verified [actual outcome].” Replace the brackets with facts."
        : "Choose a project that shows " +
          (focus || "a requirement of this role") +
          ". Describe your part and include a link if available.",
    ],
    [
      "Experience",
      +p.experience === 0
        ? "Lead with academic work" +
          (p.internships
            ? " and your internship. Explain what you delivered during it."
            : ". Keep internships separate from full-time work.")
        : (p.work
            ? "Start with your most relevant responsibility"
            : "Add your role and dates") +
          " from your " +
          p.experience +
          " years of experience. Use a number only if you can verify it.",
    ],
    [
      "Education",
      "Show " +
        p.degree +
        ", " +
        p.branch +
        " and " +
        p.year +
        " together." +
        (j.checks.some((c) => c.status === "Fail" && c.label !== "experience")
          ? " Review the eligibility checks before applying."
          : "") +
        (p.certifications
          ? " Keep only certifications relevant to " + j.title + "."
          : ""),
    ],
    [
      "General formatting",
      "Use clear headings, a readable font, consistent dates and short bullets. Remove decorative graphics and check portfolio links." +
        (+p.experience === 0 ? " Aim for one page if practical." : ""),
    ],
  ];
  const text = advice
    .map(([title, body], i) => i + 1 + ". " + title + "\n" + body)
    .join("\n\n");
  return (
    <section className="panel stack">
      <h2>Tailor Your Application</h2>
      {advice.map(([title, body], i) => (
        <div key={title}>
          <h3>
            {i + 1}. {title}
          </h3>
          <p className="whitespace-pre-line">{body}</p>
        </div>
      ))}
      <p>
        Copy these recommendations and use Overleaf to update your resume.
        Overleaf needs internet access. Your file stays here.
      </p>
      <div className="flex flex-wrap gap-3">
        <button
          className="secondary"
          onClick={async () => {
            try {
              await navigator.clipboard.writeText(text);
              set("Copied all suggestions.");
            } catch {
              set("Select the text below and copy it manually.");
            }
          }}
        >
          <Copy />
          Copy All Suggestions
        </button>
        <a
          className="secondary"
          href="https://www.overleaf.com/"
          target="_blank"
          rel="noopener noreferrer"
        >
          <ExternalLink />
          Edit Resume on Overleaf
        </a>
        {apply}
      </div>
      {status && <p role="status">{status}</p>}
      {status.startsWith("Select") && (
        <textarea
          readOnly
          aria-label="Suggestions to copy"
          rows={7}
          onFocus={(e) => e.target.select()}
          value={text}
        />
      )}
    </section>
  );
}
