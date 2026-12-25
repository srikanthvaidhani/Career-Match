package career;

import static career.Match.str;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
class Live implements Provider {

  final ObjectMapper om;
  final Resume parser;
  final String key;
  final int limit;
  long window = 0,
    last = 0;
  int calls = 0;
  final HttpClient client = HttpClient.newBuilder()
    .connectTimeout(Duration.ofSeconds(10))
    .build();

  Live(
    ObjectMapper om,
    Resume parser,
    @Value("${JSEARCH_API_KEY:}") String key,
    @Value("${LIVE_PER_MINUTE:20}") int limit
  ) {
    this.om = om;
    this.parser = parser;
    this.key = key.strip();
    this.limit = limit;
  }

  boolean ready() {
    return !key.isBlank();
  }

  synchronized void permit() {
    long now = System.currentTimeMillis();
    if (now - window >= 60000) {
      window = now;
      calls = 0;
    }
    if (now - last < 2000 || calls >= limit) throw new IllegalArgumentException(
      "Please wait before repeating a live search."
    );
    last = now;
    calls++;
  }

  static boolean safe(String url) {
    try {
      URI u = URI.create(url);
      return (
        u.getHost() != null &&
        u.getUserInfo() == null &&
        Set.of("https", "http").contains(u.getScheme())
      );
    } catch (Exception e) {
      return false;
    }
  }

  static String first(JsonNode j, String... keys) {
    for (var k : keys) if (!str(j, k).isEmpty()) return str(j, k);
    return "";
  }

  static Instant date(String s) {
    try {
      return Instant.parse(s);
    } catch (Exception e) {
      return null;
    }
  }

