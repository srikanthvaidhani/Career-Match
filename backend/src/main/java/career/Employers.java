package career;

import static career.Match.str;

import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.*;

final class Employers {

  static final List<String> NAMES = List.of(
    "Tata Consultancy Services",
    "Accenture",
    "Infosys",
    "Wipro",
    "HCLTech",
    "Cognizant",
    "Capgemini",
    "Tech Mahindra",
    "Deloitte",
    "IBM",
    "Amazon",
    "Microsoft",
    "Google",
    "LTIMindtree",
    "Genpact"
  );
  private static final Map<String, String> aliases = new HashMap<>();

  static {
    for (String name : NAMES) aliases.put(normal(name), name);
    alias(
      "Tata Consultancy Services",
      "TCS",
      "Tata Consultancy Services (TCS)",
      "TCS (Tata Consultancy Services)"
    );
    alias("HCLTech", "HCL Technologies");
    alias("IBM", "International Business Machines");
    alias(
      "Accenture",
      "Accenture Solutions",
      "Accenture Technology",
      "Accenture Services"
    );
    alias(
      "Amazon",
      "Amazon Development Centre",
      "Amazon Development Center",
      "Amazon Web Services",
      "Amazon Seller Services",
      "Amazon.com"
    );
    alias("Microsoft", "Microsoft Corporation", "Microsoft Research");
    alias(
      "Deloitte",
      "Deloitte USI",
      "Deloitte Consulting",
      "Deloitte US India Offices"
    );
    alias("Cognizant", "Cognizant Technology Solutions");
    alias("Infosys", "Infosys BPM");
    alias("Capgemini", "Capgemini Technology Services");
    alias("Google", "Google Cloud");
  }

  static void alias(String name, String... variants) {
    for (String v : variants) aliases.put(normal(v), name);
  }

  static String normal(String value) {
    return value
      .toLowerCase(Locale.ROOT)
      .replaceAll("[^\\p{L}\\p{N}]+", " ")
      .strip()
      .replaceFirst(
        "(?: (?:ltd|limited|inc|corporation|corp|private|pvt|llc|india))+$",
        ""
      )
      .replace(" ", "");
  }

  static String key(String name) {
    String normalized = normal(name);
    return aliases.getOrDefault(normalized, normalized);
  }

  static String identity(ObjectNode row) {
    return (
      key(str(row, "company")) +
      "|" +
      Match.norm(str(row, "title")) +
      "|" +
      Match.norm(str(row, "location"))
    );
  }

  static void mark(ObjectNode row) {
    String name = str(row, "company");
    String canonical = aliases.get(normal(name));
    row.put("topCompany", canonical != null);
    if (canonical != null) row.put("canonicalCompany", canonical);
  }

  static final Comparator<ObjectNode> ORDER = Comparator
    .comparingInt((ObjectNode j) -> j.path("score").asInt(-1))
    .thenComparingInt(j -> j.path("priorityListing").asBoolean() ? 2 : j.path("topCompany").asBoolean() ? 1 : 0)
    .reversed();
}
