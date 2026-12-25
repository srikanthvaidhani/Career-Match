package career;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.mock.web.MockMultipartFile;

class EngineTest {

  final ObjectMapper om = new ObjectMapper();
  final Resume parser = new Resume(om);
  final Match m = new Match(parser, om);
  final Live live = new Live(om, parser, "", 2);

  EngineTest() throws Exception {}

  ObjectNode json(String text) throws Exception {
    return (ObjectNode) om.readTree(text.replace('\'', '"'));
  }

  @Test
  void dictionary() {
    assertTrue(parser.patterns.size() >= 150);
    assertEquals(List.of("JavaScript"), parser.skills("JS JavaScript"));
    assertEquals(List.of("C++"), parser.skills("C++"));
    assertEquals(List.of("C#"), parser.skills("C#"));
    assertFalse(parser.skills("NoSQL").contains("SQL"));
    assertTrue(
      parser
        .skills("React.js SPI I2C UART C .NET")
        .containsAll(List.of("React", "C", "SPI", "I2C", "UART", ".NET"))
    );
    assertFalse(parser.skills("React Native").contains("React"));
    assertEquals(0, Match.credit(Set.of("MySQL"), "SQL"));
  }

  @Test
  void parseFiles() throws Exception {
    for (String type : List.of("pdf", "docx")) {
      var path = Path.of("../sample-resumes/01-ECE." + type);
      var result = parser.parse(
        new MockMultipartFile(
          "file",
          path.toString(),
          "",
          Files.readAllBytes(path)
        )
      );
      assertEquals("ECE", result.get("branch"));
      assertTrue(result.get("skills").toString().contains("ARM"));
    }
  }

  @Test
  void rejectInvalid() {
    for (byte[] bytes : List.of(
      new byte[0],
      new byte[5242881],
      "%PDF-broken".getBytes(),
      "hello".getBytes()
    ))
      assertThrows(Exception.class, () ->
        parser.parse(new MockMultipartFile("file", "bad.pdf", "", bytes))
      );
    assertThrows(Exception.class, () -> parser.extract(""));
  }

  @Test
  void ranking() throws Exception {
    var candidate = m.read(
      json(
        "{'skills':['Java','Java','Spring Boot','SQL','REST API','JUnit','Git'],'projects':'Java Spring Boot SQL REST API','experience':0,'degree':'B.Tech','branch':'ECE','year':2027,'backlogs':0,'cgpa':8}"
      )
    );
    var fixtures = List.of(json("{'title':'Java Developer','required':['Java','SQL'],'preferred':['Git'],'min':0,'max':1,'degrees':['B.Tech'],'branches':['ECE'],'years':[2027],'backlogs':0,'cgpa':6}"));
    var out = m.rank(candidate, fixtures, "", "");
    assertEquals(1, out.size());
    assertEquals("Java Developer", out.getFirst().path("title").asText());
    assertEquals(100, out.getFirst().path("score").asInt());
    assertEquals("Eligible", out.getFirst().path("eligibility").asText());
    assertEquals(
      out.toString(),
      m.rank(candidate, fixtures, "", "").toString()
    );
    assertTrue(
      out
        .stream()
        .allMatch(
          j -> j.path("score").asInt() >= 0 && j.path("score").asInt() <= 100
        )
    );
  }

  @Test
  void partialAndMissing() throws Exception {
    var candidate = m.read(json("{'skills':['Java'],'experience':0}"));
    var job = json("{'required':['Java','Git']}");
    var result = m.evaluate(candidate, job);
    assertEquals(60, result.path("weight").asInt());
    assertEquals(50, result.path("score").asInt());
    assertEquals(
      0,
      m.evaluate(candidate, json("{'required':['C']}")).path("score").asInt()
    );
    assertTrue(m.evaluate(candidate, json("{}")).path("score").isNull());
    assertEquals(
      "Insufficient information",
      m.evaluate(candidate, json("{'cgpa':8}")).path("eligibility").asText()
    );
  }

  @Test
  void restrictions() throws Exception {
    var p = m.read(
      json("{'experience':0,'branch':'ECE','year':2027,'cgpa':6}")
    );
    for (String rule : List.of(
      "'min':3",
      "'branches':['CSE']",
      "'years':[2026]",
      "'cgpa':7"
    ))
      assertEquals(
        "Not eligible",
        m
          .evaluate(p, json("{" + rule + "}"))
          .path("eligibility")
          .asText()
      );
  }

