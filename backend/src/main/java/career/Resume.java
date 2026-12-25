package career;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.*;
import java.io.*;
import java.util.*;
import java.util.regex.*;
import java.util.zip.*;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.parser.*;
import org.apache.tika.parser.microsoft.ooxml.OOXMLParser;
import org.apache.tika.parser.pdf.PDFParser;
import org.apache.tika.sax.BodyContentHandler;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
class Resume {

  final Map<String, Pattern> patterns = new LinkedHashMap<>();

  Resume(ObjectMapper om) throws Exception {
    var dict = om.readValue(
      getClass().getResourceAsStream("/data/skills.json"),
      new TypeReference<Map<String, List<String>>>() {}
    );
    dict.forEach((skill, aliases) -> {
      aliases.add(skill);
      patterns.put(
        skill,
        Pattern.compile(
          (skill.equals("C") ? "(?i)(?<!embedded )" : "") +
            "(?i)(?<![\\w+#])(?:" +
            String.join("|", aliases.stream().map(Pattern::quote).toList()) +
            ")(?![\\w+#])" +
            switch (skill) {
              case "React" -> "(?!\\s+Native)";
              case "Spring" -> "(?!\\s+Boot)";
              case "C" -> "(?!\\s+Sharp)";
              default -> "";
            }
        )
      );
    });
  }

  List<String> skills(String text) {
    String clean = text
      .replaceAll("(?i)\\b(?:grade|class|section)\\s+C\\b", "")
      .replaceAll("(?i)\\bembedded C\\b", "Embedded C");
    return patterns
      .entrySet()
      .stream()
      .filter(e -> e.getValue().matcher(clean).find())
      .map(Map.Entry::getKey)
      .toList();
  }

  static String get(String s, String re) {
    var m = Pattern.compile(
      re,
      Pattern.CASE_INSENSITIVE | Pattern.MULTILINE
    ).matcher(s);
    return m.find() ? m.group(1).strip() : "";
  }

  static final String PROJECT_HEADING =
    "(?:(?:academic|personal|key|professional|major|minor|relevant|work|industrial|selected|technical|engineering|team|college|final[- ]year|capstone|mini|software) )?projects?(?: experience| details| portfolio)?";

  static final String TECH =
    "(?:core technical skills|technical skills?|skills|technical expertise|technical proficiency|technical competencies|programming languages|technical knowledge|software skills|computer skills|technologies known|tools (?:and|&) technologies|languages (?:and|&) frameworks)";
  static final String STOP =
    "(?:"+PROJECT_HEADING+"|(?:(?:academic |personal |key |professional |major |minor |relevant |work |industrial |selected )?(?:education(?:al qualifications?| details)?|projects?(?: experience| details)?|experience|internships?|training|certifications?|certificates?|summary|profile|achievements?|responsibilities|objective)|soft skills|languages(?: known)?|interests|hobbies|career objective|declaration|personal details|publications|awards|references|extra.?curricular activities|leadership|positions of responsibility))";
  static final String HEAD = "(?:" + TECH + "|" + STOP + ")";
  static final String SUB =
    "(?:programming languages?|languages|frameworks?|databases?|developer tools|tools|web technologies|embedded technologies|cloud platforms?|operating systems?|libraries|platforms?|technologies|programming|concepts|skills|other tools|software|frontend|backend)";

  String canonical(String raw) {
    String v = raw
      .strip()
      .replaceAll("\\h+", " ")
      .replaceFirst(
        "(?i)\\s*\\(\\s*(?:basic[s]?|beginner|intermediate|advanced|proficient|expert|novice)\\s*\\)$",
        ""
      )
      .strip();
    if (v.equalsIgnoreCase("Core Java")) v = "Java";
    for (var e : patterns.entrySet())
      if (e.getValue().matcher(v).matches()) return e.getKey();
    return v;
  }

