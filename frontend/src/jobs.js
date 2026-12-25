export const bands = ["Excellent", "Good", "Moderate", "Low", "Poor"];
export function band(n) {
  return n == null
    ? "Unrated"
    : bands[n >= 85 ? 0 : n >= 70 ? 1 : n >= 50 ? 2 : n >= 30 ? 3 : 4];
}
export function money(j) {
  return j.low == null && j.high == null
    ? "Not disclosed"
    : (j.currency && j.currency !== "INR" ? j.currency + " " : "₹") +
        (j.low == null
          ? "up to " + j.high
          : j.low + (j.high == null ? "+" : "–" + j.high)) +
        (j.currency && j.currency !== "INR" ? " / year" : " LPA");
}
export function years(j) {
  return j.min == null && j.max == null
    ? "Experience not specified"
    : (j.min ?? 0) + (j.max == null ? "+" : "–" + j.max) + " yrs";
}
export function age(n) {
  return n == null ? "Date unknown" : !n ? "Today" : n + "d ago";
}
export const categories = [
  "Software",
  "Web",
  "Embedded",
  "VLSI",
  "Electronics",
  "IoT",
  "AI",
  "Data",
  "Cloud",
  "Networking",
  "Testing",
  "Security",
];
export const fields = {
  name: "Full name",
  email: "Email",
  phone: "Phone",
  degree: "Degree",
  branch: "Branch",
  year: "Graduation year",
  cgpa: "Degree CGPA (0–10)",
  percent: "Degree percentage",
  backlogs: "Backlogs",
  experience: "Years of experience",
};
export const sections = {
  summary: "Summary",
  education: "Education",
  projects: "Projects",
  work: "Work experience",
  internships: "Internships",
  certifications: "Certifications",
};
export function selectJobs(jobs, f, sort, fresh = false) {
  const arr = jobs.filter((j) => {
    if (f.country && f.country !== "ALL" && j.market !== f.country)
      return false;
    if (fresh && (j.senior || (j.min !== 0 && !(j.min == null && j.starter))))
      return false;
    if (f.source && j.source !== f.source) return false;
    if (
      f.location === "Remote"
        ? j.mode !== "Remote"
        : f.location &&
          !String(j.location || "")
            .split(",")
            .some(
              (t) =>
                cityName(t).toLowerCase() ===
                cityName(f.location).toLowerCase(),
            )
    )
      return false;
    if (!overlap(j, f.salary)) return false;
    if (
      f.company &&
      !companyKey(j.canonicalCompany || j.company).includes(
        companyKey(f.company),
      ) &&
      !companyKey(j.company).includes(companyKey(f.company))
    )
      return false;
    for (const k of ["title"])
      if (
        f[k] &&
        !String(j[k] || "")
          .toLowerCase()
          .includes(f[k].trim().toLowerCase())
      )
        return false;
    for (const k of ["mode", "kind", "eligibility", "category"])
      if (f[k] && j[k] !== f[k]) return false;
    if (f.days && (j.age == null || j.age >= Number(f.days))) return false;
    if (f.score && (j.score ?? -1) < Number(f.score)) return false;
    if (f.exp) {
      if (j.min == null && j.max == null) return false;
      const [a, b] = f.exp.split("–").map(Number);
      if (
        f.exp === "Fresher"
          ? j.min !== 0 || j.senior
          : f.exp === "5+"
            ? (j.max ?? 99) < 5
            : (j.min ?? 0) > b || (j.max ?? 99) < a
      )
        return false;
    }
    return true;
  });
  const sorters = {
    "Top companies first": (j) => -tier(j),
    "Preferences first": (j) => -(j.priority || 0),
    "Highest match": (j) => -(j.score ?? -1),
    "Highest Match": (j) => -(j.score ?? -1),
    Newest: (j) => j.age ?? 99999,
    "Highest salary": (j) => -(j.high ?? j.low ?? -1),
    "Least experience": (j) => j.min ?? 999,
  };
  if (sorters[sort])
    arr.sort(
      (a, b) =>
        sorters[sort](a) - sorters[sort](b) ||
        (b.score ?? -1) - (a.score ?? -1) ||
        tier(b) - tier(a) ||
        (a.boardRank ?? 8) - (b.boardRank ?? 8) ||
        (b.eligibility === "Eligible") - (a.eligibility === "Eligible") ||
        (b.priority || 0) - (a.priority || 0) ||
        (a.age ?? 99999) - (b.age ?? 99999),
    );
  return arr;
}
export const autoRole = "Automatically recommend based on resume";
export const aliases = {
  bangalore: "Bengaluru",
  gurgaon: "Gurugram",
  rajahmundry: "Rajamahendravaram",
  bombay: "Mumbai",
  madras: "Chennai",
  bengaluru: "Bengaluru",
  bengalūru: "Bengaluru",
  mysore: "Mysuru",
  calcutta: "Kolkata",
  cochin: "Kochi",
};
export const cityName = (v) =>
  aliases[v?.trim().toLowerCase()] || v?.trim() || "";
