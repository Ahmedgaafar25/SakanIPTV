package com.sakan.iptv;

import static org.junit.Assert.*;

import java.net.*;
import java.nio.charset.StandardCharsets;
import org.json.*;
import org.junit.*;

public class LoginValidationTest {
  ProviderTest.HttpServer server;
  String url, body;
  int status;

  @Before
  public void setup() throws Exception {
    status = 200;
    body = "{}";
    server = ProviderTest.HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    url = "http://127.0.0.1:" + server.getAddress().getPort();
    server.createContext(
        "/",
        e -> {
          String q = e.getRequestURI().getRawQuery();
          String response =
              q != null && q.contains("action=handshake")
                  ? "{\"js\":{\"token\":\"fixture-token\"}}"
                  : body;
          byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
          e.sendResponseHeaders(status, bytes.length);
          e.getResponseBody().write(bytes);
          e.close();
        });
    server.start();
  }

  @After
  public void stop() {
    server.stop(0);
  }

  Provider xc() throws Exception {
    return new Provider(
        new JSONObject()
            .put("mode", "XTREAM")
            .put("url", url)
            .put("user", "invalid-user")
            .put("pass", "private-password"));
  }

  void rejected(String field) throws Exception {
    try {
      xc().login();
      fail("Invalid login must not succeed");
    } catch (Provider.LoginFailure e) {
      assertEquals(field, e.field);
      assertFalse(e.getMessage().contains("private-password"));
      assertFalse(e.getMessage().contains("invalid-user"));
    }
  }

  @Test
  public void wrongHostReturningJsonWithoutAccountIsRejected() throws Exception {
    body = "{\"status\":\"ok\"}";
    rejected("url");
  }

  @Test
  public void missingAuthIsNotAcceptedAsLogin() throws Exception {
    body = "{\"user_info\":{\"status\":\"Active\"}}";
    rejected("url");
  }

  @Test
  public void rejectedUsernameOrPasswordIsExplicit() throws Exception {
    body = "{\"user_info\":{\"auth\":0}}";
    rejected("credentials");
  }

  @Test
  public void expiredAccountIsNotBadPassword() throws Exception {
    body = "{\"user_info\":{\"auth\":1,\"status\":\"Expired\"}}";
    rejected("subscription");
  }

  @Test
  public void invalidResponseAndHttpErrorsAreClassified() throws Exception {
    body = "<html>Not an Xtream endpoint</html>";
    rejected("url");
    status = 404;
    rejected("url");
    status = 401;
    rejected("credentials");
  }

  @Test
  public void validAccountStillConnects() throws Exception {
    body = "{\"user_info\":{\"auth\":1,\"status\":\"Active\"}}";
    xc().login();
  }

  @Test
  public void macHandshakeAloneDoesNotProveAuthorization() throws Exception {
    for (String profile : new String[] {"null", "{}", "{\"auth\":0}"}) {
      body = "{\"js\":" + profile + "}";
      Provider p =
          new Provider(
              new JSONObject().put("mode", "MAC").put("url", url).put("mac", "00:1A:79:11:22:33"));
      try {
        p.login();
        fail("Empty/unauthorized profile must fail");
      } catch (Provider.LoginFailure e) {
        assertEquals("portal", e.field);
      }
    }
  }
}