  List<ObjectNode> decode(int code, String json) throws Exception {
    if (code == 401 || code == 403) throw new IllegalArgumentException(
      "Check your JSearch key and subscription."
    );
    if (code == 429) throw new IllegalArgumentException(
      "JSearch limit reached. Try later."
    );
    if (code == 400 || code == 422) throw new IllegalArgumentException(
      "JSearch could not use this search. The country may be unsupported. Try another role or country."
    );
    if (code != 200) throw new IllegalArgumentException(
      "Job provider temporarily unavailable."
    );
    JsonNode root = om.readTree(json);
    if (root == null || !root.isObject()) throw new IllegalArgumentException(
      "JSearch returned an unreadable response. Check the Requests tab."
    );
    String status = root.path("status").asText("OK");
    if (!status.equalsIgnoreCase("OK") && !status.equalsIgnoreCase("success")) {
      throw new IllegalArgumentException(
        "JSearch reported an error. Check the latest entry in Dashboard > JSearch > Requests."
      );
    }
    // Search v2 wraps the jobs array. Older responses use a direct array.
    JsonNode payload = root.path("data");
    JsonNode data = payload.isArray() ? payload : payload.path("jobs");
    if (!data.isArray()) throw new IllegalArgumentException(
      "JSearch returned no readable jobs list. Check the response shape in Requests."
    );
    List<ObjectNode> result = new ArrayList<>();
    for (JsonNode r : data) {
      String title = str(r, "job_title"),
        desc = str(r, "job_description");
      Instant expiry = date(str(r, "job_offer_expiration_datetime_utc"));
      if (
        title.isEmpty() || (expiry != null && expiry.isBefore(Instant.now()))
      ) continue;
      var j = om.createObjectNode();
      j.put("title", title)
        .put("company", first(r, "employer_name", "company_name"))
        .put("id", str(r, "job_id"));
      j.put(
        "location",
        first(r, "job_city", "job_location", "job_state", "job_country")
      );
      j.put(
        "mode",
        r.path("job_is_remote").asBoolean()
          ? "Remote"
          : str(r, "job_location_type").toLowerCase().contains("hybrid")
            ? "Hybrid"
            : str(r, "job_location_type").matches("(?i)on.?site")
              ? "On-site"
              : "Unknown"
      );
      j.put("country", str(r, "job_country"));
      if (str(j, "mode").equals("Unknown")) {
        String stated = title + " " + desc;
        if (
          stated.matches("(?is).*\\bhybrid (?:role|work|position|model)\\b.*")
        ) j.put("mode", "Hybrid");
        else if (
          stated.matches("(?is).*\\b(?:fully remote|100% remote)\\b.*")
        ) j.put("mode", "Remote");
        else if (
          stated.matches("(?is).*\\bon.site (?:role|work|position|only)\\b.*")
        ) j.put("mode", "On-site");
      }
      String kind = str(r, "job_employment_type");
      j.put(
        "kind",
        switch (kind.toUpperCase()) {
          case "FULLTIME" -> "Full-time";
          case "PARTTIME" -> "Part-time";
          case "INTERN" -> "Internship";
          case "CONTRACTOR" -> "Contract";
          default -> kind;
        }
      );
      j.put("source", str(r, "job_publisher"))
        .put("description", desc)
        .put(
          "responsibilities",
          r
            .path("job_highlights")
            .path("Responsibilities")
            .valueStream()
            .map(JsonNode::asText)
            .collect(java.util.stream.Collectors.joining("\n"))
        );

      var required = Match.set(List.of());
      for (var v : r.path("job_required_skills"))
        if (
          v.isTextual() && !v.asText().isBlank() && v.asText().length() < 70
        ) required.add(parser.canonical(v.asText()));
      if (r.path("job_required_skills").isTextual()) required.addAll(
        parser.skills(str(r, "job_required_skills"))
      );
      String evidence =
        desc +
        "\nRequirements: " +
        r.path("job_requirements").asText() +
        String.join("\nRequirements: ", Match.list(r, "job_requirements")) +
        "\n" +
        String.join(
          "\n",
          Match.list(r.path("job_highlights"), "Qualifications")
        );
      boolean mandatoryList = false;
      for (String line : evidence.split("[\\n;]|(?<=\\.)\\s+")) {
        line = line.strip();
        if (
          line.matches(
            "(?i)(?:required skills|mandatory skills|minimum qualifications|must.have skills|technical requirements)\\s*:?"
          )
        ) {
          mandatoryList = true;
          continue;
        }
        if (
          line.matches(
            "(?i)(?:preferred|optional|benefits|about|nice.to.have|responsibilities|what we offer|job duties|requirements:).*"
          )
        ) mandatoryList = false;
        boolean listed = mandatoryList && line.matches("^[•▪*–-].+");
        if (
          line.matches(
            "(?i).*(preferred|optional|nice.to.have|bonus|a plus|\\bor\\b).*"
          )
        ) continue;
        if (
          listed ||
          line.matches(
            "(?i).*\\b(required|requires?|must|mandatory|proficien(?:cy|t) in|requirements|qualifications|experience (?:with|in))\\b.*"
          )
        ) for (String v : parser.skills(
          line.replaceAll("(?i)https?://\\S+|\\S+@\\S+", "")
        ))
          if (
            !Set.of(
              "CAN",
              "Go",
              "Communication",
              "Excel",
              "HTTP",
              "HTTPS",
              "ARM"
            ).contains(v) ||
            line.contains(v)
          ) required.add(v);
      }
      j.set("required", om.valueToTree(required));
      j.set("preferred", om.createArrayNode());
      String link = str(r, "job_apply_link");
      var portals = j.putArray("portals");
      Map<String, ObjectNode> links = new LinkedHashMap<>();
      if (safe(link)) links.put(
        link,
        om.createObjectNode().put("url", link).put("name", str(j, "source"))
      );
      for (var option : r.path("apply_options")) {
        String u = first(option, "apply_link", "job_apply_link");
        if (!safe(u)) continue;
        String publisher = first(option, "publisher", "job_publisher");
        if (publisher.isBlank() && u.equals(link)) publisher = str(j, "source");
        links.put(
          u,
          om
            .createObjectNode()
            .put("url", u)
            .put("name", publisher)
            .put("direct", option.path("is_direct").asBoolean())
        );
      }
      links.values().forEach(portals::add);
      var posted = date(str(r, "job_posted_at_datetime_utc"));
      if (posted != null) j.put(
        "age",
        Math.max(0, Duration.between(posted, Instant.now()).toDays())
      );
      if (expiry != null) j.put(
        "deadline",
        Duration.between(Instant.now(), expiry).toDays()
      );
      String currency = str(r, "job_salary_currency").toUpperCase(Locale.ROOT);
      if (currency.matches("[A-Z]{3}")) {
        j.put("currency", currency);
        int factor = switch (str(r, "job_salary_period").toUpperCase()) {
          case "MONTH", "MONTHLY" -> 12;
          case "YEAR", "YEARLY" -> 1;
          default -> 0;
        };
        if (factor > 0) for (String bound : List.of("min", "max")) {
          Double salary = Match.num(r, "job_" + bound + "_salary");
          if (salary != null) j.put(
            bound.equals("min") ? "low" : "high",
            currency.equals("INR")
              ? Math.round((salary * factor) / 1000) / 100.0
              : salary * factor
          );
        }
      }
      var experience = r.path("job_required_experience");
      var months = Match.num(experience, "required_experience_in_months");
      if (months != null) j.put("min", months / 12);
      else if (experience.path("no_experience_required").asBoolean()) j.put(
        "min",
        0
      );

      // Structured fields take priority. Only treat explicit requirement phrases as constraints.
      String qualification =
        r.path("job_highlights").path("Qualifications").toString() + " " + desc;

      String clean = (title + "\n" + evidence)
        .replaceAll("(?<=\\.)\\s+", "\n")
        .replaceAll(
          "(?im)^[^\\n]*(?:preferred|optional|nice.to.have)[^\\n]*$",
          ""
        );
      var range = java.util.regex.Pattern.compile(
        "(?i)\\b(\\d{1,2}(?:\\.\\d+)?)\\s*(?:[-–—]|to)\\s*(\\d{1,2})\\s*(?:years?|yrs?)\\b"
      ).matcher(clean);
      if (range.find() && !j.has("min")) {
        j.put("min", Double.parseDouble(range.group(1)));
        j.put("max", Integer.parseInt(range.group(2)));
      }
      String minimum = Resume.get(
        clean.replaceAll(
          "(?i)(?:up to|maximum(?: of)?|at most) +[0-9]+ +years?",
          ""
        ),
        "\\b(\\d{1,2}(?:\\.\\d+)?)\\s*(?:\\+\\s*(?:years?|yrs?)\\b|(?:years?|yrs?)\\s+(?:of )?(?:relevant |professional |work )?(?:experience|exp\\b))"
      );
      if (minimum.isBlank()) minimum = Resume.get(
        clean,
        "\\b(?:minimum(?: of)?|at least)\\s+(\\d{1,2})\\s+(?:years?|yrs?)\\b"
      );
      if (!j.has("min") && !minimum.isEmpty()) j.put(
        "min",
        Double.parseDouble(minimum)
      );
      if (!j.has("min") && !j.has("max")) {
        String maximum = Resume.get(
          clean,
          "\\b(?:up to|maximum(?: of)?|at most)\\s+(\\d{1,2})\\s+(?:years?|yrs?)\\b"
        );
        if (!maximum.isBlank()) j.put("max", Integer.parseInt(maximum));
      }
      if (
        !j.has("min") &&
        clean.matches(
          "(?is).*\\b(freshers?|fresh graduates welcome|entry.level|new grad(?:uates?)?|no experience (?:required|needed)|campus graduate)\\b.*"
        )
      ) j.put("min", 0);
      if (
        qualification.matches(
          "(?is).*\\b(?:no (?:active )?backlogs(?: allowed)?|zero backlogs)\\b.*"
        )
      ) j.put("backlogs", 0);
      String degree = Resume.get(
        qualification,
        "\\b(B\\.?Tech|M\\.?Tech|B\\.?E|MCA|BCA)\\s+(?:is )?(?:mandatory|required)\\b"
      );
      if (!degree.isEmpty()) j.putArray("degrees").add(degree);
      String grade = Resume.get(
        qualification,
        "(?:minimum CGPA(?: of)?|CGPA of at least)\\s*[:=]?\\s*(\\d(?:\\.\\d+)?)\\b"
      );
      if (!grade.isEmpty()) j.put("cgpa", Double.parseDouble(grade));
      String batch = Resume.get(
        qualification,
        "\\b(20\\d\\d)\\s+(?:graduates|batch) only\\b"
      );
      if (!batch.isEmpty()) j.putArray("years").add(Integer.parseInt(batch));
      String category = str(r, "job_category");
      if (category.isEmpty()) {
        String t = title.toLowerCase(Locale.ROOT);
        category =
          t.contains("embedded") || t.contains("firmware")
            ? "Embedded"
            : t.contains("vlsi") || t.contains("verification")
              ? "VLSI"
              : t.contains("iot")
                ? "IoT"
                : t.contains("data")
                  ? "Data"
                  : t.contains("front") || t.contains("react")
                    ? "Web"
                    : t.contains("software") || t.contains("developer")
                      ? "Software"
                      : "";
      }
      j.put("category", category);
      boolean starter =
        title.matches(
          "(?is).*\\b(?:interns?|internships?|trainees?|apprentice(?:ship)?s?|graduate|junior|jr|entry.level|freshers?)\\b.*"
        ) || str(j, "kind").equalsIgnoreCase("Internship");
      j.put("starter", starter);
      // Explicit experience requirements override an entry-level tag.
      String constraints = clean
        .replaceAll(
          "(?i)\\b(?:0|zero)\\s*(?:[-–—]|to)\\s*\\d+\\s*(?:years?|yrs?|months?)",
          ""
        )
        .replaceAll(
          "(?i)\\b(?:up to|at most|maximum(?: of)?)\\s+\\d+\\s*(?:years?|yrs?|months?)",
          ""
        );
      j.put(
        "priorRequired",
        constraints.matches(
          "(?is).*\\b(?:no freshers|freshers (?:are )?not (?:eligible|allowed)|experienced (?:candidates )?only|[1-9]\\d*\\s*(?:[-–—]|to)\\s*\\d+\\s*(?:years?|yrs?)|[1-9]\\d*\\s*\\+\\s*(?:years?|yrs?)|[1-9]\\d*\\s*(?:months?|years?|yrs?)\\s+(?:of )?(?:relevant |professional |work |prior )*(?:experience|exp)|(?:minimum(?: of)?|at least|experience\\s*[:=])\\s*\\d*[1-9]\\s*(?:months?|years?|yrs?))\\b.*"
        )
      );
      result.addAll(Boards.split(j));
    }
    return result;
  }