  @Test
  void liveMapping() throws Exception {
    var jobs = live.decode(
      200,
      "{\"data\":[{\"job_title\":\"Java developer\",\"job_id\":\"1\",\"job_description\":\"Required skills: Java\",\"job_apply_link\":\"https://example.org/job\"},{\"job_title\":\"Closed\",\"job_offer_expiration_datetime_utc\":\"2020-01-01T00:00:00Z\"}]}"
    );
    assertEquals(1, jobs.size());
    var j = jobs.getFirst();
    assertEquals("Java", j.path("required").get(0).asText());
    assertTrue(j.has("url"));
    assertEquals(1, m.rank(m.read(json("{}")), List.of(j, j), "", "").size());
    assertFalse(Live.safe("javascript:alert(1)"));
  }

  @Test
  void liveFailures() {
    assertThrows(Exception.class, () -> live.find("Java", "", 1));
    for (int status : List.of(401, 403, 429, 500, 200))
      assertThrows(Exception.class, () -> live.decode(status, "{}"));
    live.permit();
    assertThrows(Exception.class, live::permit);
  }

  @Test
  void liveSalaryAndRules() throws Exception {
    var data = json(
      "{'data':[{'job_title':'Software engineer','job_description':'Minimum CGPA of 7.5. 2027 graduates only. At least 2 years of experience','job_salary_currency':'INR','job_salary_period':'YEAR','job_min_salary':1200000}]}"
    );
    var j = live.decode(200, data.toString()).getFirst();
    assertEquals(12., j.get("low").asDouble());
    assertEquals(2, j.get("min").asInt());
    assertEquals(7.5, j.get("cgpa").asDouble());
    assertEquals(2027, j.get("years").get(0).asInt());
  }

  @Test
  void nestedSearchResponse() throws Exception {
    var response = json(
      "{'status':'OK','data':{'jobs':[{'job_id':'v2','job_title':'Java Engineer','job_description':'Java SQL','job_apply_link':'https://example.org/jobs/1'}]}}"
    );
    var jobs = live.decode(200, response.toString());
    assertEquals(1, jobs.size());
    assertEquals("Java Engineer", jobs.getFirst().path("title").asText());
    assertEquals(
      "https://example.org/jobs/1",
      jobs.getFirst().path("url").asText()
    );
    assertEquals(
      1,
      m.rank(m.read(json("{'skills':['Java']}")), jobs, "", "").size()
    );
  }

  @Test
  void emptySearchAndMalformedDataAreDifferent() throws Exception {
    assertTrue(
      live
        .decode(200, json("{'status':'OK','data':{'jobs':[]}}").toString())
        .isEmpty()
    );
    assertThrows(IllegalArgumentException.class, () ->
      live.decode(200, json("{'data':{'jobs':null}}").toString())
    );
    assertThrows(IllegalArgumentException.class, () ->
      live.decode(200, json("{'status':'ERROR','data':{'jobs':[]}}").toString())
    );
  }

  @Test
  void separated() {
    assertEquals(
      List.of("Java", "JS", "Zig", "C++", "MySQL"),
      parser.technical(
        "Summary\nReact\nTechnical Skills:\nProgramming Languages: Java, JS; JavaScript • Zig | C++\nDatabases: MySQL\nProjects: Docker\nPython\nEducation\nC"
      )
    );
    assertTrue(parser.technical("Experience\nJava\nProjects\nSQL").isEmpty());
    assertEquals(List.of("Embedded C"), parser.skills("Embedded C"));
    var data = parser.extract(
      "Tess Sample\nEducation\nB.Tech 2027\nIntermediate 95%\nSkills: SQL\nProjects: HTML"
    );
    assertEquals("", data.get("percent"));
    assertEquals("0", data.get("experience"));
    assertEquals("0", data.get("backlogs"));
  }