  List<String> technical(String text) {
    var items = new LinkedHashMap<String, String>();
    var heading = Pattern.compile(
      "(?i)^" + TECH + "(?:\\h*(?:[:|–—-]|\\t)\\h*|$)"
    );
    boolean inside = false;
    for (String line : text.split("\\R")) {
      String v = line.strip().replaceFirst("^[•▪●◦*#\\-\\s]+", "");
      if (
        v.matches("(?i)^" + STOP + "(?:\\h*[:|–—-].*)?") &&
        !v.matches(
          "(?i)languages\\h*:.*(?:java|python|c\\+\\+|javascript|\\bc\\b).*"
        )
      ) {
        inside = false;
        continue;
      }
      var h = heading.matcher(v);
      if (h.find()) {
        inside = true;
        v = v.substring(h.end());
      }
      var next = Pattern.compile("(?i)\\h+" + STOP + "\\h*:").matcher(v);
      boolean end = next.find();
      if (end) v = v.substring(0, next.start());
      if (!inside || v.isBlank()) {
        if (end) inside = false;
        continue;
      }
      v = v
        .replaceAll("(?i)(?:https?://|www\\.|\\S+@)\\S+", "")
        .replaceAll("(?i)(?:^|[|;\\t•])\\h*" + SUB + "\\h*[:–—-]", "|");
      for (String raw : v.split("[,;|•▪●◦\\t]|\\h{2,}")) {
        String item = raw.strip().replaceAll("^[*\\- ]+|[. ]+$", "");
        if (
          item.isBlank() ||
          item.matches("(?i)(?:github|linkedin)\\.com/.*") ||
          item.matches("(?i)" + SUB) ||
          item.contains(":") ||
          item.length() > 65 ||
          item.split(" ").length > 6 ||
          !item.matches(".*\\p{L}.*")
        ) continue;
        if (
          item.matches(
            "(?i)(built|created|worked|designed|developed|implemented|responsible|used|certified)\\b.*"
          )
        ) {
          inside = false;
          break;
        }
        items.putIfAbsent(canonical(item).toLowerCase(Locale.ROOT), item);
      }
      if (end) inside = false;
    }
    return new ArrayList<>(items.values());
  }

  static String projects(String text) {
    var out = new StringBuilder();
    boolean active = false;
    var start = Pattern.compile("(?i)^" + PROJECT_HEADING + "(?:\\h*[:|–—-]\\h*|$)");
    var end = Pattern.compile("(?i)^" + HEAD + "(?:\\h*[:|–—-]|$)");
    for (String raw : text.split("\\R")) {
      String line = raw.strip();
      var heading = start.matcher(line);
      if (heading.find()) {
        active = true;
        line = line.substring(heading.end());
      } else if (end.matcher(line).find()) active = false;
      if (active && !line.isBlank()) out.append(line).append('\n');
    }
    return out.toString().strip();
  }

  List<String> projectSkills(String text) {
    String clean = text
      .replaceAll("(?im)^\\h*future (?:scope|work|plans?)\\h*:?\\h*\\R[^\\n]*", " ")
      .replaceAll("(?i)(?:https?://|www\\.|github\\.com/|gitlab\\.com/)\\S+|\\S+@\\S+", " ")
      .replaceAll("(?i)\\b(?:future (?:scope|work|plans?)|planned|to be added|without|did not use|not using|instead of)\\b[^.\\n;]*", " ")
      .replaceAll("(?i)\\b(?:project|group|team|part|type) [cr]\\b", " ")
      .replaceAll("\\b(?:can|Can|go|rest(?!\\s+apis?\\b)|arm|pic|soc|ble|r|c(?![+#]))\\b", " ");
    return skills(clean).stream()
      .filter(k -> !k.equals("Communication"))
      .toList();
  }

  static String section(String s, String name) {
    return get(
      s,
      "(?s)^\\h*(?:" +
        name +
        ")\\h*:?\\h*\\n?(.*?)(?=^\\h*" +
        HEAD +
        "\\h*(?:[:\\n]|$)|\\z)"
    );
  }

  static String eduBlock(String s) {
    String e = section(s, "education");
    return e.isEmpty() ? s : e;
  }

