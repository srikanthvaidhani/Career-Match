package career;

import static java.lang.Math.*;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import java.util.stream.*;
import org.springframework.stereotype.Service;

@Service
class Match {

  final Resume parser;
  final List<ObjectNode> roles;

  Match(Resume parser, ObjectMapper om) throws Exception {
    this.parser = parser;
    try (var input = getClass().getResourceAsStream("/data/roles.json")) {
      roles = om.readValue(input, new com.fasterxml.jackson.core.type.TypeReference<List<ObjectNode>>() {});
    }
  }

  record Profile(ObjectNode fields, Set<String> skills) {}

  static String str(JsonNode j, String key) {
    return j.path(key).asText("").strip();
  }

  static List<String> list(JsonNode j, String key) {
    return j.path(key).valueStream().map(JsonNode::asText).distinct().toList();
  }

  static Set<String> set(Collection<String> list) {
    var s = new TreeSet<String>(String.CASE_INSENSITIVE_ORDER);
    s.addAll(list);
    return s;
  }

  Profile read(ObjectNode p) {
    if (!p.path("verified").asBoolean() && p.path("defaults").size() > 0) {
      p = p.deepCopy();
      for (String k : list(p, "defaults"))
        if (k.equals("experience") || k.equals("backlogs")) p.remove(k);
    }
    var normalized = set(List.of());
    for (String raw : list(p, "skills")) {
      if (!raw.isBlank()) normalized.add(parser.canonical(raw));
    }
    // Use only the reviewed project list. Raw prose cannot override exclusions.
    for (String raw : list(p, "projectSkills")) {
      String skill = parser.canonical(raw);
      if (parser.patterns.containsKey(skill)) normalized.add(skill);
    }
    return new Profile(p, normalized);
  }

  static double credit(Set<String> have, String need) {
    return have.contains(need) ? 1 : 0;
  }

  double coverage(Set<String> have, List<String> req) {
    return req
      .stream()
      .mapToDouble(s -> credit(have, s))
      .average()
      .orElse(0);
  }

  String infer(Profile p) {
    return roles
      .stream()
      .max(
        Comparator.comparingDouble(j -> coverage(p.skills, list(j, "required")))
      )
      .filter(j -> coverage(p.skills, list(j, "required")) > 0)
      .map(j -> str(j, "title"))
      .orElse(
        p.skills
          .stream()
          .filter(parser.patterns::containsKey)
          .findFirst()
          .orElse("graduate trainee")
      );
  }

  static String norm(String s) {
    return s.toLowerCase(Locale.ROOT).replaceAll("[.\\s]", "");
  }

  static Double num(JsonNode j, String key) {
    String v = str(j, key);
    return v.matches("\\d{1,10}(?:\\.\\d+)?") ? Double.valueOf(v) : null;
  }

  record Check(String label, String actual, String need, String status) {}

  static void check(
    List<Check> rows,
    String label,
    String actual,
    String need,
    boolean pass
  ) {
    rows.add(
      new Check(
        label,
        actual,
        need,
        actual.isBlank() || actual.equals("N/A")
          ? "Unknown"
          : pass
            ? "Pass"
            : "Fail"
      )
    );
  }

  List<Check> eligibility(ObjectNode p, ObjectNode j) {
    var rows = new ArrayList<Check>();
    for (String key : List.of("degree", "branch", "year")) {
      var accepted = list(j, key.equals("branch") ? "branches" : key + "s");
      String value = str(p, key);
      if (
        !accepted.isEmpty() &&
        accepted
          .stream()
          .noneMatch(a ->
            a.matches(
              "(?i)(any|all)( engineering)?( branches| branch| degree)?"
            )
          )
      ) check(
        rows,
        key,
        value,
        String.join(", ", accepted),
        accepted.stream().anyMatch(a -> norm(a).equals(norm(value)))
      );
    }
    for (String key : List.of("cgpa", "percent", "backlogs")) {
      Double need = num(j, key),
        actual = num(p, key);
      boolean ceiling = key.equals("backlogs");
      if (need != null) check(
        rows,
        key,
        str(p, key),
        (ceiling ? "≤ " : "≥ ") + need,
        actual != null && (ceiling ? actual <= need : actual >= need)
      );
    }
    Double min = num(j, "min"),
      max = num(j, "max"),
      value = num(p, "experience");
    if (min != null || max != null) check(
      rows,
      "experience",
      str(p, "experience"),
      (min == null ? "0" : str(j, "min")) +
        (max == null ? "+" : "–" + str(j, "max")) +
        " years",
      value != null &&
        (min == null || value >= min) &&
        (max == null || value <= max)
    );
    return rows;
  }

