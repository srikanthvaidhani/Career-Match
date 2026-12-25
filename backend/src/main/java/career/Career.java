package career;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.*;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@SpringBootApplication
@RestController
@RequestMapping("/api")
public class Career {

  public static void main(String[] args) {
    SpringApplication.run(Career.class, args);
  }

  private final Resume resume;
  private final Match match;
  private final Live live;

  final Discovery discovery;

  Career(
    Resume r,
    Match m,
    Live l,
    @org.springframework.beans.factory.annotation.Value(
      "${JOOBLE_API_KEY:}"
    ) String key
  ) {
    discovery = new Discovery(m, l, new Jooble(l, key));

    resume = r;
    match = m;
    live = l;
  }

  @GetMapping("/health")
  Map<String, Object> health() {
    return Map.of(
      "ready",
      true,
      "mode",
      "live",
      "live",
      (live.ready() || discovery.jooble.ready()),
      "jobs",
      0
    );
  }

  @PostMapping("/parse")
  Object upload(@RequestParam("file") MultipartFile file) throws Exception {
    return resume.parse(file);
  }

  @PostMapping("/project-skills")
  Object projectSkills(@RequestBody ObjectNode data) {
    String text = Match.str(data, "projects");
    if (text.length() > 100000) throw new IllegalArgumentException("Shorten the project description.");
    return resume.projectSkills(text);
  }

  record Search(
    @NotNull ObjectNode profile,
    boolean live,
    @Size(max = 70) String role,
    @Size(max = 60) String location,
    @Size(max = 100) String company,
    @Size(max = 100) String town,
    @Size(max = 8192) String cursor,
    boolean experienced
  ) {}

  @PostMapping("/search")
  Object search(@Valid @RequestBody Search q) throws Exception {
    if (
      q.profile.toString().length() > 100000 ||
      q.profile.path("skills").size() + q.profile.path("projectSkills").size() > 300
    ) throw new IllegalArgumentException(
      "Shorten the profile before searching."
    );
    String role = Objects.toString(q.role, "").strip(),
      location = Objects.toString(q.location, "").strip();

    var p = q.profile;
    if (
      !Locale.getISOCountries(Locale.IsoCountryCode.PART1_ALPHA2).contains(
        location
      )
    ) throw new IllegalArgumentException("Select a country.");
    if (
      Match.str(p, "degree").isBlank() ||
      Match.str(p, "branch").isBlank() ||
      !Match.str(p, "year").matches("[12]\\d{3}") ||
      !Match.str(p, "backlogs").matches("\\d+") ||
      Match.num(p, "experience") == null ||
      !p.path("skills").isArray() ||
      (p.path("defaults").size() > 0 && !p.path("verified").asBoolean())
    ) throw new IllegalArgumentException(
      "Check your required profile details and confirm default values."
    );
    for (String k : List.of("cgpa", "percent")) {
      if (Match.str(p, k).equals("N/A")) continue;
      var n = Match.num(p, k);
      if (
        n == null || n > (k.equals("cgpa") ? 10 : 100)
      ) throw new IllegalArgumentException("Check your degree marks.");
    }
    if (role.equals("Automatically recommend based on resume")) role = "";
    var candidate = match.read(q.profile);
    if (candidate.skills().isEmpty()) throw new IllegalArgumentException(
      "Add at least one skill first."
    );

    String company = Objects.toString(q.company, "").strip();
    String town = Objects.toString(q.town, "").strip();
    if (company.equalsIgnoreCase("TCS")) company = "Tata Consultancy Services";
    return discovery.search(
      candidate,
      role,
      company,
      town,
      location,
      Objects.toString(q.cursor, "")
    );
  }

  @ExceptionHandler(Exception.class)
  ResponseEntity<?> problem(Exception e) {
    String msg =
      e instanceof IllegalArgumentException &&
      e.getClass() == IllegalArgumentException.class
        ? e.getMessage()
        : "Could not process this request. Check the file format, size (5 MB) or profile fields.";
    return ResponseEntity.badRequest().body(
      Map.of("message", Objects.toString(msg, "Invalid input."))
    );
  }
}

interface Provider {
  List<ObjectNode> find(String role, String city, int page) throws Exception;
}

