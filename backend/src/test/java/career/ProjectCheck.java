package career;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.*;

public class ProjectCheck {
  public static void main(String[] args) throws Exception {
    var om = new ObjectMapper();
    var parser = new Resume(om);
    var matcher = new Match(parser, om);
    var data = parser.extract("""
        Test Candidate
        Technical Skills: Core Java, JS
        Academic Projects
        Built a portal using Java, JavaScript and Spring Boot.
        Users can go to https://github.com/org/Python
        Future scope: AWS and Docker
        Education
        B.Tech 2027 SQL
        Personal Projects
        Used React.js with PostgreSQL.
        Internships
        Kubernetes
        """);
    ObjectNode profile = om.valueToTree(data);
    var all = matcher.read(profile);
    System.out.println(profile.get("skills")+" / "+profile.get("projectSkills"));
    assert all.skills().equals(Set.of("Java","JavaScript","Spring Boot","React","PostgreSQL")) : all.skills();
    var job = om.createObjectNode();
    job.putArray("required").add("Java").add("Spring Boot");
    assert matcher.evaluate(all,job).path("score").asInt()==100;
    profile.putArray("projectSkills").add("Java").add("JS");
    assert matcher.evaluate(matcher.read(profile),job).path("score").asInt()==50;
    assert parser.projectSkills("Built an ESP32 device with Embedded C and MQTT").containsAll(List.of("ESP32","Embedded C","MQTT"));
    assert parser.projectSkills("Built with c++ and c#").containsAll(List.of("C++","C#"));
    assert parser.projectSkills("Future work:\nDocker and AWS").isEmpty();
    assert parser.projectSkills("").isEmpty();
    System.out.println("Project checks passed, score 50 to 100 and back.");
  }
}
