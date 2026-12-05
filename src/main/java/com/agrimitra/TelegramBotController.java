package com.agrimitra;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.Semaphore;

@RestController
@RequestMapping("/api/telegram")
public class TelegramBotController {
    private final JdbcTemplate db;
    private final ObjectMapper json;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final Semaphore slots = new Semaphore(2);
    @Value("${TELEGRAM_BOT_TOKEN:}") private String token;
    @Value("${TELEGRAM_WEBHOOK_SECRET:}") private String secret;
    @Value("${GEMINI_API_KEY:}") private String key;
    @Value("${GEMINI_MODEL:gemini-2.5-flash}") private String model;
    public TelegramBotController(JdbcTemplate db, ObjectMapper json) { this.db=db; this.json=json; }

    @PostMapping("/webhook")
    public ResponseEntity<Void> webhook(@RequestHeader(value="X-Telegram-Bot-Api-Secret-Token",defaultValue="") String supplied, @RequestBody JsonNode update) {
        if(secret.isBlank() || !MessageDigest.isEqual(secret.getBytes(StandardCharsets.UTF_8), supplied.getBytes(StandardCharsets.UTF_8))) return ResponseEntity.status(403).build();
        JsonNode msg=update.path("message");
        if(!"private".equals(msg.path("chat").path("type").asText()) || !msg.path("text").isTextual() || !update.path("update_id").isIntegralNumber()) return ResponseEntity.ok().build();
        long chat=msg.path("chat").path("id").asLong(), id=update.path("update_id").asLong();
        String q=msg.path("text").asText().strip();
        if(!slots.tryAcquire()) return ResponseEntity.status(503).build();
        try {
            db.update("INSERT IGNORE INTO telegram_users(chat_id) VALUES(?)",chat);
            String lang=db.queryForObject("SELECT language FROM telegram_users WHERE chat_id=?",String.class,chat);
            String cmd=q.split("\\s+",2)[0].split("@",2)[0].toLowerCase(Locale.ROOT);
            String answer;
            switch(cmd) {
                case "/start", "/help" -> answer="Welcome to AgriMitra! 🌱 Ask a farming question in English or Kannada.\n/start /help /language /english /kannada /website /history /clear /privacy\nAI advice can be inaccurate. Verify important decisions locally. See /privacy before asking.";
                case "/language" -> answer="Choose /english or /kannada (ಕನ್ನಡ).";
                case "/english", "/kannada" -> { db.update("UPDATE telegram_users SET language=? WHERE chat_id=?",cmd.equals("/english")?"en":"kn",chat); answer=cmd.equals("/english")?"English selected.":"ಕನ್ನಡ ಆಯ್ಕೆ ಮಾಡಲಾಗಿದೆ."; }
                case "/website" -> answer="https://agrimitra-ifll.onrender.com";
                case "/privacy" -> answer="Your Telegram chat ID, language, farming questions and AI answers are stored in our database. Questions are sent to Google Gemini for processing. Avoid personal or confidential information. Use /clear to delete stored conversation history; this does not delete Telegram or Google records.";
                case "/clear" -> { db.update("DELETE FROM telegram_chat_history WHERE chat_id=?",chat); answer="Your stored conversation history has been cleared."; }
                case "/history" -> { var rows=db.queryForList("SELECT question,answer FROM telegram_chat_history WHERE chat_id=? ORDER BY id DESC LIMIT 3",chat); StringBuilder b=new StringBuilder(); for(var row:rows) b.append("Q: ").append(row.get("question")).append("\nA: ").append(row.get("answer")).append("\n\n"); answer=b.isEmpty()?"No saved conversations.":b.toString(); }
                default -> {
                    if(q.startsWith("/")) { answer="Unknown command. Use /help."; break; }
                    if(q.isBlank() || q.length()>1000) { answer="Please send a farming question of up to 1000 characters."; break; }
                    var existing=db.queryForList("SELECT answer FROM telegram_chat_history WHERE update_id=? AND chat_id=?",id,chat);
                    if(!existing.isEmpty()) return ResponseEntity.ok().build();
                    Integer count=db.queryForObject("SELECT COUNT(*) FROM telegram_chat_history WHERE chat_id=? AND created >= CURRENT_TIMESTAMP - INTERVAL 1 MINUTE",Integer.class,chat);
                    if(count!=null && count>=3) { answer="Please wait a minute before asking another question."; break; }
                    try { answer=ask(q,lang); } catch(Exception e) { send(chat,"AI service is temporarily unavailable. Please try again later."); return ResponseEntity.ok().build(); }
                    if(db.update("INSERT IGNORE INTO telegram_chat_history(chat_id,update_id,question,answer) VALUES(?,?,?,?)",chat,id,q,answer)==0) return ResponseEntity.ok().build();
                }
            }
            send(chat,answer); return ResponseEntity.ok().build();
        } catch(Exception e) { return ResponseEntity.status(503).build(); }
        finally { slots.release(); }
    }
    private String ask(String question,String lang) throws Exception {
        if(key.isBlank() || !model.matches("[A-Za-z0-9._-]+")) throw new IllegalStateException();
        String language="kn".equals(lang)?"Kannada":"en".equals(lang)?"English":"the user's language";
        String instruction="You are AgriMitra, a farming information assistant for India. Reply in "+language+". Give concise practical agricultural information. Ask for location, crop and symptoms when needed. Do not invent live prices, weather or scheme eligibility. Do not guess pesticide doses; recommend label directions and local agricultural extension advice. Avoid definitive disease diagnoses. Politely redirect unrelated questions.";
        var body=Map.of("systemInstruction",Map.of("parts",List.of(Map.of("text",instruction))),"contents",List.of(Map.of("parts",List.of(Map.of("text",question)))),"generationConfig",Map.of("maxOutputTokens",700));
        var req=HttpRequest.newBuilder(URI.create("https://generativelanguage.googleapis.com/v1beta/models/"+model+":generateContent")).timeout(Duration.ofSeconds(20)).header("Content-Type","application/json").header("x-goog-api-key",key).POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body))).build();
        var response=http.send(req,HttpResponse.BodyHandlers.ofString());
        if(response.statusCode()!=200) throw new IllegalStateException();
        StringBuilder result=new StringBuilder();
        for(JsonNode part:json.readTree(response.body()).path("candidates").path(0).path("content").path("parts")) if(!part.path("thought").asBoolean(false)) result.append(part.path("text").asText(""));
        if(result.isEmpty()) throw new IllegalStateException();
        return result.toString();
    }
    private void send(long chat,String answer) throws Exception {
        if(token.isBlank()) throw new IllegalStateException();
        if(answer.length()>3900) answer=answer.substring(0,3900)+"…";
        var req=HttpRequest.newBuilder(URI.create("https://api.telegram.org/bot"+token+"/sendMessage")).timeout(Duration.ofSeconds(8)).header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(Map.of("chat_id",chat,"text",answer)))).build();
        var response=http.send(req,HttpResponse.BodyHandlers.ofString());
        if(response.statusCode()!=200 || !json.readTree(response.body()).path("ok").asBoolean()) throw new IllegalStateException();
    }
}
