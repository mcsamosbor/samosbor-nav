package ru.samosbor.nav;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.ConnectException;
import java.net.URI;
import java.net.UnknownHostException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import javax.net.ssl.SSLException;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
final class FishAlice {
   private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(12L)).followRedirects(Redirect.NORMAL).build();
   private static final String ENDPOINT = "https://api.fish.audio/v1/tts";
   private static final String MODEL_FREE = "s2.1-pro-free";
   private static final String MODEL_PAID = "s2.1-pro";
   private static final int MSG_MAX = 120;
   private static volatile String lastError = "";

   static String model() {
      return Voice.get().fishId;
   }

   private FishAlice() {
   }

   static String lastError() {
      return lastError.isBlank() ? "алиса не ответила" : lastError;
   }

   static boolean hasKey() {
      String s = key();
      return s != null && !s.isBlank();
   }

   static String key() {
      if (GridConfig.fishKey != null && !GridConfig.fishKey.isBlank()) {
         return GridConfig.fishKey.trim();
      }

      String s = System.getenv("FISH_API_KEY");
      return s == null ? "" : s.trim();
   }

   static String status() {
      return hasKey() ? "fish · " + Voice.get().label() + " · ключ есть" : "fish · нет ключа";
   }

   static byte[] speak(String text) {
      String s = key();
      if (s.isBlank()) {
         lastError = "нет ключа: настройки (≡) → озвучка → «сайт», потом вставь ключ";
         return null;
      }

      lastError = "";
      byte[] abyte = request(s, text, "s2.1-pro-free");
      if (abyte == null || looksJson(abyte)) {
         abyte = request(s, text, "s2.1-pro");
      }

      if (abyte == null) {
         return null;
      } else if (looksJson(abyte)) {
         lastError = scrub(jsonMsg(abyte), s);
         return null;
      } else if (abyte.length < 64) {
         lastError = "алиса вернула пусто";
         return null;
      } else {
         lastError = "";
         return abyte;
      }
   }

   private static byte[] request(String token, String text, String model) {
      try {
         JsonObject jsonobject = new JsonObject();
         jsonobject.addProperty("text", text);
         jsonobject.addProperty("reference_id", model());
         jsonobject.addProperty("format", "wav");
         jsonobject.addProperty("normalize", true);
         HttpRequest httprequest = HttpRequest.newBuilder(URI.create("https://api.fish.audio/v1/tts"))
            .timeout(Duration.ofSeconds(45L))
            .header("Authorization", "Bearer " + token)
            .header("Content-Type", "application/json")
            .header("model", model)
            .POST(BodyPublishers.ofString(jsonobject.toString(), StandardCharsets.UTF_8))
            .build();
         HttpResponse<byte[]> httpresponse = HTTP.send(httprequest, BodyHandlers.ofByteArray());
         byte[] abyte = httpresponse.body();
         if (abyte == null) {
            lastError = httpMsg(httpresponse.statusCode(), "");
            return null;
         } else if (httpresponse.statusCode() / 100 != 2) {
            lastError = httpMsg(httpresponse.statusCode(), scrub(jsonMsg(abyte), token));
            return abyte;
         } else {
            return abyte;
         }
      } catch (InterruptedException interruptedexception) {
         Thread.currentThread().interrupt();
         lastError = "озвучка прервана";
         return null;
      } catch (Exception exception) {
         lastError = netMsg(exception);
         NavIo.warnOnce("fish-" + exception.getClass().getSimpleName(), "озвучка: запрос к сервису не прошёл — " + lastError, exception);
         return null;
      }
   }

   private static String httpMsg(int code, String detail) {
      String s = switch (code) {
         case 401, 403 -> "ключ озвучки не подошёл: настройки (≡) → озвучка, вставь ключ заново";
         case 402 -> "на счёте озвучки нет средств";
         case 404 -> "сервис озвучки не нашёл такой голос";
         case 422 -> "сервис не принял текст фразы";
         case 429 -> "слишком много запросов: подожди немного";
         default -> code / 100 == 5 ? "сервис озвучки не отвечает, это не у тебя" : "озвучка отказала (" + code + ")";
      };
      return detail != null && !detail.isBlank() ? s + " · " + detail : s;
   }

   private static String netMsg(Exception e) {
      if (e instanceof HttpTimeoutException) {
         return "сервис озвучки не ответил за 45 секунд";
      } else if (e instanceof UnknownHostException) {
         return "не находится api.fish.audio · проверь интернет или DNS";
      } else if (e instanceof ConnectException) {
         return "не удалось соединиться с сервисом озвучки";
      } else if (e instanceof SSLException) {
         return "сеть рвёт защищённое соединение с сервисом озвучки";
      } else {
         return e instanceof IOException ? "связь с сервисом озвучки оборвалась" : "озвучка не сработала, подробности в логе";
      }
   }

   private static String scrub(String text, String token) {
      if (text != null && !text.isBlank()) {
         String s = text;
         if (token != null && token.length() >= 6) {
            s = s.replace(token, "***");
         }

         return s;
      } else {
         return "";
      }
   }

   private static boolean looksJson(byte[] body) {
      if (body != null && body.length >= 2) {
         int i = 0;

         while (i < body.length && body[i] <= 32) {
            i++;
         }

         return i < body.length && body[i] == 123;
      } else {
         return false;
      }
   }

   private static String jsonMsg(byte[] body) {
      String s = new String(body, StandardCharsets.UTF_8);

      try {
         JsonObject jsonobject = JsonParser.parseString(s).getAsJsonObject();
         if (jsonobject.has("message")) {
            return jsonobject.get("message").getAsString();
         }

         if (jsonobject.has("error")) {
            return jsonobject.get("error").getAsString();
         }

         if (jsonobject.has("detail")) {
            return jsonobject.get("detail").toString();
         }
      } catch (Exception exception) {
         NavIo.warnOnce("fish-json", "озвучка: ответ сервиса не разобрался как json", exception);
      }

      String s1 = s.replaceAll("\\s+", " ").trim();
      if (s1.isEmpty()) {
         return "ошибка озвучки";
      } else {
         return s1.length() > 120 ? s1.substring(0, 120) + "…" : s1;
      }
   }
}