  @Test
  void weights() throws Exception {
    var job = json(
      "{'required':['SQL','Java','Git','REST API','Spring Boot'],'min':2,'cgpa':7}"
    );
    for (String proj : List.of("Spring Boot", "SQL", "")) {
      var p = m.read(
        json(
          "{'skills':['Java','SQL','Git'],'projects':'" +
            proj +
            "','experience':1,'cgpa':8}"
        )
      );
      assertEquals(64, m.evaluate(p, job).path("score").asInt());
    }
    assertTrue(
      m
        .evaluate(
          m.read(json("{'skills':['JS']}")),
          json("{'required':['JavaScript']}")
        )
        .path("score")
        .isNull()
    );
  }

  @Test
  void liveRanges() throws Exception {
    var jobs = live.decode(
      200,
      json(
        "{'data':{'jobs':[{'job_title':'Senior Engineer 5+ years','job_salary_currency':'USD','job_salary_period':'YEAR','job_min_salary':80000,'job_description':'We use Git. Required skills: SQL, JS.'},{'job_title':'Developer','job_description':'0–1 years of experience. Docker preferred.'}]}}"
      ).toString()
    );
    assertEquals(5, jobs.get(0).path("min").asInt());
    assertEquals(80000, jobs.get(0).path("low").asInt());
    assertEquals(2, jobs.get(0).path("required").size());
    assertEquals(1, jobs.get(1).path("max").asInt());
    assertEquals(0, jobs.get(1).path("required").size());
  }

  @Test
  void boundaryCases() {
    assertEquals(
      List.of(
        "JavaScript",
        "C++",
        "C#",
        "MySQL",
        "NoSQL",
        "Embedded C",
        "React Native",
        "Spring Boot",
        "GitHub",
        ".NET"
      ),
      parser.technical(
        "Technical Expertise:\n• JavaScript | C++ | C#; MySQL,NoSQL\nEmbedded C; React Native, Spring Boot, GitHub, .NET\nhttps://a.org/SQL\njava@example.com\nAcademic Projects: Python"
      )
    );
    assertTrue(
      parser
        .technical("Projects\nDeveloped with Java.\nEducation\nCSE")
        .isEmpty()
    );
    var data = parser.extract(
      "Person Example\nExperience: 2.5 years\nBacklogs: 2\nTechnical Skills: Java"
    );
    assertEquals("2.5", data.get("experience"));
    assertEquals("2", data.get("backlogs"));
  }

  @Test
  void normalized() throws Exception {
    var j = json("{'required':['JavaScript','AWS','Git'],'min':0,'max':2}");
    var user = json(
      "{'skills':['JS','Amazon Web Services','Git'],'experience':1}"
    );
    assertEquals(100, m.evaluate(m.read(user), j).path("score").asInt());
    user.putArray("skills").add("Java");
    assertEquals(29, m.evaluate(m.read(user), j).path("score").asInt());
    user.withArray("skills").add("Git");
    assertEquals(53, m.evaluate(m.read(user), j).path("score").asInt());
    var d = json("{'defaults':['backlogs'],'backlogs':0}");
    assertEquals(
      "Insufficient information",
      m.evaluate(m.read(d), json("{'backlogs':0}")).path("eligibility").asText()
    );
  }

  @Test
  void countryQueryAndOfflineFailure() throws Exception {
    var test = new Live(new ObjectMapper(), parser, "test", 5) {
      @Override
      java.net.http.HttpResponse<String> send(
        java.net.http.HttpRequest request
      ) throws Exception {
        String query = request.uri().getRawQuery();
        assertTrue(query.contains("country=ca"));
        assertTrue(
          query.endsWith("&query=Java+Developer+fresher+entry+level+in+Canada")
        );
        assertFalse(query.contains("India"));
        throw new java.io.IOException("offline");
      }
    };
    var fail = assertThrows(IllegalArgumentException.class, () ->
      test.find("Java Developer fresher entry level", "CA", 1)
    );
    assertTrue(fail.getMessage().contains("connection"));
  }

  @Test
  void experienceWords() throws Exception {
    for (String term : List.of(
      "minimum 3 years",
      "at least 3 years of relevant experience",
      "3+ yrs",
      "3 to 5 years"
    )) {
      var j = live
        .decode(
          200,
          json(
            "{'data':[{'job_title':'Developer','job_description':'" +
              term +
              "'}]}"
          ).toString()
        )
        .getFirst();
      assertEquals(3, j.path("min").asInt());
    }
  }

