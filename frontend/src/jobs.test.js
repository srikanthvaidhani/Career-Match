import { test } from "node:test";
import assert from "node:assert/strict";
import { selectJobs, band, money } from "./jobs.js";
const a = {
    title: "Java Developer",
    mode: "Hybrid",
    min: 0,
    max: 1,
    low: 3,
    high: 6,
    score: 70,
    age: 2,
  },
  b = { title: "Tester", min: 3, score: 90, age: 0 };
test("filters intersect", () => {
  assert.deepEqual(
    selectJobs(
      [a, b],
      { title: "java", mode: "Hybrid", exp: "Fresher", salary: "4–6 LPA" },
      "",
    ),
    [a],
  );
  assert.deepEqual(selectJobs([a, b], { days: 1, score: 85 }, ""), [b]);
  assert.deepEqual(selectJobs([a, b], { salary: "0–2 LPA" }, ""), []);
});
test("sort preserves original order", () => {
  const all = [a, b];
  assert.equal(selectJobs(all, {}, "Highest match")[0], b);
  assert.equal(selectJobs(all, {}, "Highest salary")[0], a);
  assert.equal(all[0], a);
});
test("unknown and boundaries", () => {
  assert.equal(band(null), "Unrated");
  assert.equal(band(85), "Excellent");
  assert.equal(band(49), "Low");
  assert.equal(money(b), "Not disclosed");
});
import { validate, overlap, cityName } from "./jobs.js";
const valid = {
  name: "A. Rao",
  email: "a@example.org",
  phone: "+1 202-555-0123",
  degree: "B.Tech",
  year: "2027",
  branch: "ECE",
  cgpa: "8.5",
  percent: "N/A",
  experience: "0",
  backlogs: "0",
  skills: ["Java"],
};
test("required data and alternatives", () => {
  const check = (p) => validate(p, "IN");
  assert.deepEqual(check(valid), {});
  for (const k of Object.keys(valid))
    assert.ok(check({ ...valid, [k]: k === "skills" ? [] : "" })[k], k);
  for (const [k, v] of Object.entries({
    email: "a@@b.org",
    phone: "123",
    year: 200,
    backlogs: 1.5,
    experience: -1,
    cgpa: 11,
    percent: 101,
  }))
    assert.ok(check({ ...valid, [k]: v })[k], k);
  assert.ok(check({ ...valid, defaults: ["backlogs"] }).verified);
  assert.deepEqual(
    check({
      ...valid,
      percent: "80",
      cgpa: "N/A",
      experience: "0.5",
      defaults: ["backlogs"],
      verified: true,
    }),
    {},
  );
  assert.equal(Object.keys(validate(valid, "")).length, 0);
});
test("salaries and city names", () => {
  assert.ok(
    overlap({ low: 3, high: 5 }, "2–4 LPA") &&
      overlap({ low: 3, high: 5 }, "4–6 LPA"),
  );
  assert.ok(!overlap({ low: 2, high: 2 }, "0–2 LPA"));
  assert.ok(overlap({ low: 2, high: 2 }, "2–4 LPA"));
  assert.ok(overlap({}, "Not Disclosed") && !overlap({}, "0–2 LPA"));
  assert.ok(overlap({ low: 50 }, "50+ LPA"));
  assert.ok(!overlap({ low: 50000, currency: "USD" }, "50+ LPA"));
  assert.equal(money({ low: 50000, currency: "USD" }), "USD 50000+ / year");
  assert.equal(cityName("Gurgaon"), "Gurugram");
  assert.equal(
    selectJobs(
      [{ location: "Bangalore, India" }],
      { location: "Bengaluru" },
      "",
    ).length,
    1,
  );
});
test("fresher and ordering", () => {
  const unknown = { score: null },
    senior = { senior: true, score: 99 },
    fresher = { min: 0, score: 85 };
  assert.deepEqual(
    selectJobs([unknown, senior, b, fresher, a], {}, "Highest Match", true),
    [fresher, a],
  );
  assert.deepEqual(
    selectJobs(
      [unknown, senior, b, fresher, a],
      { experienced: true },
      "Highest Match",
      true,
    ),
    [fresher, a],
  );
  assert.deepEqual(
    selectJobs(
      [unknown, senior, b, fresher, a],
      { exp: "Fresher" },
      "Highest Match",
    ),
    [fresher, a],
  );
});

