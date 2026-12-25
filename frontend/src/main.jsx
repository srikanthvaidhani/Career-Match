import { persist, restore } from "./session";
import { Demand, Simulator } from "./Insights";
import { preferred } from "./jobs";
import catalog from "./catalog.json";
import { Choice, Filters, countries, regionList } from "./Choices";
import { Advice } from "./Advice";
import { validate, salaries, skillBase, criteria, mergeJobs } from "./jobs";
import skillNames from "./skillNames.json";
function skillKey(s) {
  return skillNames[skillBase(s)] || skillBase(s);
}
import React, { useState as state, useEffect, useRef } from "react";
import { createRoot } from "react-dom/client";
import { HashRouter, useNavigate, useLocation } from "react-router-dom";
import {
  Sun,
  Moon,
  ArrowRight,
  ArrowLeft,
  UploadCloud,
  FileText,
  Search,
  ShieldCheck,
  ScanLine,
  ListFilter,
  X,
  MapPin,
  BriefcaseBusiness,
  Wallet,
  Clock3,
  SlidersHorizontal,
  ExternalLink,
  ArrowUpRight,
  PenLine,
  Globe2,
  FlaskConical,
  ChevronRight,
} from "lucide-react";
import "@fontsource-variable/inter/index.css";
import "./style.css";
import {
  categories,
  selectJobs,
  fields,
  sections,
  age,
  years,
  money,
  band,
} from "./jobs";
const cx = "flex items-center gap-2";
function Input({ name, value, on, options, ...rest }) {
  const props = {
    value: options && value === options[0] ? "" : (value ?? ""),
    onChange: (e) => on(e.target.value),
    ...rest,
  };
  return (
    <label>
      {name}
      {options ? (
        <select {...props}>
          {options.map((o, i) => (
            <option key={o} value={i ? o : ""}>
              {o}
            </option>
          ))}
        </select>
      ) : (
        <input {...props} />
      )}
    </label>
  );
}
async function api(path, body) {
  const file = body instanceof FormData;
  const res = await fetch(
    "/api/" + path,
    body
      ? {
          method: "POST",
          body: file ? body : JSON.stringify(body),
          headers: file ? {} : { "Content-Type": "application/json" },
        }
      : {},
  );
  const data = await res.json();
  if (!res.ok)
    throw Error(data.message || "Check your file and profile details.");
  return data;
}
function Chips({ items, on, tone = "" }) {
  return (
    <div className="flex flex-wrap gap-2 my-2">
      {items.map((s) =>
        on ? (
          <button className="chip" key={s} onClick={() => on(s)}>
            {s} <X size={13} />
          </button>
        ) : (
          <span className={"chip " + tone} key={s}>
            {s}
          </span>
        ),
      )}
    </div>
  );
}
function extraSkills(p) {
  const listed = new Set(p.skills.map(skillKey));
  return (p.projectSkills || []).filter((s) => !listed.has(skillKey(s)));
}
function included(p) {
  return extraSkills(p).filter((s) => !p.excluded?.includes(s));
}
function skillCount(p) {
  return new Set([...p.skills, ...included(p)].map(skillKey)).size;
}
function Startup() {
  const [boot, setBoot] = state(null);
  useEffect(() => {
    api("health")
      .then((health) => setBoot({ health, saved: restore(health.mode) }))
      .catch(() => setBoot({ failed: true }));
  }, []);
  if (!boot)
    return (
      <main className="wrap" role="status">
        Opening Career Match…
      </main>
    );
  if (boot.failed)
    return (
      <main className="wrap" role="alert">
        Start the Java server, then refresh this page.
      </main>
    );
  return <App {...boot} />;
}
function App({ health, saved }) {
  const [p, profile] = state(saved.p ?? null),
    [fileName, file] = state(saved.fileName ?? ""),
    [storageIssue, setStorageIssue] = state(false),
    [expanded, setExpanded] = state(saved.expanded ?? false),
    [selected, setSelected] = state(saved.selected ?? []),
    [jobs, setJobs] = state(saved.jobs ?? null),
    [job, choose] = state(saved.job ?? null),
    [busy, loading] = state(""),
    [error, fail] = state(""),
    [gathering, setGathering] = state(false),
    generation = useRef(0),
    [batch, batchSet] = state(saved.batch ?? null),
    cache = useRef(new Map()),
    [attempt, attempted] = state(saved.attempt ?? false),
    [edit, editing] = state(saved.edit ?? -1),
    [f, filters] = state(saved.f ?? {}),
    [sort, order] = state(saved.sort ?? "Highest Match"),
    [count, show] = state(saved.count ?? 8),
    [dark, theme] = state(() => {
      try {
        return localStorage.theme === "dark";
      } catch {
        return false;
      }
    }),
    [skill, enter] = state(saved.skill ?? ""),
    [drag, hover] = state(false);
  const live = true,
    upload = useRef(),
    position = useRef(saved.position ?? 0),
    initialView = useRef(true),
    navigate = useNavigate(),
    path = useLocation().pathname;
  const screen =
    job && path === "/analysis"
      ? "detail"
      : jobs && path === "/jobs"
        ? "jobs"
        : "home";
  useEffect(() => {
    document.documentElement.dataset.theme = dark ? "dark" : "light";
    try {
      localStorage.theme = dark ? "dark" : "light";
    } catch {}
  }, [dark]);
  React.useLayoutEffect(() => {
    if (initialView.current && saved.path === path) {
      document.querySelectorAll("main details").forEach((d, i) => {
        d.open = !!saved.panels?.[i];
      });
      window.scrollTo(0, saved.scroll || 0);
    } else window.scrollTo(0, screen === "jobs" ? position.current : 0);
    initialView.current = false;
  }, [screen]);
  React.useLayoutEffect(() => {
    function save() {
      const ok = persist({
        mode: health.mode,
        path,
        p,
        fileName,
        jobs,
        job,
        batch,
        attempt,
        edit,
        f,
        sort,
        count,
        skill,
        expanded,
        selected,
        position: screen === "jobs" ? window.scrollY : position.current,
        scroll: window.scrollY,
        panels: Array.from(
          document.querySelectorAll("main details"),
          (d) => d.open,
        ),
      });
      setStorageIssue(!ok && !!p);
    }
    save();
    window.addEventListener("pagehide", save);
    return () => window.removeEventListener("pagehide", save);
  }, [
    path,
    p,
    fileName,
    jobs,
    job,
    batch,
    attempt,
    edit,
    f,
    sort,
    count,
    skill,
    expanded,
    selected,
  ]);
  function go(path) {
    fail("");
    navigate(path);
  }
  function reset() {
    generation.current++;
    setGathering(false);
    cache.current.clear();
    batchSet(null);
    setJobs(null);
    choose(null);
    position.current = 0;
    show(8);
    filters({});
    go("/");
  }
  function clear() {
    persist({ p: null });
    setExpanded(false);
    setSelected([]);
    profile(null);
    file("");

    attempted(false);
    editing(-1);

    enter("");
    reset();
  }
  function update(k, v) {
    profile({
      ...p,
      [k]: v,
      ...(k === "projects"
        ? { projectSkills: [], scanning: !!v.trim(), scanError: false }
        : {}),
      ...(p.defaults?.includes(k) ? { verified: false } : {}),
    });
    generation.current++;
    setGathering(false);
    cache.current.clear();
    batchSet(null);
    setJobs(null);
    choose(null);
  }
  async function run(msg, fn) {
    if (busy) return;
    loading(msg);
    fail("");
    try {
      await fn();
    } catch (e) {
      fail(e.message);
      window.scrollTo(0, 0);
    } finally {
      loading("");
    }
  }
  function parse(input) {
    if (!input || busy) return;
    run("Reading your resume", async () => {
      if (
        !/\.(pdf|docx)$/i.test(input.name) ||
        !input.size ||
        input.size > 5242880
      )
        throw Error("Choose a PDF or DOCX file up to 5 MB.");
      const form = new FormData();
      form.append("file", input);
      const parsed = await api("parse", form);
      clear();
      profile(parsed);
      file(input.name);
    });
  }
  useEffect(() => {
    if (!p?.scanning) return;
    let current = true;
    const text = p.projects;
    const timer = setTimeout(async () => {
      try {
        const found = await api("project-skills", { projects: text });
        if (current)
          profile((old) =>
            old?.projects === text
              ? { ...old, projectSkills: found, scanning: false }
              : old,
          );
      } catch {
        if (current)
          profile((old) =>
            old?.projects === text
              ? { ...old, scanning: false, scanError: true }
              : old,
          );
      }
    }, 350);
    return () => {
      current = false;
      clearTimeout(timer);
    };
  }, [p?.projects, p?.scanning]);
  const errors = p ? validate({ ...p, projectSkills: included(p) }) : {};
  if (p?.scanning) errors.skills = "Checking project skills…";
  if (edit !== -1) errors.skills = "Save or cancel your skill change first.";
  const err = (k) => attempt && errors[k];

  const startCountry = "IN";
  function plan(filters = {}, market = startCountry) {
    return [criteria(filters, live ? market : "IN")];
  }
  function search(action = "initial", market, page) {
    const initial = action === "initial",
      paging = !!page;
    const requests = paging ? [page.params] : plan(initial ? {} : f, market);
    attempted(true);
    if (Object.keys(errors).length) {
      requestAnimationFrame(() =>
        document
          .querySelector("[aria-invalid=true]")
          ?.scrollIntoView({ block: "center" }),
      );
      return;
    }
    run(
      live ? "Searching live openings" : "Matching your profile",
      async () => {
        const {
          name,
          email,
          phone,
          original,
          projects,
          excluded,
          scanning,
          scanError,
          summary,
          work,
          education,
          internships,
          certifications,
          ...data
        } = p;
        data.projectSkills = included(p);

        const serial = ++generation.current;
        setGathering(false);
        const entries = [];
        let message = "";
        for (const params of requests) {
          const key = JSON.stringify(params);
          const cached = cache.current.get(key);
          if (!paging && cached) {
            entries.push(cached);
            continue;
          }
          try {
            const res = await api("search", {
              profile: data,
              live,
              ...params,
              cursor: page?.cursor || "",
            });
            if (res.partial)
              message =
                "Some sources are unavailable. Showing the jobs we could find.";
            const rows = mergeJobs(
              paging ? page.jobs : [],
              res.jobs.map((j) => ({ ...j, market: params.location })),
            );
            const entry = { ...res, jobs: rows, params };
            if (cache.current.size >= 30 && !cached)
              cache.current.delete(cache.current.keys().next().value);
            cache.current.set(key, entry);
            entries.push(entry);
          } catch (e) {
            if (!entries.length) throw e;
            message = "Some searches could not finish. " + e.message;
            break;
          }
        }
        batchSet(
          paging ? batch.map((x) => (x === page ? entries[0] : x)) : entries,
        );
        setJobs(
          mergeJobs(
            initial ? [] : jobs,
            entries.flatMap((x) => x.jobs),
          ),
        );
        if (initial) {
          filters({});
          order("Highest Match");
        }
        if (!paging) {
          position.current = 0;
          window.scrollTo(0, 0);
          show(8);
        } else {
          show(count + 10);
          position.current = 0;
          window.scrollTo(0, 0);
        }
        choose(null);
        go("/jobs");
        if (message) fail(message);
        const entry = entries[0];
        if (
          live &&
          !paging &&
          entry.progressive &&
          entry.cursor &&
          !entry.finished
        ) {
          setGathering(true);
          async function expand() {
            let current = entry;
            const key = JSON.stringify(entry.params);
            try {
              for (
                let round = 1;
                round < 6 &&
                current.cursor &&
                current.jobs.filter((j) => j.priorityListing).length < 75;
                round++
              ) {
                if (generation.current !== serial) return;
                const next = await api("search", {
                  profile: data,
                  live: true,
                  ...current.params,
                  cursor: current.cursor,
                });
                if (generation.current !== serial) return;
                current = {
                  ...next,
                  params: entry.params,
                  jobs: mergeJobs(
                    current.jobs,
                    next.jobs.map((j) => ({
                      ...j,
                      market: entry.params.location,
                    })),
                  ),
                };
                cache.current.set(key, current);
                batchSet([current]);
                setJobs((old) => mergeJobs(old || [], current.jobs));
                if (next.partial)
                  fail(
                    "Some sources were unavailable. Other results are still shown.",
                  );
              }
              cache.current.set(key, { ...current, finished: true });
            } catch {
              if (generation.current === serial)
                fail(
                  "Some sources are unavailable. The results already loaded are still here.",
                );
            } finally {
              if (generation.current === serial) setGathering(false);
            }
          }
          expand();
        }
      },
    );
  }
  function add() {
    const v = skill.trim();
    if (!v) return;
    const items = p.skills.filter((_, i) => i !== edit);
    if (!items.some((s) => skillKey(s) === skillKey(v)))
      items.splice(edit < 0 ? items.length : edit, 0, v);
    update("skills", items);
    editing(-1);
    enter("");
  }
  const picker = (
    <input
      ref={upload}
      type="file"
      hidden
      accept=".pdf,.docx"
      onChange={(e) => {
        parse(e.target.files[0]);
        e.target.value = "";
      }}
    />
  );
  const home = (
    <>
      {!p ? (
        <div className="hero text-center">
          <h1>
            Find jobs that <em>fit you.</em>
          </h1>
          <p className="intro">
            Upload your resume to see your strongest matches,
            <br className="hidden sm:block" /> spot missing skills and tailor
            your application.
          </p>
          <div className="panel uploader">
            <div
              className={"drop " + (drag ? "drag" : "")}
              onDragOver={(e) => {
                e.preventDefault();
                hover(true);
              }}
              onDragLeave={() => hover(false)}
              onDrop={(e) => {
                e.preventDefault();
                hover(false);
                parse(e.dataTransfer.files[0]);
              }}
            >
              <div className="fileicon">
                <FileText size={32} />
                <i>
                  <ArrowUpRight size={14} />
                </i>
              </div>
              <h2>Drop your resume here</h2>
              <p>PDF or DOCX · Up to 5 MB</p>
              <button
                className="primary"
                onClick={() => upload.current.click()}
              >
                <UploadCloud /> Browse files
              </button>
            </div>
            <div className="flex justify-center gap-2 items-center text-xs muted mt-4">
              <ShieldCheck size={16} />
              Saved in this tab until you clear your résumé or close the tab.
            </div>
          </div>
          <div className="steps">
            {[
              [ScanLine, "Review your skills", "Correct anything we missed."],
              [ListFilter, "Find your matches", "See how each role scores."],
              [PenLine, "Tailor your resume", "Get tips for each role."],
            ].map(([Icon, title, sub], i) => (
              <div className={cx} key={title}>
                <span className="tile">
                  <Icon />
                </span>
                <div>
                  <strong>{title}</strong>
                  <p>{sub}</p>
                </div>
              </div>
            ))}
          </div>
        </div>
      ) : (
        <div className="narrow">
          <div className="title">
            <h2>Review your profile</h2>
            <p>Check your details. Fields marked * are required.</p>
          </div>
          <div className="panel stack">
            <div className="flex gap-4 items-center flex-wrap">
              <FileText />
              <b className="grow">{fileName}</b>
              <button className="link" onClick={() => upload.current.click()}>
                Replace resume
              </button>
              <button onClick={clear}>Clear resume</button>
            </div>
            <details>
              <summary>View extracted text</summary>
              <pre>{p.original}</pre>
            </details>
            <div className="grid sm:grid-cols-2 gap-3">
              {Object.entries(fields).map(([k, n]) => (
                <div key={k}>
                  <Input
                    name={n + " *"}
                    value={p[k]}
                    disabled={p[k] === "N/A"}
                    aria-invalid={!!err(k)}
                    on={(v) => update(k, v)}
                    maxLength={120}
                  />
                  {["cgpa", "percent"].includes(k) && (
                    <label className="mt-2">
                      <input
                        type="checkbox"
                        checked={p[k] === "N/A"}
                        onChange={(e) =>
                          update(k, e.target.checked ? "N/A" : "")
                        }
                      />
                      Not Applicable
                    </label>
                  )}
                  {p.defaults?.includes(k) && (
                    <small>
                      {p[k] === "0"
                        ? "Defaulted to 0. Please verify."
                        : "Edited. Please verify."}
                    </small>
                  )}
                  {err(k) && <small className="invalid">{err(k)}</small>}
                </div>
              ))}
            </div>
            {p.defaults?.length > 0 && (
              <label>
                <input
                  type="checkbox"
                  aria-invalid={!!err("verified")}
                  checked={!!p.verified}
                  onChange={(e) => update("verified", e.target.checked)}
                />
                I checked my experience and backlogs. *
                {err("verified") && (
                  <small className="invalid">{err("verified")}</small>
                )}
              </label>
            )}
            <div>
              <h3>Skills Used for Matching * · {skillCount(p)}</h3>
              <p>
                {p.skills.length
                  ? "Technical skills · Select a skill to edit it."
                  : "No separate technical skills detected. Add skills below or review your project skills."}
              </p>
              <div className="flex gap-2 flex-wrap my-3">
                {p.skills.map((item, i) => (
                  <span className="chip" key={item}>
                    <button
                      onClick={() => {
                        editing(i);
                        enter(item);
                        document.getElementById("skill").focus();
                      }}
                    >
                      {item}
                    </button>
                    <button
                      aria-label={"Remove " + item}
                      onClick={() => {
                        editing(-1);
                        enter("");
                        update(
                          "skills",
                          p.skills.filter((x) => x !== item),
                        );
                      }}
                    >
                      <X size={14} />
                    </button>
                  </span>
                ))}
              </div>
              <div className={cx}>
                <input
                  id="skill"
                  aria-invalid={!!err("skills")}
                  aria-label="New skill"
                  maxLength={65}
                  placeholder="Add a skill"
                  value={skill}
                  onChange={(e) => enter(e.target.value)}
                  onKeyDown={(e) => {
                    if (e.key === "Enter") add();
                  }}
                />
                <button onClick={add} className="secondary shrink-0">
                  {edit < 0 ? "Add" : "Save"}
                </button>
                {edit >= 0 && (
                  <button
                    onClick={() => {
                      editing(-1);
                      enter("");
                    }}
                  >
                    Cancel
                  </button>
                )}
              </div>
              <div className="mt-4">
                <h4>Skills from projects · {included(p).length}</h4>
                {p.scanning ? (
                  <p role="status">Checking your project descriptions…</p>
                ) : p.scanError ? (
                  <p role="alert">
                    Project scan failed. Add skills manually or{" "}
                    <button
                      className="link"
                      onClick={() => update("projects", p.projects)}
                    >
                      retry
                    </button>
                    .
                  </p>
                ) : extraSkills(p).length ? (
                  <>
                    <p>
                      Keep the tools you used checked. Each skill counts once.
                    </p>
                    <div className="flex flex-wrap gap-2 my-3">
                      {extraSkills(p).map((s) => (
                        <label className="chip" key={s}>
                          <input
                            type="checkbox"
                            checked={!p.excluded?.includes(s)}
                            onChange={(e) =>
                              update(
                                "excluded",
                                e.target.checked
                                  ? (p.excluded || []).filter((x) => x !== s)
                                  : [...(p.excluded || []), s],
                              )
                            }
                          />{" "}
                          {s}
                        </label>
                      ))}
                    </div>
                  </>
                ) : (
                  <p>
                    No additional project skills detected. You can edit Projects
                    in the review section below.
                  </p>
                )}
              </div>
              {err("skills") && (
                <small className="invalid">{err("skills")}</small>
              )}
            </div>
            <details>
              <summary>Review experience, education and other sections</summary>
              {Object.entries(sections)

                .map(([k, v]) => (
                  <label key={k}>
                    {v}
                    <textarea
                      value={p[k]}
                      onChange={(e) => update(k, e.target.value)}
                    />
                  </label>
                ))}
            </details>
            <p>
              We’ll search LinkedIn and Unstop first, then add other fresher openings when needed.
            </p>
            <button
              className="primary w-full"
              disabled={!!busy || !!p.scanning || (live && !health.live)}
              onClick={() => search()}
            >
              <Search />
              Search for Jobs
            </button>
          </div>
        </div>
      )}
    </>
  );
  return (
    <>
      <header>
        <div className="wrap bar">
          <button className="brand" onClick={() => go("/")}>
            <img width="52" height="52" src="/graduate.png" alt="" />
            Career<span>Match</span>
          </button>
          <nav>
            <button
              className={screen === "home" ? "active" : ""}
              onClick={() => go("/")}
            >
              Home
            </button>
            <button
              className={screen !== "home" ? "active" : ""}
              onClick={() =>
                jobs
                  ? go("/jobs")
                  : p
                    ? document.querySelector(".primary")?.scrollIntoView()
                    : upload.current?.click()
              }
            >
              Find jobs
            </button>
          </nav>
          <button
            className="round"
            aria-label="Toggle theme"
            onClick={() => theme(!dark)}
          >
            {dark ? <Sun /> : <Moon />}
          </button>
        </div>
      </header>
      <main className="wrap">
        {picker}
        {storageIssue && (
          <div className="notice" role="alert">
            This tab could not save your changes. Refreshing may clear your
            work.
          </div>
        )}
        {live && health.ready && !health.live && (
          <div className="notice">Live search is temporarily unavailable.</div>
        )}
        {error && (
          <div className="notice" role="alert">
            {error} <button onClick={() => fail("")}>Dismiss</button>
          </div>
        )}
        {busy && (
          <div className="loading" role="status">
            <div className="panel">
              <div className="spinner" />
              {busy}…<div className="skeleton" />
            </div>
          </div>
        )}
        {screen === "home" ? (
          home
        ) : screen === "jobs" ? (
          <Results
            {...{
              expanded,
              setExpanded,
              p,
              jobs,
              country: "IN",
              live,
              f,
              sort,
              order,
              count,
              show,
              batch,
              gathering,
              plan,
              search,
              go,
            }}
            change={(v) => {
              filters(v);
              show(8);
              position.current = 0;
            }}
            open={(j) => {
              position.current = window.scrollY;
              setSelected([]);
              choose(j);
              go("/analysis");
            }}
          />
        ) : (
          <Detail
            selected={selected}
            setSelected={setSelected}
            j={job}
            p={p}
            go={go}
          />
        )}
      </main>
      <footer>
        Career Match <span>·</span>{" "}
        Fresher opportunities
      </footer>
    </>
  );
}
const definitions = {
  company: ["Company"],
  location: ["Location"],
  category: ["Field", "Any field", ...categories],

  mode: ["Work mode", "All modes", "Remote", "Hybrid", "On-site"],
  kind: [
    "Job type",
    "All types",
    "Internship",
    "Full-time",
    "Part-time",
    "Contract",
  ],
  days: ["Posted within · days", "Any date", "1", "3", "7", "30"],
  score: ["Minimum match %", "Any score", "30", "50", "70", "85"],
  eligibility: [
    "Eligibility",
    "Any status",
    "Eligible",
    "Not eligible",
    "Insufficient information",
  ],
  salary: ["Salary Range", ...salaries],
};
function Score({ j }) {
  return (
    <div className={"score " + band(j.score)}>
      <b>{j.score == null ? "—" : j.score + "%"}</b>
      <span>
        {band(j.score)}
        {j.score != null ? " match" : ""}
      </span>
    </div>
  );
}
function Card({ j }) {
  return (
    <>
      <div className="flex gap-3 items-start">
        <span className="avatar">
          {(j.company || "CM")
            .split(" ")
            .slice(0, 2)
            .map((x) => x[0])
            .join("")}
        </span>
        <div className="grow">
          <h3>{j.title}</h3>
          <p>
            {j.company || "Company unavailable"} · {j.kind || "Type unknown"}
          </p>
        </div>
        <Score j={j} />
      </div>
      <div className="facts">
        <span>
          <MapPin />
          {[j.location, countries[j.market]]
            .filter(Boolean)
            .filter((v, i, a) => a.indexOf(v) === i)
            .join(", ") || "Location not specified"}{" "}
          · {j.mode === "Unknown" ? "Work mode not specified" : j.mode}
        </span>
        <span>
          <Wallet />
          {j.low == null && j.high == null ? "Salary not disclosed" : money(j)}
        </span>
        <span>
          <BriefcaseBusiness />
          {years(j)}
        </span>
        <span>
          <Clock3 />
          {age(j.age)}
        </span>
      </div>
    </>
  );
}
function Results({
  expanded,
  setExpanded,
  country: initialCountry,
  p,
  jobs,
  live,
  f,
  sort,
  order,
  count,
  show,
  batch,
  gathering,
  plan,
  search,
  go,
  change,
  open,
}) {
  const country = f.country || initialCountry;
  const target = country === "ALL" ? batch[0].params.location : country;
  const pending = plan(f, target);

  const incomplete = ["company", "location"].some(
    (k) => f[k] === "Other" && !f[k + "Text"]?.trim(),
  );
  const same =
    JSON.stringify(pending) === JSON.stringify(batch.map((b) => b.params));
  const selected = (k) => (f[k] === "Other" ? f[k + "Text"] || "" : f[k]);
  const filtered = selectJobs(
      jobs,
      {
        ...f,
        country,
        company: selected("company"),
        location: selected("location"),
      },
      sort,
      true,
    ),
    [drawer, toggle] = state(false);
  const shortlist = live ? preferred(filtered) : filtered;
  const rows = expanded ? filtered : shortlist;
  const input = (k, n, opts) => (
    <Input
      name={n}
      key={k}
      options={opts?.length ? opts : undefined}
      value={f[k]}
      maxLength={70}
      type="search"
      placeholder={k === "title" ? "Search job titles" : "Any"}
      on={(v) => change({ ...f, [k]: v })}
    />
  );
  return (
    <>
      <div className="title flex justify-between items-center flex-wrap gap-3">
        <div>
          <h2>Your job matches</h2>
          <p>
            {p.name || "Your profile"} · {skillCount(p)} skills · {rows.length}{" "}
            of {jobs.length} retrieved roles
          </p>
        </div>
        <button className="secondary" onClick={() => go("/")}>
          <PenLine />
          Edit profile
        </button>
      </div>
      <div className="layout">
        <aside className="panel">
          <div className="flex justify-between">
            <button onClick={() => toggle(!drawer)}>
              <SlidersHorizontal />
              Filters
            </button>
            <button className="link" onClick={() => change({})}>
              Clear all
            </button>
          </div>
          <div className={(drawer ? "grid" : "hidden") + " lg:grid gap-3 mt-4"}>
            <Choice
              label="Country"
              region
              value={country}
              items={regionList}
              placeholder="Reset country"
              on={(v) =>
                change({
                  ...f,
                  country: v,
                  location: "",
                  locationText: "",
                  salary: "",
                })
              }
            />
            <Filters
              live={live}
              {...{
                jobs:
                  country === "ALL"
                    ? jobs
                    : jobs.filter((j) => j.market === country),
                country,
                f,
                change,
              }}
            />
            {live && !same && (
              <button
                className="primary"
                disabled={incomplete}
                onClick={() => {
                  toggle(false);
                  search("filters", target);
                }}
              >
                Search {countries[target]}
              </button>
            )}
            {Object.entries(definitions)
              .slice(2)
              .map(([k, [n, ...opts]]) =>
                input(
                  k,
                  n,
                  k === "salary" && country !== "IN"
                    ? ["Any Salary", "Disclosed", "Not Disclosed"]
                    : opts,
                ),
              )}
            <button className="primary lg:hidden" onClick={() => toggle(false)}>
              Show {rows.length} jobs
            </button>
          </div>
        </aside>
        <section>
          <div className="grid sm:grid-cols-[1fr_180px] gap-3 mb-3">
            {input("title", "Find a role")}
            <Input
              name="Sort by"
              value={sort}
              on={(v) => order(v || "Highest Match")}
              options={[
                "Highest Match",
                ...(live ? ["Top companies first"] : []),
                "Preferences first",
                "Newest",
                "Highest salary",
                "Least experience",
              ]}
            />
          </div>
          {Object.entries(f)
            .filter(([k, v]) => v && k !== "country" && !k.endsWith("Text"))
            .map(([k, v]) => (
              <button
                key={k}
                className="chip mb-3 mr-2"
                onClick={() =>
                  change(
                    k === "country"
                      ? {
                          ...f,
                          country: "",
                          location: "",
                          locationText: "",
                          salary: "",
                        }
                      : { ...f, [k]: "", [k + "Text"]: "" },
                  )
                }
              >
                {(k === "source"
                  ? "Job board"
                  : definitions[k]?.[0] || "Title") +
                  " · " +
                  (selected(k) || v)}
                <X />
              </button>
            ))}

          <div className="stack">
            {gathering && (
              <small role="status">
                Checking more sources… You can review these jobs now.
              </small>
            )}
            {shortlist.length < filtered.length && (
              <button
                className="link"
                onClick={() => {
                  setExpanded(!expanded);
                  show(8);
                }}
              >
                {expanded
                  ? "Back to recommendations"
                  : "Show all " + filtered.length + " matching jobs"}
              </button>
            )}
            <Demand jobs={rows} />
            {rows.slice(0, count).map((j, i) => (
              <article
                className="panel job"
                key={JSON.stringify([
                  j.market,
                  j.source,
                  j.id,
                  j.url,
                  j.company,
                  j.location,
                  i,
                ])}
                onClick={() => open(j)}
              >
                <Card j={j} />
                {!!j.warnings?.length && (
                  <span className="riskBadge">
                    ⚠ Potential risk · Verify before applying
                  </span>
                )}
                {live && (
                  <small>
                    {j.priorityListing && <strong>Priority · </strong>}
                    {j.source || j.provider || "Job listing"} ·{" "}
                    {j.min === 0
                      ? "Open to freshers"
                      : "Entry-level listing · Check requirements"}
                  </small>
                )}
                <Chips items={j.matched.slice(0, 5)} tone="good" />
                <div className="flex justify-between items-center gap-2 mt-4">
                  <small>Eligibility · {j.eligibility}</small>
                  <button className="link">
                    View details <ChevronRight />
                  </button>
                </div>
              </article>
            ))}
            {!rows.length && !gathering && (
              <div className="panel stack">
                <h3>
                  {live ? "No matching fresher roles" : "No matching roles"}
                </h3>
                <p>
                  {live && !same
                    ? "Open Filters and use Search to fetch new listings, or broaden your filters."
                    : "Try a broader job title or location."}
                </p>
                <button className="secondary" onClick={() => change({})}>
                  Reset filters
                </button>
              </div>
            )}
            {rows.length > count ? (
              <button className="secondary" onClick={() => show(count + 8)}>
                Load more jobs
              </button>
            ) : (
              live &&
              same &&
              !gathering &&
              batch
                .filter((x) => x.cursor)
                .map((x) => (
                  <button
                    key={x.role}
                    className="secondary"
                    onClick={() => search("next", target, x)}
                  >
                    Find more jobs
                  </button>
                ))
            )}
          </div>
        </section>
      </div>
    </>
  );
}
function Detail({ j, p, go, selected, setSelected }) {
  const flagged = !!j.warnings?.length;
  const warning = useRef();
  const [dest, setDest] = state("");
  const prompt = (url) => {
    setDest(url);
    warning.current.showModal();
  };
  const apply = j.url ? (
    flagged ? (
      <button className="primary" onClick={() => prompt(j.url)}>
        Apply Now <ExternalLink />
      </button>
    ) : (
      <a
        className="primary"
        href={j.url}
        target="_blank"
        rel="noopener noreferrer"
      >
        Apply Now <ExternalLink />
      </a>
    )
  ) : (
    <p>No application link was provided. Check the employer’s careers page.</p>
  );

  return (
    <div className="narrow stack">
      <button className="link" onClick={() => go("/jobs")}>
        <ArrowLeft />
        Back to results
      </button>
      <div className="panel">
        <Card j={j} />
        <p>
          {j.priorityListing && <strong>Priority · </strong>}
          {j.source || j.provider || "Job listing"} ·{" "}
          {j.deadline != null
            ? "Closes in " + j.deadline + " days"
            : "Deadline unknown"}{" "}
          · Verify availability at source
        </p>
      </div>
      <div className="panel stack">
        {flagged && (
          <section className="riskBox">
            <h3>⚠ Suspicious job warning</h3>
            <ul>
              {j.warnings.map((w) => (
                <li key={w}>{w}</li>
              ))}
            </ul>
            <p>
              These signs can have innocent explanations. Verify the vacancy on
              the employer’s official careers page. Never send payment or share
              an OTP.
            </p>
          </section>
        )}
        <h2>How well do you match?</h2>
        {j.score == null && (
          <p>There is too little information to give a reliable score.</p>
        )}
        <p>
          {j.required.length
            ? "You have " +
              j.matched.length +
              " of the " +
              j.required.length +
              " required skills."
            : "The listing does not clearly say which skills are required."}
        </p>
        <p>
          {j.min == null && j.max == null
            ? "The company has not specified years of experience."
            : j.min > +p.experience
              ? "This job needs " +
                Number((j.min - p.experience).toFixed(2)) +
                " more years of experience."
              : j.max != null && +p.experience > j.max
                ? "You have more experience than the stated range."
                : "Your experience fits the stated range."}
        </p>
        <p>
          {j.checks.some(
            (c) => c.label !== "experience" && c.label !== "seniority",
          )
            ? j.checks.some(
                (c) =>
                  !["experience", "seniority"].includes(c.label) &&
                  c.status !== "Pass",
              )
              ? "Check the education requirements below."
              : "You meet the listed education requirements."
            : "No clear education requirement was found."}
        </p>
        <small>
          This estimates how closely your profile fits the role. It cannot
          predict hiring decisions.
        </small>
      </div>
      <div className="panel stack">
        {[
          ["Company Required Skills", j.required, ""],
          ["Matched Skills", j.matched, "good"],
          ["Missing Skills", j.missing, "invalid"],
        ].map(([n, a, t]) => (
          <div key={n}>
            <h3>{n}</h3>
            {a.length ? (
              <Chips items={a} tone={t} />
            ) : (
              <p>
                {!j.required.length
                  ? "Requirements unclear"
                  : n === "Missing Skills"
                    ? "Great! Your resume includes all identified required skills."
                    : "No confirmed matches."}
              </p>
            )}
          </div>
        ))}
      </div>
      <Simulator job={j} selected={selected} set={setSelected} />
      <div className="panel stack">
        <h2>Eligibility · {j.eligibility}</h2>
        {j.checks.length ? (
          <div className="overflow-x-auto">
            <table>
              <thead>
                <tr>
                  {["Criterion", "Profile", "Required", "Status"].map((h) => (
                    <th key={h}>{h}</th>
                  ))}
                </tr>
              </thead>
              <tbody>
                {j.checks.map((r) => (
                  <tr key={r.label}>
                    <td>{r.label}</td>
                    <td>{r.actual || "Unknown"}</td>
                    <td>{r.need}</td>
                    <td>{r.status}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : (
          <p>No structured criteria available. Review the full listing.</p>
        )}
        <p>Only explicit, recognised criteria are checked.</p>
      </div>
      <div className="panel stack">
        <h2>About the role</h2>
        <p className="whitespace-pre-line">
          {j.description || "Description unavailable"}
        </p>
        {j.responsibilities && (
          <>
            <h3>Responsibilities</h3>
            <p className="whitespace-pre-line">{j.responsibilities}</p>
          </>
        )}{" "}
      </div>
      {j.portals?.some((o) => o.url !== j.url) && (
        <div className="panel stack">
          <h3>Other places to apply</h3>
          {j.portals
            .filter((o) => o.url !== j.url)
            .map((o) =>
              flagged ? (
                <button
                  className="link"
                  key={o.url}
                  onClick={() => prompt(o.url)}
                >
                  {o.name}
                  <ExternalLink />
                </button>
              ) : (
                <a
                  key={o.url}
                  href={o.url}
                  className="link"
                  target="_blank"
                  rel="noopener noreferrer"
                >
                  {o.name}
                  <ExternalLink />
                </a>
              ),
            )}
        </div>
      )}
      <Advice {...{ p, j, apply }} />
      <dialog ref={warning} aria-labelledby="riskHeading">
        <div className="stack">
          <h2 id="riskHeading">Verify before applying</h2>
          <p>{j.warnings?.join(" ")}</p>
          <p>
            {dest
              ? "You’re about to open " + new URL(dest).hostname + "."
              : "This is a simulated application."}{" "}
            Verify the employer first.
          </p>
          <div className="flex gap-3 flex-wrap">
            <button className="primary" onClick={() => warning.current.close()}>
              Go Back
            </button>
            {dest && (
              <a
                className="secondary"
                target="_blank"
                rel="noopener noreferrer"
                href={dest}
                onClick={() => warning.current.close()}
              >
                Continue Anyway
              </a>
            )}
          </div>
        </div>
      </dialog>
    </div>
  );
}
createRoot(document.getElementById("root")).render(
  <HashRouter>
    <Startup />
  </HashRouter>,
);
