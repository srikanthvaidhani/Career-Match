package career;

import static career.Match.str;

import com.fasterxml.jackson.databind.node.*;
import java.util.*;

final class Discovery {

  final Match match;
  final Live live;
  final Jooble jooble;

  record Query(String role, String company, String town, String country) {}

  record Page(
    Query q,
    String token,
    boolean secondary,
    String target,
    String board
  ) {
    Page next(String token) {
      return new Page(q, token, secondary, target, board);
    }
  }

  private List<Page> initial(List<Query> queries) {
    var first = queries.getFirst();
    boolean india = first.country.equals("IN") && jooble.ready();
    List<Page> work = new ArrayList<>();
    if (live.ready()) {
      // Always search both platforms for the same role before varying employers.
      if (first.company.isBlank()) {
        for (String board : List.of("LinkedIn", "Unstop"))
          work.add(new Page(first, "", false, "", board));
        int index = 0;
        for (String employer : Employers.NAMES) {
          for (String board : List.of("LinkedIn", "Unstop"))
            work.add(new Page(first, "", false, employer, board));
          // Interleave unrestricted searches early so a sparse board can recover.
          if (index < queries.size()) work.add(new Page(queries.get(index), "", false, "", ""));
          index++;
        }
        for (var q : queries.subList(1, queries.size()))
          for (String board : List.of("LinkedIn", "Unstop"))
            work.add(new Page(q, "", false, "", board));
      } else {
        for (var q : queries)
          for (String board : List.of("LinkedIn", "Unstop", ""))
            work.add(new Page(q, "", false, "", board));
      }
    }
    if (india) for (var q : queries) work.add(new Page(q, "", true, "", ""));
    return work;
  }

  record Cached(long expiry, Live.Batch batch) {}

  private final Map<Page, Cached> cache = new LinkedHashMap<>();
  private final Map<String, List<Page>> cursors = new LinkedHashMap<>();

  Discovery(Match match, Live live, Jooble jooble) {
    this.match = match;
    this.live = live;
    this.jooble = jooble;
  }

  List<String> roles(Match.Profile p) {
    Map<String, Double> scores = new LinkedHashMap<>();
    for (var job : match.roles) {
      String role = str(job, "title");
      double score = match.coverage(p.skills(), Match.list(job, "required"));
      if (score <= 0) continue;
      if (
        p
          .skills()
          .stream()
          .anyMatch(s ->
            role
              .toLowerCase(Locale.ROOT)
              .startsWith(s.toLowerCase(Locale.ROOT) + " ")
          )
      ) score++;
      scores.merge(role, score, Math::max);
    }
    List<String> names = new ArrayList<>(scores.keySet());
    names.sort(Comparator.comparingDouble(scores::get).reversed());
    for (String other : List.of(
      "Graduate Engineer Trainee",
      "Engineering Intern",
      "Apprentice"
    ))
      if (!names.contains(other)) names.add(other);
    return names.stream().limit(3).toList();
  }

  private Live.Batch fetch(Page page) throws Exception {
    var q = page.q;
    long now = System.currentTimeMillis();
    cache.entrySet().removeIf(e -> e.getValue().expiry < now);
    var hit = cache.get(page);
    if (hit != null) return hit.batch;
    String employer = page.target.isEmpty() ? q.company : page.target;
    String terms =
      q.role +
      (q.role.matches(
        "(?i).*\\b(intern|internship|trainee|apprentice|fresher|freshers)\\b.*"
      )
        ? ""
        : page.secondary
          ? " fresher"
          : " Fresher") +
      (employer.isBlank() ? "" : " at " + employer) +
      (page.board.isBlank() ? "" : " via " + page.board);
    Live.Batch result;
    if (page.secondary) jooble.waitForSlot();
    if (page.secondary) result = jooble.fetch(
      terms,
      q.town,
      page.token.isBlank() ? 1 : Integer.parseInt(page.token)
    );
    else {
      long wait = 2050 - (System.currentTimeMillis() - live.last);
      if (wait > 0) Thread.sleep(wait);
      result = live.fetch(terms, q.country, q.town, page.token);
    }
    if (cache.size() >= 100) cache.remove(cache.keySet().iterator().next());
    cache.put(page, new Cached(now + 900000, result));
    return result;
  }

