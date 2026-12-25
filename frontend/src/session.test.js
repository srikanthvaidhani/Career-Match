import test from "node:test";
import assert from "node:assert/strict";
import { persist, restore, sessionKey } from "./session.js";
let store = new Map();
globalThis.sessionStorage = {
  getItem: (k) => store.get(k) ?? null,
  setItem: (k, v) => store.set(k, v),
  removeItem: (k) => store.delete(k),
};
const p = {
  skills: ["Java"],
  defaults: [],
  name: "Edited name",
  verified: true,
  projects: "Built with SQL",
  excluded: ["C"],
};
const jobs = [
  { id: "1", score: 72, source: "LinkedIn" },
  { id: "2", score: 35 },
];
const batch = [{ params: { location: "IN" }, cursor: "next", jobs }];
for (const mode of ["live", "demo"]) {
  test(mode + " review edits and drafts survive reload", () => {
    const input = {
      mode,
      p,
      skill: "Kotlin",
      fileName: "cv.pdf",
      path: "/",
      edit: 0,
      panels: [false, true],
    };
    assert.ok(persist(input));
    assert.deepEqual(restore(mode), input);
  });
  test(
    mode + " jobs and detail keep scores, filters, sorting and paging",
    () => {
      const data = {
        mode,
        p,
        jobs,
        batch,
        f: { title: "Developer", company: "TCS" },
        expanded: true,
        count: 16,
        sort: "Newest",
        position: 341,
        job: jobs[0],
        selected: ["Java"],
        path: "/analysis",
      };
      assert.ok(persist(data));
      const copy = restore(mode);
      assert.deepEqual(copy, {
        ...data,
        batch: [{ ...batch[0], finished: true }],
      });
      assert.equal(copy.jobs[0], copy.batch[0].jobs[0]);
      persist({ ...copy, path: "/jobs" });
      assert.equal(restore(mode).path, "/jobs");
      persist({ p: null });
      assert.equal(store.size, 0);
    },
  );
}
test("mode switch and damaged data discard the old session", () => {
  persist({ p, mode: "demo" });
  assert.deepEqual(restore("live"), {});
  assert.equal(store.size, 0);
  store.set(sessionKey, "{");
  assert.deepEqual(restore("demo"), {});
});
test("storage errors do not leave stale edits", () => {
  persist({ p, mode: "live" });
  const save = sessionStorage.setItem;
  sessionStorage.setItem = () => {
    throw Error("quota");
  };
  assert.equal(persist({ p, mode: "live" }), false);
  assert.equal(store.size, 0);
  sessionStorage.setItem = save;
});
