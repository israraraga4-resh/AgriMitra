package com.agrimitra;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.net.http.*;
import java.time.Duration;
import com.fasterxml.jackson.databind.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
@RestController
public class MarketController {
 @Value("${MARKET_API_KEY:}") String key;
 @GetMapping("/api/market") public JsonNode market(@RequestParam String commodity,@RequestParam(defaultValue="Karnataka") String state) {
  if(key.isBlank()) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Market API key not configured");
  try {
   String url="https://api.data.gov.in/resource/9ef84268-d588-465a-a308-a864a43d0070?format=json&limit=30&api-key="+enc(key)+"&filters%5Bstate%5D="+enc(state)+"&filters%5Bcommodity%5D="+enc(commodity);
   var response=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build().send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(15)).GET().build(),HttpResponse.BodyHandlers.ofString());
   if(response.statusCode()!=200) throw new IllegalStateException();
   var records=new ObjectMapper().readTree(response.body()).get("records"); if(records==null||!records.isArray())throw new IllegalStateException(); return records;
  }catch(Exception e){throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"Market provider unavailable");}
 }
 private String enc(String s){return URLEncoder.encode(s,StandardCharsets.UTF_8);}
}