import { skillBase, criteria, mergeJobs } from "./jobs.js";
test("automatic profile and level labels", () => {
  assert.deepEqual(validate(valid, "ALL"), {});
  assert.equal(skillBase("Core Java"), "java");
  assert.equal(skillBase("Python(Basics)"), "python");
  assert.equal(skillBase("Java (Advanced)"), "java");
  assert.equal(skillBase("C++"), "c++");
});
test("combine markets and narrow by employer", () => {
  const india = {
      id: "i",
      market: "IN",
      title: "Developer",
      company: "Tata Consultancy Services Limited",
    },
    us = { ...india, id: "u", market: "US", company: "Accenture" };
  const jobs = mergeJobs([india], [india, us]);
  assert.equal(jobs.length, 2);
  assert.deepEqual(
    selectJobs(jobs, { country: "IN", company: "TCS" }, "Highest Match"),
    [india],
  );
  assert.deepEqual(
    selectJobs(jobs, { country: "ALL", company: "Accenture" }, "Highest Match"),
    [us],
  );
  assert.equal(
    criteria({ company: "Other", companyText: " Acme " }, "CA").company,
    "Acme",
  );
});

test("priority survives loading more, filters and sorting", () => {
  const big = {
    ...a,
    topCompany: true,
    id: "tcs-job",
    company: "Tata Consultancy Services (TCS)",
    canonicalCompany: "Tata Consultancy Services",
    score: 44,
  };
  const second = {
    ...big,
    company: "Accenture",
    canonicalCompany: "Accenture",
    score: 71,
  };
  const high = { ...a, company: "Local", score: 99 };
  const low = { ...a, company: "Other Co", score: 20 };
  const all = mergeJobs(
    [low, high],
    [big, second, { ...big, company: "TCS", description: "snippet" }],
  );
  assert.deepEqual(selectJobs(all, {}, "Highest Match", true), [
    high,
    second,
    big,
    low,
  ]);
  assert.deepEqual(selectJobs(all, { company: "TCS" }, "Highest Match", true), [
    big,
  ]);
  assert.deepEqual(selectJobs(all, { score: "80" }, "Highest Match", true), [
    high,
  ]);
  assert.deepEqual(selectJobs(all, {}, "Newest", true), [
    high,
    second,
    big,
    low,
  ]);
});
import { demand, preferred } from "./jobs.js";
test("distinct openings are visible and likely reposts count once", () => {
  const j = {
    company: "TCS",
    title: "Intern",
    source: "LinkedIn",
    location: "Pune",
    id: "1",
    required: ["Java", "SQL"],
    missing: ["SQL"],
    url: "https://example.com/one",
  };
  const jobs = mergeJobs(
    [j],
    [
      { ...j },
      { ...j, id: "other" },
      { ...j, source: "Indeed" },
      { ...j, id: "2", url: "https://example.com/two" },
      { ...j, company: "ABC" },
      { ...j, location: "Delhi" },
    ],
  );
  assert.equal(jobs.length, 5);
  const report = demand(jobs);
  assert.equal(report.total, 4);
  assert.equal(report.items[0].count, 4);
  assert.equal(report.items[0].percent, 100);
  assert.equal(demand([]).items.length, 0);
});
test("sparse priority results get alternatives without changing global score order", () => {
  const big = {
    ...a,
    score: 35,
    topCompany: true,
    priorityListing: true,
    source: "LinkedIn",
  };
  const middle = { ...a, score: 60, source: "Unstop" };
  const rows = [big, middle, { ...a, source: "Indeed" }, { ...a, score: null }];
  const rank = (r) => selectJobs(r, {}, "Highest Match", true);
  assert.deepEqual(
    rank(rows).map((j) => j.score),
    [70, 60, 35, null],
  );
  assert.deepEqual(
    preferred(rank(rows)).map((j) => j.score),
    [70, 60, 35, null],
  );
  assert.equal(selectJobs(rows, {}, "Top companies first", true)[0], big);
  const many = Array.from({ length: 30 }, () => ({ ...a }));
  assert.equal(preferred(rank(many)).length, 20);
  assert.equal(preferred(rank([...many, big])).at(-1), big);
  assert.equal(
    preferred(rank([...many, ...many.map(() => ({ ...big }))])).length,
    30,
  );
  assert.equal(rank([a, { ...big, score: 70 }])[0].priorityListing, true);
});

test("project skills satisfy the skills requirement when technical skills are empty", () => {
  assert.deepEqual(
    validate({ ...valid, skills: [], projectSkills: ["Java"] }),
    {},
  );
  assert.ok(validate({ ...valid, skills: [], projectSkills: [] }).skills);
});
