// A tab owns its own snapshot. Do not store provider credentials or file bytes.
export const sessionKey = "career-match:5.4";
export function restore(mode) {
  try {
    const s = JSON.parse(sessionStorage.getItem(sessionKey));
    if (!s) return {};
    if (
      s.mode !== mode ||
      !Array.isArray(s.p?.skills) ||
      !Array.isArray(s.p?.defaults) ||
      (s.jobs != null && (!Array.isArray(s.jobs) || !s.batch?.[0]?.params))
    ) {
      sessionStorage.removeItem(sessionKey);
      return {};
    }
    if (s.batch)
      s.batch = s.batch.map(({ indices, ...entry }) => ({
        ...entry,
        finished: true,
        jobs: indices.map((i) => s.jobs[i]).filter(Boolean),
      }));
    return s;
  } catch {
    return {};
  }
}

export function persist(snapshot) {
  try {
    if (!snapshot.p) {
      sessionStorage.removeItem(sessionKey);
      return true;
    }
    const { jobs, batch } = snapshot;
    const positions = new Map(jobs?.map((j, i) => [j, i]));
    const compact = batch?.map(({ jobs: rows, params, role, cursor }) => ({
      params,
      role,
      cursor,
      indices: rows.map((j) => positions.get(j)).filter(Number.isInteger),
    }));
    sessionStorage.setItem(
      sessionKey,
      JSON.stringify({ ...snapshot, batch: compact }),
    );
    return true;
  } catch {
    try {
      sessionStorage.removeItem(sessionKey);
    } catch {}
    return false;
  }
}
