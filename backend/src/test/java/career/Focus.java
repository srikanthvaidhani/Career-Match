package career;
import java.util.*;
import java.nio.file.*;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
public class Focus{
 public static void main(String[] args)throws Exception{
 var om=new ObjectMapper();var parser=new Resume(om);var m=new Match(parser,om);
 var sent=new ArrayList<String>();
 var rows=new ArrayList<ObjectNode>();
 var stub=new Live(om,parser,"fake",20){
  Batch fetch(String role,String country,String town,String token){
   sent.add(role);
   if(role.endsWith("via LinkedIn"))throw new IllegalArgumentException("simulated failure");
   return new Batch(rows,"");
  }
 };
 var p=new Match.Profile(om.createObjectNode(),Set.of("Java"));
 var d=new Discovery(m,stub,new Jooble(stub,""));
 if(args.length>0){
 rows.addAll(stub.decode(200,Files.readString(Path.of(args[0]))));
 assert rows.size()==8;
 assert ((List<?>)((Map<?,?>)d.search(p,"Developer","","","IN","")).get("jobs")).size()==8;
 System.out.println("8 out-of-list LinkedIn roles retained as alternatives");
 }
 rows.clear();
 for(String host:List.of("in.linkedin.com","unstop.com","indeed.com","linkedin.com.test.org","fakeunstop.com"))
 for(String org:List.of("TCS","TCS Staffing Partner","Accenture","Local"))
 for(int n:List.of(0,4))
 rows.add(om.createObjectNode().put("title","Java Developer").put("company",org).put("min",n).put("source","LinkedIn").put("url","https://"+host+"/jobs/"+n));
 String cursor="";int count=0;
 do{
 var res=(Map<?,?>)d.search(p,"Java Engineer","","","IN",cursor);
 for(Object row:(List<?>)res.get("jobs")){
  var j=(ObjectNode)row;
  assert j.path("min").asInt()==0;
  if(j.path("priorityListing").asBoolean()){
  assert j.path("topCompany").asBoolean();
  assert j.path("url").asText().startsWith("https://in.linkedin.com/") || j.path("url").asText().startsWith("https://unstop.com/");
  }
 }
 if(count++==0) {
   var listings = (List<?>)res.get("jobs");
   assert listings.size()==20;
   assert listings.stream().filter(r -> ((ObjectNode)r).path("priorityListing").asBoolean()).count()==4;
 }
 cursor=res.get("cursor").toString();
 }while(!cursor.isEmpty());
 for(String org:Employers.NAMES)for(String board:List.of("LinkedIn","Unstop"))
 assert sent.stream().anyMatch(q->q.endsWith(" at "+org+" via "+board));
 assert ((List<?>)((Map<?,?>)d.search(p,"Java Engineer","TCS","","IN","")).get("jobs")).size()==5;
 System.out.println("Passed source, employer, experience, pagination, isolation and single employer checks");
 }}