export const salaries = [
  "Any Salary",
  ...[
    "0–2",
    "2–4",
    "4–6",
    "6–8",
    "8–10",
    "10–12",
    "12–15",
    "15–20",
    "20–30",
    "30–50",
    "50+",
  ].map((x) => x + " LPA"),
  "Not Disclosed",
];
export function overlap(j, s) {
  if (!s || s === "Any Salary") return true;
  const empty = j.low == null && j.high == null;
  if (s === "Not Disclosed") return empty;
  if (empty) return false;
  if (s === "Disclosed") return true;
  if (j.currency && j.currency !== "INR") return false;
  const [a, b = Infinity] = s
    .replace(" LPA", "")
    .replace("+", "")
    .split("–")
    .map(Number);
  return (j.low ?? 0) < b && (j.high ?? Infinity) >= a;
}
export function validate(p) {
  const e = {};
  for (const [k, n] of Object.entries(fields))
    if (!String(p[k] ?? "").trim()) e[k] = "Enter " + n.toLowerCase() + ".";
  if (!/\p{L}/u.test(p.name || "")) e.name = "Enter your full name.";
  if (!/^[^\s@]+@[^\s@.]+(?:\.[^\s@.]+)+$/.test(p.email?.trim() || ""))
    e.email = "Enter a valid email address.";
  if (
    !/^\+?[\d ().-]+$/.test(p.phone?.trim() || "") ||
    !/^\d{7,15}$/.test((p.phone || "").replace(/\D/g, ""))
  )
    e.phone = "Use 7 to 15 digits, including your country code if needed.";
  if (!/^[12]\d{3}$/.test(p.year)) e.year = "Use a four-digit graduation year.";
  for (const [k, max] of [
    ["cgpa", 10],
    ["percent", 100],
    ["experience", Infinity],
  ]) {
    if (k !== "experience" && p[k] === "N/A") continue;
    if (!/^\d+(\.\d+)?$/.test(p[k]) || Number(p[k]) > max)
      e[k] =
        k === "experience"
          ? "Enter zero or more years."
          : "Enter 0 to " + max + " or select Not Applicable.";
  }
  if (!/^\d+$/.test(p.backlogs))
    e.backlogs = "Enter zero or a positive whole number.";
  if (![...p.skills, ...(p.projectSkills || [])].some((s) => s.trim()))
    e.skills = "Confirm at least one technical skill.";
  if (p.defaults?.length && !p.verified)
    e.verified = "Check your default values before continuing.";

  return e;
}

export function companyKey(v = "") {
  const name = v
    .toLowerCase()
    .replace(
      /\b(?:pvt|private|ltd|limited|incorporated|inc|llc|corp|corporation)\b/g,
      "",
    )
    .replace(/[\s.,-]/g, "");
  return (
    {
      tataconsultancyservices: "tcs",
      hcltechnologies: "hcltech",
      internationalbusinessmachines: "ibm",
    }[name] || name
  );
}

