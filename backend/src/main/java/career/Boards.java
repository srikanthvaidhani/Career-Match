package career;

import static career.Match.str;

import com.fasterxml.jackson.databind.node.ObjectNode;
import java.net.URI;
import java.util.*;

final class Boards {

  static final List<String> names = List.of(
    "LinkedIn",
    "Unstop",
    "Naukri",
    "Indeed",
    "Foundit",
    "Internshala",
    "Glassdoor"
  );

  static boolean preferredDestination(ObjectNode row) {
    String url = str(row, "url");
    if (!Live.safe(url)) return false;
    URI uri = URI.create(url);
    if (!"https".equals(uri.getScheme())) return false;
    String host = uri.getHost().toLowerCase(Locale.ROOT);
    for (String board : List.of("LinkedIn", "Unstop")) {
      String domain = board.toLowerCase(Locale.ROOT) + ".com";
      if (host.equals(domain) || host.endsWith("." + domain)) {
        row.put("source",board).put("boardRank", names.indexOf(board));
        return true;
      }
    }
    return false;
  }

  static String label(String reported, String url) {
    String host = Live.safe(url)
      ? URI.create(url)
          .getHost()
          .toLowerCase(Locale.ROOT)
          .replaceFirst("^www\\.", "")
      : "";
    for (String name : names) {
      String brand = name.toLowerCase(Locale.ROOT);
      if (
        host.matches(
          "(?:.*\\.)?" +
            brand +
            "\\.(?:com|in|co\\.in|co\\.uk|ca|au|com\\.au|de|fr)"
        )
      ) return name;
    }
    for (String name : names)
      if (
        reported.matches(
          "(?i)(?:via )?" + name + "(?:\\.com|\\.in| India| Jobs)?"
        )
      ) return name;
    return reported.isBlank() ? host : reported;
  }

  static List<ObjectNode> split(ObjectNode job) {
    List<ObjectNode> rows = new ArrayList<>();
    var options = job.path("portals");
    if (options.isEmpty()) {
      job.put("source", label(str(job, "source"), str(job, "url")));
      rows.add(job);
    } else for (var option : options) {
      var row = job.deepCopy();
      String url = str(option, "url");
      String name = label(str(option, "name"), url);
      row
        .put("source", name)
        .put("url", url)
        .put("direct", option.path("direct").asBoolean());
      row.putArray("portals").add(option);
      rows.add(row);
    }
    for (var row : rows) {
      int index = names.indexOf(str(row, "source"));
      row.put(
        "boardRank",
        index >= 0 ? index : row.path("direct").asBoolean() ? 7 : 8
      );
    }
    return rows;
  }

  static final class Seen {

    final Set<String> keys = new HashSet<>();

    boolean add(ObjectNode row) {
      String id = str(row, "id"),
        link = str(row, "url").replaceFirst("#.*$", "");
      String scope =
        str(row, "source").toLowerCase(Locale.ROOT) +
        "|" +
        Employers.key(str(row, "company")) +
        "|" +
        Match.norm(str(row, "location")) +
        "|";
      if (id.isEmpty() && link.isEmpty()) return true;
      boolean unique = true;
      if (!id.isEmpty()) unique = keys.add(scope + "id:" + id);
      if (!link.isEmpty()) unique = keys.add(scope + "url:" + link) && unique;
      return unique;
    }
  }
}
