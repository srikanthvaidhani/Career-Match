package career;

import com.fasterxml.jackson.databind.node.ObjectNode;
import java.net.URI;
import java.util.*;
import java.util.regex.Pattern;

final class Risk {

  private static final Map<String, Pattern> rules = new LinkedHashMap<>();

  private static void rule(String why, String regex) {
    rules.put(why, Pattern.compile(regex, Pattern.CASE_INSENSITIVE));
  }

  static {
    rule(
      "The posting mentions applicant fees or an upfront payment.",
      "\\b(?:registration|application|interview|processing|training|joining) (?:fees?|charges?)\\b|\\b(?:pay|payment|deposit)\\b.{0,40}\\b(?:before (?:the )?interview|in advance|to apply|to secure|to attend|to register)\\b|\\bsecurity deposit\\b"
    );
    rule(
      "The posting promises guaranteed selection.",
      "\\b(?:guaranteed? (?:job|selection|placement|employment)|(?:job|placement|selection) guaranteed|100% (?:selection|placement|job guarantee))\\b"
    );
    rule(
      "It asks for a verification code or financial credentials.",
      "\\b(?:send|share|provide|submit|enter|give|requires?)\\b.{0,50}\\b(?:otp|one.time (?:password|code)|bank (?:details|credentials|password|login)|cvv|upi pin|card number)\\b"
    );
    rule(
      "Recruitment appears to be WhatsApp only.",
      "\\b(?:only (?:via |on |through )?whats\\s?app|whats\\s?app(?: messages?)? only)\\b"
    );
    rule(
      "The earnings promise may be unrealistic.",
      "\\b(?:earn|make|income|salary)\\b.{0,30}(?:without (?:any )?(?:work|effort)|no work|guaranteed daily)|\\b(?:earn|make)\\b.{0,15}(?:₹|rs\\.?|inr)\\s*(?:[1-9]\\d{4,}|[1-9]\\d,\\d{3})\\s*(?:daily|per day|a day|/day)"
    );
  }

  static void inspect(ObjectNode j) {
    Set<String> reasons = new LinkedHashSet<>();
    for (String field : List.of("title", "description", "responsibilities")) {
      String text = org.jsoup.Jsoup.parse(Match.str(j, field)).text();
      for (String part : text.split("(?i)[;!?]|\\.\\s+|\\bbut\\b")) {
        String cleaned = part.replaceAll(
          "(?i)\\b(?:never|no|do not|don't|will not|does not|without)\\b.{0,50}?(?:fees?|charges?|deposit|payments?|otp|credentials|bank details|upi pin|cvv)\\b|\\b(?:registration|application|training) fees?\\s*:?\\s*(?:none|nil|free|zero|not required|₹?0)\\b",
          ""
        );
        rules.forEach((why, re) -> {
          if (re.matcher(cleaned).find()) reasons.add(why);
        });
      }
    }
    checkLink(Match.str(j, "url"), reasons);
    for (var o : j.path("portals")) checkLink(Match.str(o, "url"), reasons);
    var warnings = j.putArray("warnings");
    reasons.forEach(warnings::add);
  }

  static void checkLink(String url, Set<String> warnings) {
    if (!Live.safe(url)) return;
    var uri = URI.create(url);
    String host = uri.getHost().toLowerCase(Locale.ROOT);
    if (
      !"https".equals(uri.getScheme()) ||
      host.matches(
        "(?:.*\\.)?(?:bit\\.ly|tinyurl\\.com|t\\.co|wa\\.me|t\\.me|is\\.gd)"
      ) ||
      host.matches("[\\d.]+") ||
      host.contains("xn--")
    ) warnings.add(
      "An application link is shortened, unusual or uses an unsecured connection."
    );
  }
}