  ObjectNode evaluate(Profile p, ObjectNode j) {
    var out = j.deepCopy();
    var req = set(List.of());
    for (String v : list(j, "required"))
      if (!v.isBlank()) req.add(parser.canonical(v));
    var matched = req.stream().filter(p.skills::contains).toList();
    out.putArray("required");
    req.forEach(out.withArray("required")::add);
    out.putPOJO("matched", matched);
    out.putPOJO(
      "missing",
      req
        .stream()
        .filter(v -> !p.skills.contains(v))
        .toList()
    );
    var checks = eligibility(p.fields, j);
    boolean senior = str(j, "title").matches(
      "(?is).*\\b(?:senior|sr|lead|principal|staff|manager|architect|director|head)\\b.*"
    );
    out.put("senior", senior);
    Double actual = num(p.fields, "experience"),
      minimum = num(j, "min");
    if (senior && actual != null && actual == 0) check(
      checks,
      "seniority",
      "Fresher",
      "Experienced role",
      false
    );
    out.putPOJO("checks", checks);
    out.put(
      "eligibility",
      checks.stream().anyMatch(c -> c.status.equals("Fail"))
        ? "Not eligible"
        : checks.isEmpty() ||
            checks.stream().anyMatch(c -> c.status.equals("Unknown"))
          ? "Insufficient information"
          : "Eligible"
    );
    double points = 0;
    int weight = 0,
      edu = 0,
      passes = 0;
    if (!req.isEmpty()) {
      weight += 60;
      points += (60.0 * matched.size()) / req.size();
    }
    for (var c : checks) {
      if (c.label.equals("seniority")) continue;
      if (c.label.equals("experience")) {
        weight += 25;
        if (c.status.equals("Pass")) points += 25;
        else if (
          actual != null && minimum != null && actual < minimum
        ) points += (25 * actual) / minimum;
      } else {
        edu++;
        if (c.status.equals("Pass")) passes++;
      }
    }
    if (edu > 0) {
      weight += 15;
      points += (15.0 * passes) / edu;
    }
    out.put("weight", weight);
    // Keep unrounded non-skill points for the same rounding as the actual score.
    var projections = out.putArray("projections");
    if (!req.isEmpty() && !(req.size() == 1 && weight == 60)) {
      double fixed = points - (60.0 * matched.size()) / req.size();
      for (
        int count = matched.size();
        count <= req.size();
        count++
      ) projections.add(
        round(((fixed + (60.0 * count) / req.size()) * 100) / weight)
      );
    }
    if (req.isEmpty() || (req.size() == 1 && weight == 60)) out.putNull(
      "score"
    );
    else out.put("score", round((points * 100) / weight));
    return out;
  }

  List<ObjectNode> rank(
    Profile p,
    List<ObjectNode> jobs,
    String role,
    String location
  ) {
    var seen = new Boards.Seen();
    var result = new ArrayList<ObjectNode>();
    for (var j : jobs) {
      if (j.path("expired").asBoolean()) continue;
      if (!seen.add(j)) continue;
      var out = evaluate(p, j);
      boolean career =
        role.isEmpty() ||
        str(j, "category").equalsIgnoreCase(role) ||
        str(j, "title").toLowerCase().contains(role.toLowerCase());
      boolean city =
        location.isEmpty() ||
        str(j, "location").toLowerCase().contains(location.toLowerCase());
      out.put("priority", (career ? 2 : 0) + (city ? 1 : 0));
      result.add(out);
    }
    result.sort(
      Comparator.<ObjectNode>comparingInt(j -> j.path("score").asInt(-1))
        .thenComparingInt(j ->
          List.of(
            "Not eligible",
            "Insufficient information",
            "Eligible"
          ).indexOf(str(j, "eligibility"))
        )
        .thenComparingInt(j -> j.path("priority").asInt())
        .thenComparingInt(j -> -j.path("age").asInt(99999))
        .reversed()
    );
    return result;
  }
}