  @Test
  void proficiency() throws Exception {
    var skills = parser.technical(
      "Technical Skills: Core Java, Java (Advanced), Python(Basics), ReactJS, React Native, Java Collections Framework"
    );
    assertEquals(
      List.of(
        "Core Java",
        "Python(Basics)",
        "ReactJS",
        "React Native",
        "Java Collections Framework"
      ),
      skills
    );
    assertEquals("Python", parser.canonical("Python(Basics)"));
    assertEquals("Java", parser.canonical("Java (Advanced)"));
    assertEquals("Java", parser.canonical("Core Java"));
    assertEquals("React", parser.canonical("ReactJS"));
    assertEquals(
      "Java Collections Framework",
      parser.canonical("Java Collections Framework")
    );
    assertEquals(
      100,
      m
        .evaluate(
          m.read(json("{'skills':['Core Java','Python(Basics)']}")),
          json("{'required':['Java','Python']}")
        )
        .path("score")
        .asInt()
    );
  }

  @Test
  void nextCursorAndCompany() throws Exception {
    var seen = new ArrayList<String>();
    var stub = new Live(om, parser, "test", 10) {
      @Override
      synchronized void permit() {}

      @Override
      java.net.http.HttpResponse<String> send(java.net.http.HttpRequest req) {
        seen.add(req.uri().getRawQuery());
        @SuppressWarnings("unchecked")
        var response =
          (java.net.http.HttpResponse<String>) java.lang.reflect.Proxy.newProxyInstance(
            getClass().getClassLoader(),
            new Class[] { java.net.http.HttpResponse.class },
            (o, method, args) ->
              switch (method.getName()) {
                case "statusCode" -> 200;
                case "body" -> "{\"data\":{\"jobs\":[],\"cursor\":" +
                  (seen.size() == 1 ? "\"abc+/=\"" : "null") +
                  "}}";
                default -> null;
              }
          );
        return response;
      }
    };
    var controller = new Career(parser, m, stub, "");
    var profile = json(
      "{'degree':'B.Tech','branch':'ECE','skills':['Core Java','Spring Boot','SQL'],'year':2027,'percent':'N/A','cgpa':8,'experience':0,'backlogs':0}"
    );
    var page = (Map<?, ?>) controller.search(
      new Career.Search(
        profile,
        true,
        "Java Developer",
        "IN",
        "TCS",
        "Hyderabad",
        "",
        false
      )
    );
    assertFalse(page.get("cursor").toString().isEmpty());
    String base = "country=in&language=en&query=Java+Developer+Fresher+at+Tata+Consultancy+Services+in+Hyderabad%2C+India";
    assertEquals(List.of(base + "+via+LinkedIn", base + "+via+Unstop", base), seen);
    assertFalse(seen.getFirst().contains("cursor="));
    var next = (Map<?, ?>) controller.search(
      new Career.Search(
        profile,
        true,
        "Java Developer",
        "IN",
        "TCS",
        "Hyderabad",
        page.get("cursor").toString(),
        false
      )
    );
    assertEquals("", next.get("cursor"));
    assertTrue(seen.getLast().contains("cursor=abc%2B%2F%3D"));
    assertFalse(seen.getLast().contains("page="));
    assertThrows(IllegalArgumentException.class, () ->
      controller.search(
        new Career.Search(profile, true, "", "ALL", "", "", "", false)
      )
    );
    assertEquals(4, seen.size()); // Three first-page searches and one LinkedIn continuation.
    assertTrue(seen.getLast().endsWith("+via+LinkedIn"));
  }

  @Test
  void requiredList() throws Exception {
    var node = om.createObjectNode();
    node
      .putArray("data")
      .addObject()
      .put("job_title", "Trainee")
      .put(
        "job_description",
        "Required skills:\n- Python\n- SQL\nPreferred skills:\n- Docker\nBenefits:\n- AWS"
      );
    var role = live.decode(200, node.toString()).getFirst();
    assertEquals(List.of("Python", "SQL"), Match.list(role, "required"));
  }

