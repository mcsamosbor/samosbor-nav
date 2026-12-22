package ru.samosbor.nav;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.Blaze3D;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;

/**
 * Вход картографа через Discord: тот же, что на сайте карты (Supabase Auth, PKCE). Браузер возвращает одноразовый
 * код на адрес этого компьютера, мод меняет его на ключ доступа. Пароля мод не видит, а ключ держит только в памяти:
 * папкой сборки часто делятся, и ключ редактора в ней лежать не должен. Поэтому вход нужен один раз за запуск игры.
 */
@Environment(EnvType.CLIENT)
final class Account {
   static final int PORT = 47829;
   /** Адрес добавлен в Supabase: Authentication → URL Configuration → Redirect URLs. */
   static final String CALLBACK = "http://127.0.0.1:" + PORT + "/callback";
   private static final String KEY = "sb_publishable_rLlqUor9OeTy_EkqFUBZhQ_rb5ON9aY";
   private static final int WAIT_MS = 180_000;
   private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15L)).build();
   private static final ExecutorService POOL = Executors.newCachedThreadPool(r -> {
      Thread thread = new Thread(r, "samosbor-account");
      thread.setDaemon(true);
      return thread;
   });
   /** Меняется только в тестах. */
   static String api = "https://ywjyqxjowzaxnqipktfj.supabase.co";
   /** Меняется только в тестах: проверка этажей без входа. */
   static boolean open;
   private static volatile State state = State.OUT;
   private static volatile String name = "";
   private static volatile String error = "";
   private static volatile String access = "";
   private static volatile String refresh = "";
   private static volatile long expiresAt;
   private static volatile String userId = "";
   private static volatile Set<String> roles = Set.of();
   private static volatile ServerSocket waiting;

   private Account() {
   }

   enum State {
      OUT,
      WAITING,
      IN
   }

   static State state() {
      return state;
   }

   static String userId() {
      return userId;
   }

   static boolean editor() {
      return state == State.IN && (roles.contains("editor") || roles.contains("admin"));
   }

   /** Проверять этажи и записывать торгоматы можно только картографам. */
   static boolean cartographer() {
      return open || editor();
   }

   static String status() {
      return switch (state) {
         case OUT -> error.isEmpty() ? "вход не выполнен" : error;
         case WAITING -> "жду вход в браузере…";
         case IN -> name + (editor() ? " · редактор" : " · нет роли редактора, её дают в Discord картографов");
      };
   }

   static void login() {
      if (state == State.WAITING) {
         return;
      }

      state = State.WAITING;
      error = "";
      POOL.execute(() -> {
         try (ServerSocket server = new ServerSocket(PORT, 4, InetAddress.getByName("127.0.0.1"))) {
            waiting = server;
            byte[] random = new byte[48];
            new SecureRandom().nextBytes(random);
            String verifier = base64(random);
            String challenge = base64(MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII)));
            URI uri = URI.create(
               api + "/auth/v1/authorize?provider=discord&redirect_to=" + encode(CALLBACK) + "&code_challenge=" + challenge + "&code_challenge_method=s256"
            );
            Minecraft.getInstance().execute(() -> browse(uri));
            JsonObject body = new JsonObject();
            body.addProperty("auth_code", code(server));
            body.addProperty("code_verifier", verifier);
            accept(post("/auth/v1/token?grant_type=pkce", body, null));
            loadRoles();
            state = State.IN;
         } catch (SocketTimeoutException timeout) {
            fail("вход не завершён за три минуты, попробуйте ещё раз");
         } catch (Exception exception) {
            fail(waiting == null && state == State.OUT ? "вход отменён" : "вход не удался: " + message(exception));
         } finally {
            waiting = null;
         }
      });
   }

   /** Подменяется в тестах: там вместо браузера отвечает сам тест. */
   static java.util.function.Consumer<URI> browser = Blaze3D::openUri;

   private static void browse(URI uri) {
      try {
         browser.accept(uri);
      } catch (Exception exception) {
         logout();
         error = "браузер не открылся: " + message(exception);
      }
   }

   static void logout() {
      state = State.OUT;
      access = "";
      refresh = "";
      userId = "";
      name = "";
      error = "";
      roles = Set.of();
      ServerSocket server = waiting;
      waiting = null;
      if (server != null) {
         try {
            server.close();
         } catch (IOException ioexception) {
            NavIo.warn("порт входа не закрылся", ioexception);
         }
      }
   }

   private static void fail(String text) {
      state = State.OUT;
      error = text;
   }

   /** Ждёт ответа браузера. Посторонние запросы (значок сайта и подобное) пропускает. */
   private static String code(ServerSocket server) throws IOException {
      long end = System.currentTimeMillis() + WAIT_MS;

      while (true) {
         server.setSoTimeout((int)Math.max(1L, end - System.currentTimeMillis()));

         try (Socket socket = server.accept()) {
            socket.setSoTimeout(5000);
            String line = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII)).readLine();
            if (line == null || !line.startsWith("GET /callback")) {
               answer(socket, "404 Not Found", "Здесь ничего нет");
               continue;
            }

            String query = line.split(" ")[1];
            String code = parameter(query, "code");
            if (code != null) {
               answer(socket, "200 OK", "Вход выполнен, можно вернуться в игру");
               return code;
            }

            String problem = parameter(query, "error_description");
            answer(socket, "200 OK", "Войти не получилось, вернитесь в игру");
            throw new IOException(problem == null ? "Discord не подтвердил вход" : problem);
         } catch (SocketTimeoutException timeout) {
            if (System.currentTimeMillis() >= end) {
               throw timeout;
            }
         }
      }
   }

   private static void answer(Socket socket, String status, String text) throws IOException {
      byte[] body = ("<!doctype html><meta charset=utf-8><title>Samosbor Nav</title><body style=\"font:20px sans-serif;margin:3em\">" + text)
         .getBytes(StandardCharsets.UTF_8);
      socket.getOutputStream()
         .write(
            ("HTTP/1.1 " + status + "\r\nContent-Type: text/html; charset=utf-8\r\nCache-Control: no-store\r\nConnection: close\r\nContent-Length: " + body.length + "\r\n\r\n")
               .getBytes(StandardCharsets.US_ASCII)
         );
      socket.getOutputStream().write(body);
      socket.getOutputStream().flush();
   }

   private static String parameter(String url, String key) {
      int i = url.indexOf('?');
      if (i >= 0) {
         for (String pair : url.substring(i + 1).split("&")) {
            if (pair.startsWith(key + "=")) {
               return URLDecoder.decode(pair.substring(key.length() + 1), StandardCharsets.UTF_8);
            }
         }
      }

      return null;
   }

   private static void accept(JsonObject session) {
      access = session.get("access_token").getAsString();
      refresh = session.get("refresh_token").getAsString();
      expiresAt = System.currentTimeMillis() + session.get("expires_in").getAsLong() * 1000L;
      JsonObject user = session.getAsJsonObject("user");
      userId = user.get("id").getAsString();
      JsonObject meta = user.has("user_metadata") && user.get("user_metadata").isJsonObject() ? user.getAsJsonObject("user_metadata") : new JsonObject();
      JsonObject claims = meta.has("custom_claims") && meta.get("custom_claims").isJsonObject() ? meta.getAsJsonObject("custom_claims") : new JsonObject();
      name = NavIo.str(claims, "global_name", NavIo.str(meta, "full_name", NavIo.str(meta, "name", "Discord")));
   }

   private static void loadRoles() throws IOException, InterruptedException {
      JsonArray rows = send("GET", "/rest/v1/user_roles?select=role_id&user_id=eq." + encode(userId), null).getAsJsonArray();
      Set<String> set = new HashSet<>();

      for (JsonElement e : rows) {
         set.add(e.getAsJsonObject().get("role_id").getAsString());
      }

      roles = Set.copyOf(set);
   }

   /** Запрос от имени вошедшего пользователя. Вызывать не из потока игры. */
   static synchronized JsonElement send(String method, String path, JsonObject body) throws IOException, InterruptedException {
      if (access.isEmpty()) {
         throw new IOException("сначала войдите через Discord");
      }

      if (System.currentTimeMillis() > expiresAt - 60_000L) {
         JsonObject o = new JsonObject();
         o.addProperty("refresh_token", refresh);
         accept(post("/auth/v1/token?grant_type=refresh_token", o, null));
      }

      return request(method, path, body, access);
   }

   private static JsonObject post(String path, JsonObject body, String token) throws IOException, InterruptedException {
      return request("POST", path, body, token).getAsJsonObject();
   }

   private static JsonElement request(String method, String path, JsonObject body, String token) throws IOException, InterruptedException {
      HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(api + path))
         .timeout(Duration.ofSeconds(20L))
         .header("apikey", KEY)
         .header("Content-Type", "application/json")
         .header("User-Agent", "samosbor-nav");
      if (token != null) {
         builder.header("Authorization", "Bearer " + token);
      }

      HttpResponse<String> response = HTTP.send(
         builder.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body.toString())).build(),
         HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
      );
      if (response.statusCode() / 100 != 2) {
         throw new IOException(problem(response));
      }

      return response.body().isBlank() ? new JsonObject() : JsonParser.parseString(response.body());
   }

   private static String problem(HttpResponse<String> response) {
      try {
         JsonObject o = JsonParser.parseString(response.body()).getAsJsonObject();
         if ("PGRST202".equals(NavIo.str(o, "code", ""))) {
            return "в базе карты ещё нет функций для правок из мода";
         }

         return NavIo.str(o, "message", NavIo.str(o, "msg", NavIo.str(o, "error_description", "ошибка " + response.statusCode())));
      } catch (RuntimeException runtimeexception) {
         return "ошибка " + response.statusCode();
      }
   }

   static void run(Runnable task) {
      POOL.execute(task);
   }

   static String message(Throwable error) {
      String s = error.getMessage();
      return s == null || s.isBlank() ? error.getClass().getSimpleName() : s;
   }

   private static String encode(String s) {
      return URLEncoder.encode(s, StandardCharsets.UTF_8);
   }

   private static String base64(byte[] bytes) {
      return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
   }
}