  Map<String, Object> extract(String text) {
    String s = text.replace("\r", "").strip();
    if (s.length() < 25) throw new IllegalArgumentException(
      "Too little readable text. Use a text-based PDF or DOCX."
    );
    Map<String, Object> p = new LinkedHashMap<>();
    p.put("name", get(s, "\\A(?:Name:\\h*)?([\\p{L} .'-]{3,60})(?:\\n|$)"));
    p.put("email", get(s, "([\\w.+-]+@[\\w.-]+\\.[a-z]{2,})"));
    p.put(
      "phone",
      get(
        s,
        "((?:\\+\\d{1,3}[ -]?)?\\(?\\d{3,5}\\)?[ -]?\\d{3,5}[ -]?\\d{4}|[6-9]\\d{4}[ -]?\\d{5})\\b"
      )
    );
    p.put(
      "degree",
      get(s, "\\b([bm]\\.?\\s?tech|[bm]\\.e|(?-i:BE|ME)|[bm]ca|[bm]\\.?sc)\\b")
        .replace(" ", "")
        .replaceAll("(?i)^b\\.?e$", "BE")
    );
    if (p.get("degree").toString().equals("be")) p.put("degree", "");
    String branch = get(eduBlock(s), "\\b(ECE|EEE|EIE|CSE|IT|MECH|CIVIL)\\b");
    if (s.matches("(?is).*electronics (?:and|&) communication.*")) branch =
      "ECE";
    else if (s.matches("(?is).*computer science.*")) branch = "CSE";
    p.put("branch", branch.toUpperCase(Locale.ROOT));
    String edu = section(s, "Education");
    String year = get(
      s,
      "(?:graduation(?: year)?|class of|batch|passing|expected)\\D{0,10}(20\\d{2})"
    );
    String university = edu.split(
      "(?i)\\b(?:secondary|class [x\\d]|intermediate|ssc|hsc|10th|12th|high school|diploma)",
      2
    )[0];
    if (year.isEmpty()) year = get(university, "(?s).*(20[1-4]\\d)");
    p.put("year", year);
    p.put(
      "cgpa",
      get(
        edu.isBlank() ? s : university,
        "\\bCGPA\\D{0,10}(\\d{1,2}(?:\\.\\d+)?)"
      )
    );
    p.put("percent", get(university, "(\\d{2,3}(?:\\.\\d+)?)\\s*%"));
    p.put("backlogs", get(s, "backlogs?\\D{0,6}(\\d+)"));
    String exp = get(
      s,
      "(\\d{1,2}(?:\\.\\d+)?)\\+?\\s*years? (?:of )?(?:work |professional )?experience"
    );
    if (exp.isEmpty()) exp = get(
      s,
      "(?:years of |professional |total )?experience\\h*[:–-]\\h*(\\d{1,2}(?:\\.\\d+)?)\\h*(?:years?|yrs?)"
    );
    if (exp.isEmpty()) {
      String months = get(
        s,
        "(\\d{1,3})\\s+months? (?:of )?(?:work |professional )?experience"
      );
      if (!months.isBlank()) exp = String.valueOf(
        Math.round((Integer.parseInt(months) * 100.0) / 12) / 100.0
      );
    }
    p.put(
      "experience",
      exp.isEmpty() && s.toLowerCase().contains("fresher") ? "0" : exp
    );
    String projectText = projects(s);
    p.put("projects", projectText);
    p.put("projectSkills", projectSkills(projectText));
    p.put("work", section(s, "(?:work )?experience"));
    p.put("internships", section(s, "internships?"));
    p.put("certifications", section(s, "certifications?"));
    p.put("summary", section(s, "summary|profile|objective"));
    p.put("education", edu);
    var defaults = new ArrayList<String>();
    for (String k : List.of("experience", "backlogs"))
      if (p.get(k).toString().isBlank()) {
        defaults.add(k);
        p.put(k, "0");
      }
    p.put("defaults", defaults);
    p.put("skills", technical(s));
    p.put("original", s);
    return p;
  }

  Map<String, Object> parse(MultipartFile file) throws Exception {
    if (
      file.isEmpty() || file.getSize() > 5242880
    ) throw new IllegalArgumentException(
      "Choose a non-empty PDF or DOCX up to 5 MB."
    );
    String name = Objects.toString(
      file.getOriginalFilename(),
      ""
    ).toLowerCase();
    byte[] bytes = file.getBytes();
    String start = new String(
      bytes,
      0,
      Math.min(bytes.length, 5),
      java.nio.charset.StandardCharsets.US_ASCII
    );
    Parser parser;
    if (name.endsWith(".pdf") && start.equals("%PDF-")) parser =
      new PDFParser();
    else if (name.endsWith(".docx") && start.startsWith("PK")) {
      boolean doc = false;
      int count = 0;
      long size = 0;
      try (var zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
        byte[] buf = new byte[8192];
        for (ZipEntry e; (e = zip.getNextEntry()) != null; ) {
          if (++count > 1000) throw new IOException();
          if (e.getName().equals("word/document.xml")) doc = true;
          for (int n; (n = zip.read(buf)) > 0; ) if (
            (size += n) > 30000000
          ) throw new IOException();
        }
      }
      if (!doc) throw new IOException();
      parser = new OOXMLParser();
    } else throw new IllegalArgumentException(
      "Please choose a valid PDF or DOCX file."
    );
    var body = new BodyContentHandler(60000);
    var context = new ParseContext();
    var config = new org.apache.tika.parser.pdf.PDFParserConfig();
    config.setOcrStrategy(
      org.apache.tika.parser.pdf.PDFParserConfig.OCR_STRATEGY.NO_OCR
    );
    context.set(org.apache.tika.parser.pdf.PDFParserConfig.class, config);
    try {
      parser.parse(
        new ByteArrayInputStream(bytes),
        body,
        new Metadata(),
        context
      );
    } catch (Exception ex) {
      throw new IllegalArgumentException(
        "Cannot read this file. Try a shorter, unlocked PDF or DOCX."
      );
    }
    return extract(body.toString());
  }
}
