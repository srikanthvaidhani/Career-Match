package career;

import static career.Match.str;

import com.fasterxml.jackson.databind.node.*;
import java.net.*;
import java.net.http.*;
import java.time.*;
import java.util.*;

class Jooble {

  final Live live;
  private final String key;
  private LocalDate day;
  private int used;
  private long last;

  Jooble(Live live, String key) {
    this.live = live;
    this.key = key.strip();
  }

  boolean ready() {
    return !key.isBlank();
  }

  void waitForSlot() throws InterruptedException {
    long remaining = 2050 - (System.currentTimeMillis() - last);
    if (remaining > 0) Thread.sleep(remaining);
  }

  synchronized void permit() {
    var today = LocalDate.now(ZoneOffset.UTC);
    if (!today.equals(day)) {
      day = today;
      used = 0;
    }
    long now = System.currentTimeMillis();
    if (now - last < 2000 || used >= 100) throw new IllegalArgumentException(
      "Please retry later."
    );
    last = now;
    used++;
  }

  Live.Batch fetch(String terms, String town, int page) throws Exception {
    if (!ready()) throw new IllegalStateException();
    var body = live.om
      .createObjectNode()
      .put("keywords", terms)
      .put("location", town.isBlank() ? "India" : town)
      .put("page", page)
      .put("ResultOnPage", 20);
    var req = HttpRequest.newBuilder(
      URI.create(
        "https://in.jooble.org/api/" +
          URLEncoder.encode(key, java.nio.charset.StandardCharsets.UTF_8)
      )
    )
      .timeout(Duration.ofSeconds(12))
      .header("Content-Type", "application/json")
      .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
      .build();
    permit();
    var r = live.send(req);
    if (r.statusCode() != 200) throw new IllegalStateException();
    return decode(r.body(), page);
  }

  Live.Batch decode(String json, int page) throws Exception {
    var root = live.om.readTree(json);
    if (!root.path("jobs").isArray()) throw new IllegalStateException();
    var wrapper = live.om.createObjectNode();
    var data = wrapper.putArray("data");
    for (var x : root.path("jobs")) {
      var row = data.addObject();
      row
        .put("job_title", str(x, "title"))
        .put("employer_name", str(x, "company"))
        .put("job_location", str(x, "location"))
        .put("job_description", org.jsoup.Jsoup.parse(str(x, "snippet")).text())
        .put(
          "job_publisher",
          str(x, "source").isBlank() ? "Jooble" : str(x, "source")
        )
        .put("job_employment_type", str(x, "type"))
        .put("job_apply_link", str(x, "link"));
      if (!str(x, "id").isBlank()) row.put("job_id", "jooble-" + str(x, "id"));
      if (str(x, "type").equalsIgnoreCase("internship")) row.put(
        "job_employment_type",
        "INTERN"
      );
    }
    return new Live.Batch(
      live.decode(200, wrapper.toString()),
      data.size() > 0 && root.path("totalCount").asInt() > page * 20
        ? Integer.toString(page + 1)
        : ""
    );
  }
}