  @Test
  void fresherGateAndSources() throws Exception {
    var jobs = live.decode(
      200,
      json(
        "{'data':{'jobs':[{'job_title':'Java Intern','apply_options':[{'apply_link':'https://example.org/job'},{'apply_link':'javascript:alert(1)'}]},{'job_title':'Junior Developer','job_description':'Minimum 2 years of experience'},{'job_title':'Analyst'},{'job_title':'Trainee','job_description':'0-2 years of experience'},{'job_title':'Graduate Engineer','job_description':'6 months of experience required'}]}}"
      ).toString()
    );
    assertTrue(Live.forFreshers(jobs.get(0)));
    assertEquals(1, jobs.get(0).path("portals").size());
    assertFalse(Live.forFreshers(jobs.get(1)));
    assertFalse(Live.forFreshers(jobs.get(2)));
    assertTrue(Live.forFreshers(jobs.get(3)));
    assertFalse(Live.forFreshers(jobs.get(4)));
    assertFalse(Live.forFreshers(jobs.get(0).put("senior", true)));
  }

  @Test
  void riskReasons() {
    var job = om
      .createObjectNode()
      .put(
        "description",
        "Pay registration fee. Security deposit. Guaranteed selection. Share your OTP. WhatsApp only. Earn ₹20,000 daily."
      )
      .put("url", "https://bit.ly/apply");
    Risk.inspect(job);
    assertEquals(6, job.path("warnings").size());
    job
      .put(
        "description",
        "We never ask for registration fees. No security deposit. Do not share OTP."
      )
      .remove("url");
    Risk.inspect(job);
    assertEquals(0, job.path("warnings").size());
  }

  @Test
  void secondaryIndia() throws Exception {
    var jooble = new Jooble(live, "dummy");
    var page = jooble.decode(
      json(
        "{'jobs':[{'id':4,'company':'Acme','title':'Java Intern','snippet':'<b>Registration fee required</b>','link':'https://example.org/apply','source':'Board'}],'totalCount':23}"
      ).toString(),
      1
    );
    assertEquals("2", page.cursor());
    var j = page.jobs().getFirst();
    assertEquals("Acme", Match.str(j, "company"));
    assertTrue(Live.forFreshers(j));
    Risk.inspect(j);
    assertEquals(1, j.path("warnings").size());
  }

  @Test
  void fallbackCacheAndIsolation() throws Exception {
    var observations = new ArrayList<String>();
    var stub = new Live(om, parser, "test", 5) {
      @Override
      Batch fetch(String terms, String country, String town, String token) {
        observations.add(terms);
        throw new IllegalArgumentException("private error");
      }
    };
    var d = new Discovery(
      m,
      stub,
      new Jooble(stub, "test") {
        @Override
        Live.Batch fetch(String terms, String town, int page) throws Exception {
          observations.add("jooble");
          return decode(
            json(
              "{'jobs':[{'title':'Java Intern','company':'TCS','link':'https://unstop.com/jobs/1','snippet':'Guaranteed selection'}]}"
            ).toString(),
            1
          );
        }
      }
    );
    var person = m.read(json("{'skills':['Java','SQL']}"));
    assertEquals(3, d.roles(person).size());
    for (int i = 0; i < 2; i++) {
      var output = d.search(person, "Java Developer", "", "", "IN", "");
      assertTrue(output.toString().contains("Jooble"));
      assertFalse(output.toString().contains("private error"));
    }
    assertEquals(1, Collections.frequency(observations, "jooble"));
    assertEquals(true, ((Map<?,?>)d.search(person, "Java Developer", "", "", "US", "")).get("partial"));
    assertEquals(1, Collections.frequency(observations, "jooble"));
  }