export function skillBase(s) {
  return s
    .trim()
    .replace(
      /\s*\(\s*(?:basics?|beginner|intermediate|advanced|proficient|expert|novice)\s*\)$/i,
      "",
    )
    .trim()
    .replace(/^core java$/i, "Java")
    .toLowerCase();
}
export function criteria(f, location) {
  const val = (k) => (f[k] === "Other" ? f[k + "Text"] : f[k])?.trim() || "";
  return {
    location,
    role: val("title"),
    company: val("company"),
    town: val("location"),
    experienced: false,
  };
}
const clean = (s) =>
  String(s ?? "")
    .trim()
    .toLowerCase()
    .replace(/\s+/g, " ");
const source = (j) => clean(j.source || j.provider);
const company = (j) => companyKey(j.canonicalCompany || j.company);
export function mergeJobs(old, added) {
  const seen = new Set();
  return [...old, ...added].filter((j) => {
    const base = JSON.stringify([
      source(j),
      company(j),
      clean(j.location),
      j.market,
    ]);
    const ids = [];
    if (j.id) ids.push(base + "id:" + j.id);
    if (j.url) ids.push(base + "url:" + j.url.split("#")[0]);
    const duplicate = ids.some((k) => seen.has(k));
    ids.forEach((k) => seen.add(k));
    return !duplicate;
  });
}
function tier(j) {
  return j.priorityListing
    ? 3
    : j.topCompany
      ? 2
      : ["LinkedIn", "Unstop"].includes(j.source)
        ? 1
        : 0;
}
// Select after applying the user's filters. Preserve their requested sort order.
export function preferred(jobs) {
  const primary = jobs.filter((j) => j.priorityListing);
  if (primary.length >= 20) return primary;
  if (jobs.length <= 20) return jobs;
  const keep = new Set(
    [...jobs]
      .sort((a, b) => tier(b) - tier(a) || (b.score ?? -1) - (a.score ?? -1))
      .slice(0, 20),
  );
  return jobs.filter((j) => keep.has(j));
}
// Group likely reposts one-to-one across boards. Never merge separate IDs on one board.
export function demand(jobs) {
  const groups = new Map(),
    counts = new Map();
  let total = 0,
    known = 0;
  for (const j of jobs) {
    const key = JSON.stringify([
      company(j),
      clean(j.title),
      clean(j.location),
      j.market,
    ]);
    const candidates = groups.get(key) || [];
    const same = candidates.find(
      (g) =>
        !g.boards.has(source(j)) &&
        company(j) &&
        ((j.id && g.ids.has(j.id)) ||
          (j.url && g.urls.has(j.url)) ||
          (clean(j.description) && g.descriptions.has(clean(j.description))) ||
          (j.required?.length &&
            g.sets.has(j.required.map(skillBase).sort().join("|")))),
    );
    const g = same || {
      boards: new Set(),
      ids: new Set(),
      urls: new Set(),
      descriptions: new Set(),
      sets: new Set(),
      skills: new Map(),
    };
    if (!same) {
      candidates.push(g);
      groups.set(key, candidates);
      total++;
    }
    g.boards.add(source(j));
    g.ids.add(j.id);
    g.urls.add(j.url);
    g.descriptions.add(clean(j.description));
    g.sets.add((j.required || []).map(skillBase).sort().join("|"));
    for (const s of j.missing || []) g.skills.set(skillBase(s), s);
  }
  for (const group of groups.values())
    for (const g of group) {
      if ([...g.sets].some(Boolean)) known++;
      for (const [key, name] of g.skills)
        counts.set(key, { name, count: (counts.get(key)?.count || 0) + 1 });
    }
  const items = Array.from(counts.values())
    .map((x) => ({
      ...x,
      percent: Math.round((x.count * 100) / total),
      priority:
        x.count / total >= 0.5
          ? "High"
          : x.count / total >= 0.25
            ? "Medium"
            : "Low",
    }))
    .sort((a, b) => b.count - a.count || a.name.localeCompare(b.name));
  return { items, total, known };
}