  HttpResponse<String> send(HttpRequest request) throws Exception {
    return client.send(request, HttpResponse.BodyHandlers.ofString());
  }

  public List<ObjectNode> find(
    String role,
    String city,
    int page
  ) throws Exception {
    return fetch(role, city, "", "").jobs();
  }

  static boolean forFreshers(ObjectNode j) {
    if (
      j.path("senior").asBoolean() || j.path("priorRequired").asBoolean()
    ) return false;
    var min = Match.num(j, "min");
    return min == null ? j.path("starter").asBoolean() : min == 0;
  }

  record Batch(List<ObjectNode> jobs, String cursor) {}

  Batch fetch(
    String role,
    String city,
    String town,
    String cursor
  ) throws Exception {
    if (!ready()) throw new IllegalArgumentException(
      "Set JSEARCH_API_KEY and restart."
    );
    int marker = role.lastIndexOf(" via ");
    String suffix = marker > 0 ? role.substring(marker) : "";
    String terms =
      (marker > 0 ? role.substring(0, marker) : role) +
      " in " +
      (town.isBlank() ? "" : town + ", ") +
      new Locale.Builder()
        .setRegion(city)
        .build()
        .getDisplayCountry(Locale.ENGLISH) +
      suffix;
    if (
      terms.matches("(?s).*(@|\\d{7}|https?://).*")
    ) throw new IllegalArgumentException("Use only job titles and locations.");
    permit();
    try {
      var url =
        "https://api.openwebninja.com/jsearch/search-v2?country=" +
        city.toLowerCase(Locale.ROOT) +
        (cursor == null || cursor.isBlank()
          ? ""
          : "&cursor=" + URLEncoder.encode(cursor, StandardCharsets.UTF_8)) +
        "&language=en&query=" +
        URLEncoder.encode(terms, StandardCharsets.UTF_8);
      var req = HttpRequest.newBuilder(URI.create(url))
        .header("x-api-key", key)
        .timeout(Duration.ofSeconds(12))
        .GET()
        .build();
      var r = send(req);
      var jobs = decode(r.statusCode(), r.body());
      String next = str(om.readTree(r.body()).path("data"), "cursor");
      return new Batch(jobs, next.equals(cursor) ? "" : next);
    } catch (IllegalArgumentException ex) {
      throw ex;
    } catch (Exception ex) {
      throw new IllegalArgumentException(
        "Live search failed. Check your connection and retry later."
      );
    }
  }
}