  @Test
  void mergeSources() throws Exception {
    var stub = new Live(om, parser, "test", 5) {
      @Override
      Batch fetch(
        String terms,
        String country,
        String town,
        String token
      ) throws Exception {
        return new Batch(
          decode(
            200,
            json(
              "{'data':[{'job_title':'Java Intern','employer_name':'TCS','job_apply_link':'https://linkedin.com/jobs/1'}]}"
            ).toString()
          ),
          ""
        );
      }
    };
    var d = new Discovery(
      m,
      stub,
      new Jooble(stub, "test") {
        @Override
        Live.Batch fetch(String terms, String town, int page) throws Exception {
          return decode(
            json(
              "{'jobs':[{'title':'Java Intern','company':'TCS','source':'LinkedIn','link':'https://linkedin.com/jobs/1'},{'title':'Java Trainee','company':'Accenture','link':'https://unstop.com/jobs/2'},{'title':'Senior Engineer'}]}"
            ).toString(),
            1
          );
        }
      }
    );
    var result = (Map<?, ?>) d.search(
      m.read(json("{'skills':['Java']}")),
      "Java Developer",
      "",
      "",
      "IN",
      ""
    );
    assertEquals(2, ((List<?>) result.get("jobs")).size());
  }

  @Test
  void employerRecognition() {
    for (String name : Employers.NAMES)
      assertEquals(name, Employers.key(name + " India Pvt. Ltd."));
    assertEquals("Tata Consultancy Services", Employers.key("TCS Limited"));
    assertEquals("Accenture", Employers.key("Accenture Solutions Pvt Ltd"));
    assertEquals("HCLTech", Employers.key("HCL Technologies Limited"));
    assertFalse(
      Employers.NAMES.contains(Employers.key("TCS Staffing Partner"))
    );
    assertFalse(
      Employers.NAMES.contains(Employers.key("Google Career Coaching"))
    );
  }

  @Test
  void selectedCompaniesAndPlatforms() throws Exception {
    ProjectCheck.main(new String[0]);
    Focus.main(new String[0]);
  }

  @Test
  void platformDestinationsAndDistinctJobs() throws Exception {
    var data = json(
      "{'data':[{'job_id':'42','job_title':'Developer Intern','job_publisher':'LinkedIn','job_apply_link':'https://linkedin.com/jobs/1','apply_options':[{'publisher':'Naukri','apply_link':'https://www.naukri.com/opening'},{'publisher':'Indeed','apply_link':'https://indeed.com/post'},{'publisher':'Employer','apply_link':'https://example.org/careers/1','is_direct':true}]}]}"
    );
    var list = live.decode(200, data.toString());
    assertEquals(4, list.size());
    assertEquals("LinkedIn", Match.str(list.getFirst(), "source"));
    assertEquals(
      "https://www.naukri.com/opening",
      Match.str(list.get(1), "url")
    );
    assertEquals(7, list.getLast().path("boardRank").asInt());
    list.add(list.getFirst().deepCopy());
    list.add(
      list
        .getFirst()
        .deepCopy()
        .put("id", "43")
        .put("url", "https://linkedin.com/jobs/2")
    );
    assertEquals(5, m.rank(m.read(json("{}")), list, "", "").size());
  }

  @Test
  void projectionUsesOriginalWeights() throws Exception {
    var j = json(
      "{'required':['SQL','Java','Git'],'min':0,'degrees':['B.Tech']}"
    );
    var p = json("{'skills':['Java'],'experience':0,'degree':'B.Tech'}");
    var scored = m.evaluate(m.read(p), j);
    assertEquals(
      scored.path("score").asInt(),
      scored.path("projections").get(0).asInt()
    );
    p.withArray("skills").add("SQL");
    assertEquals(
      m.evaluate(m.read(p), j).path("score").asInt(),
      scored.path("projections").get(1).asInt()
    );
    assertEquals(100, scored.path("projections").get(2).asInt());
  }

  @Test
  void queriesPreferredAndOpenMarket() throws Exception {
    var sent = new ArrayList<String>();
    var stub = new Live(om, parser, "test", 20) {
      @Override
      Batch fetch(String terms, String country, String town, String token) {
        sent.add(terms);
        return new Batch(List.of(), "");
      }
    };
    var d = new Discovery(m, stub, new Jooble(stub, ""));
    String cursor = "";
    do {
      var page = (Map<?, ?>) d.search(
        m.read(json("{'skills':['Java']}")),
        "",
        "",
        "",
        "IN",
        cursor
      );
      cursor = page.get("cursor").toString();
    } while (!cursor.isBlank());
    assertTrue(sent.stream().anyMatch(t -> !t.contains(" via ")));
    for (String name : List.of("LinkedIn","Unstop"))
      assertTrue(sent.stream().anyMatch(term -> term.endsWith(" via " + name)));
  }
}