  // The shared cache holds provider listings only. Recompute each candidate's score.
  synchronized Object search(
    Match.Profile p,
    String title,
    String company,
    String town,
    String country,
    String cursor
  ) {
    if (
      (title + company + town).matches("(?is).*(@|\\d{7}|https?://).*")
    ) throw new IllegalArgumentException(
      "Use only job titles, companies and locations."
    );
    List<String> names = title.isBlank() ? roles(p) : List.of(title);
    var queries = names
      .stream()
      .map(n -> new Query(n, company, town, country))
      .toList();
    var work = new ArrayList<Page>();
    if (cursor.isBlank()) {
      work.addAll(initial(queries));
    } else {
      var saved = cursors.get(cursor);
      if (
        saved == null ||
        !queries.containsAll(saved.stream().map(Page::q).toList())
      ) throw new IllegalArgumentException(
        "This page expired. Start a new search."
      );
      work.addAll(saved);
    }
    // Return early results before continuing with more sources. Bound each round.
    List<Page> more = new ArrayList<>();
    List<ObjectNode> jobs = new ArrayList<>();
    var seen = new Boards.Seen();
    boolean success = false,
      failed = false,
      primaryDown = false,
      secondaryDown = false;
    int primary = 0,
      secondary = 0;
    var continuations = new ArrayList<Page>();
    for (var page : work) {
      if (page.secondary ? secondaryDown : primaryDown) continue;
      if (page.secondary ? secondary >= 1 : primary >= 3) {
        more.add(page);
        continue;
      }
      if (page.secondary) secondary++;
      else primary++;
      try {
        var result = fetch(page);
        success = true;
        for (var row : match.rank(p, result.jobs(), names.get(0), country)) {
          if (!Live.forFreshers(row)) continue;
          row.put("provider", page.secondary ? "Jooble" : "JSearch");
          Employers.mark(row);
          if (!Live.safe(str(row, "url"))) continue;
          boolean preferred = Boards.preferredDestination(row);
          if (!preferred && Set.of("LinkedIn", "Unstop").contains(str(row,"source"))) {
            row.put("source", java.net.URI.create(str(row,"url")).getHost()).put("boardRank",8);
          }
          row.put("priorityListing", preferred && row.path("topCompany").asBoolean());

          if (!company.isBlank() && !Employers.key(company).equals(Employers.key(str(row,"company")))) continue;
          if (!seen.add(row)) continue;
          Risk.inspect(row);
          jobs.add(row);
        }
        if (!result.cursor().isBlank()) continuations.add(
          page.next(result.cursor())
        );
      } catch (Exception ex) {
        if (
          ex instanceof InterruptedException
        ) Thread.currentThread().interrupt();
        failed = true;
        if (page.secondary) secondaryDown = true;
        else if (ex.getMessage() != null && (ex.getMessage().contains("limit reached") || ex.getMessage().contains("key and subscription"))) primaryDown = true;
      }
    }
    more.addAll(continuations);
    if (!success && more.isEmpty()) throw new IllegalArgumentException(
      "Live jobs are temporarily unavailable for this country. Please try again later."
    );
    jobs.sort(
      Employers.ORDER.thenComparingInt(j -> j.path("boardRank").asInt(8))
    );
    String next = "";
    if (!more.isEmpty()) {
      if (cursors.size() >= 200) cursors.remove(
        cursors.keySet().iterator().next()
      );
      next = UUID.randomUUID().toString();
      cursors.put(next, more);
    }
    return Map.of(
      "jobs",
      jobs,
      "role",
      names.get(0),
      "cursor",
      next,
      "progressive",
      true,
      "partial",
      failed
    );
  }
}
