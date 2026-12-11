package com.sakan.iptv;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;

/**
 * Temporary LAN HTTP transport for local sync (1.18.0). Pure Java so the whole pairing / direction
 * / confirm flow is unit-testable on the JVM.
 *
 * <p>The device showing the QR code runs a one-shot server: {@code /hello} pairs, then exactly one
 * of {@code /push} (peer sends its encrypted backup here) or {@code /pull} (peer asks for this
 * device's encrypted backup). Nothing is applied or sent before the listener's confirm callbacks
 * approve on the receiving/sending device. The server stops after the transfer, on cancel, or when
 * the pairing session expires. Payloads are {@link BackupCrypto} envelopes keyed by the pairing
 * secret; plaintext credentials and the secret are never logged.
 */
final class SyncEngine {
  interface Listener {
    String deviceName();

    /** This device's servers for matching/picking: name, mode, identity hash, active. */
    org.json.JSONArray accountsInfo() throws Exception;

    /**
     * Encrypted per-account sync envelope, keyed by the pairing secret. The request names the
     * chosen server by identity hash and whether global settings were opted in.
     */
    String createEnvelope(String secret, JSONObject request) throws Exception;

    /** Blocks until the user confirms receiving the peer's data (replace warning + summary). */
    boolean confirmReceive(String peerName, JSONObject summary);

    /** Blocks until the user confirms sending the requested server's data to the peer. */
    boolean confirmSend(String peerName, JSONObject request);

    /** Applies a decrypted backup payload on this device. */
    void applyPayload(JSONObject payload) throws Exception;

    /** UI status: waiting, paired, confirming, done, rejected, expired, error. */
    void status(String stage, String peerName);
  }

  static final class SyncException extends Exception {
    final String code;

    SyncException(String code) {
      super(code);
      this.code = code;
    }
  }

  private static final int MAX_BODY = 32 * 1024 * 1024;
  private ServerSocket server;
  private Thread acceptThread;
  private Thread expiryThread;
  private volatile boolean running = false;
  private volatile Socket clientSocket;

  // ---- Server side (device showing the QR code) ----

  synchronized int startServer(SyncPairing.Session session, Listener listener) throws Exception {
    stop();
    server = new ServerSocket();
    server.setReuseAddress(true);
    server.bind(new InetSocketAddress(0));
    running = true;
    int port = server.getLocalPort();
    acceptThread =
        new Thread(
            () -> {
              while (running) {
                try {
                  Socket socket = server.accept();
                  new Thread(() -> handle(socket, session, listener)).start();
                } catch (Exception e) {
                  if (running) listener.status("error", "");
                  break;
                }
              }
            },
            "sakan-sync-server");
    acceptThread.setDaemon(true);
    acceptThread.start();
    expiryThread =
        new Thread(
            () -> {
              try {
                long wait = session.expiresAt - System.currentTimeMillis();
                if (wait > 0) Thread.sleep(wait);
              } catch (InterruptedException ignored) {
                return;
              }
              if (running && !session.isUsed()) {
                listener.status("expired", session.pairedName());
                stop();
              }
            },
            "sakan-sync-expiry");
    expiryThread.setDaemon(true);
    expiryThread.start();
    return port;
  }

  synchronized void stop() {
    running = false;
    if (expiryThread != null) expiryThread.interrupt();
    expiryThread = null;
    if (server != null) {
      try {
        server.close();
      } catch (Exception ignored) {
      }
      server = null;
    }
    cancelClient();
  }

  boolean isRunning() {
    return running;
  }

  private void handle(Socket socket, SyncPairing.Session session, Listener listener) {
    String peer = "";
    try {
      socket.setSoTimeout(30000);
      Request request = readRequest(socket.getInputStream());
      if (request == null) return;
      JSONObject body = new JSONObject(request.body);
      String secret = body.optString("secret");
      peer = body.optString("name");
      String ip = socket.getInetAddress().getHostAddress();
      long now = System.currentTimeMillis();
      if (request.path.equals("/hello")) {
        String error = session.hello(secret, ip, peer, now);
        if (!error.isEmpty()) {
          respond(socket, statusFor(error), new JSONObject().put("error", error));
          return;
        }
        listener.status("paired", peer);
        respond(
            socket,
            200,
            new JSONObject()
                .put("ok", true)
                .put("syncVersion", SyncPairing.VERSION)
                .put("name", listener.deviceName())
                .put("accounts", listener.accountsInfo()));
        return;
      }
      if (request.path.equals("/push")) {
        String error = session.claim(secret, ip, now);
        if (!error.isEmpty()) {
          respond(socket, statusFor(error), new JSONObject().put("error", error));
          return;
        }
        listener.status("confirming", peer);
        JSONObject summary = body.optJSONObject("summary");
        if (!listener.confirmReceive(peer, summary == null ? new JSONObject() : summary)) {
          respond(socket, 403, new JSONObject().put("error", "rejected"));
          listener.status("rejected", peer);
          stop();
          return;
        }
        JSONObject payload;
        try {
          payload =
              new JSONObject(
                  BackupCrypto.decrypt(secret.toCharArray(), body.optString("envelope")));
        } catch (Exception e) {
          respond(socket, 422, new JSONObject().put("error", "version"));
          listener.status("error", peer);
          stop();
          return;
        }
        if (!AccountSync.FORMAT.equals(payload.optString("format"))
            || payload.optInt("version", 0) != 1) {
          respond(socket, 422, new JSONObject().put("error", "version"));
          listener.status("error", peer);
          stop();
          return;
        }
        listener.applyPayload(payload);
        respond(socket, 200, new JSONObject().put("ok", true));
        listener.status("done", peer);
        stop();
        return;
      }
      if (request.path.equals("/pull")) {
        String error = session.claim(secret, ip, now);
        if (!error.isEmpty()) {
          respond(socket, statusFor(error), new JSONObject().put("error", error));
          return;
        }
        listener.status("confirming", peer);
        if (!listener.confirmSend(peer, body)) {
          respond(socket, 403, new JSONObject().put("error", "rejected"));
          listener.status("rejected", peer);
          stop();
          return;
        }
        respond(
            socket,
            200,
            new JSONObject()
                .put("ok", true)
                .put("envelope", listener.createEnvelope(secret, body)));
        listener.status("done", peer);
        stop();
        return;
      }
      respond(socket, 404, new JSONObject().put("error", "bad_request"));
    } catch (Exception e) {
      try {
        respond(socket, 500, new JSONObject().put("error", "internal"));
      } catch (Exception ignored) {
      }
      if (running) listener.status("error", peer);
    } finally {
      try {
        socket.close();
      } catch (Exception ignored) {
      }
    }
  }

  private static int statusFor(String error) {
    if (error.equals("expired")) return 410;
    if (error.equals("used")) return 409;
    return 401;
  }

  // ---- Client side (device that scanned the QR code) ----

  JSONObject hello(String host, int port, String secret, String name) throws Exception {
    JSONObject response =
        post(host, port, "/hello", new JSONObject().put("secret", secret).put("name", name), 15000);
    if (response.optInt("syncVersion", 0) != SyncPairing.VERSION)
      throw new SyncException("version");
    return response;
  }

  JSONObject push(
      String host, int port, String secret, String name, String envelope, JSONObject summary)
      throws Exception {
    return post(
        host,
        port,
        "/push",
        new JSONObject()
            .put("secret", secret)
            .put("name", name)
            .put("summary", summary)
            .put("envelope", envelope),
        180000);
  }

  JSONObject pull(
      String host,
      int port,
      String secret,
      String name,
      String identityHash,
      boolean includeSettings)
      throws Exception {
    return post(
        host,
        port,
        "/pull",
        new JSONObject()
            .put("secret", secret)
            .put("name", name)
            .put("identityHash", identityHash)
            .put("includeSettings", includeSettings),
        180000);
  }

  void cancelClient() {
    Socket socket = clientSocket;
    clientSocket = null;
    if (socket != null) {
      try {
        socket.close();
      } catch (Exception ignored) {
      }
    }
  }

  private JSONObject post(String host, int port, String path, JSONObject body, int readTimeoutMs)
      throws Exception {
    Socket socket = new Socket();
    clientSocket = socket;
    try {
      socket.connect(new InetSocketAddress(host, port), 8000);
      socket.setSoTimeout(readTimeoutMs);
      byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
      OutputStream out = socket.getOutputStream();
      String head =
          "POST "
              + path
              + " HTTP/1.1\r\nHost: "
              + host
              + "\r\nContent-Type: application/json\r\nContent-Length: "
              + payload.length
              + "\r\nConnection: close\r\n\r\n";
      out.write(head.getBytes(StandardCharsets.UTF_8));
      out.write(payload);
      out.flush();
      Response response = readResponse(socket.getInputStream());
      JSONObject json;
      try {
        json = new JSONObject(response.body);
      } catch (Exception e) {
        throw new SyncException("internal");
      }
      if (response.status != 200) throw new SyncException(json.optString("error", "internal"));
      return json;
    } finally {
      if (clientSocket == socket) clientSocket = null;
      try {
        socket.close();
      } catch (Exception ignored) {
      }
    }
  }

  // ---- Minimal HTTP/1.1 ----

  private static final class Request {
    String path = "";
    String body = "";
  }

  private static final class Response {
    int status = 0;
    String body = "";
  }

  private static String readHead(InputStream in) throws Exception {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    int state = 0;
    int b;
    while ((b = in.read()) != -1) {
      out.write(b);
      if (out.size() > 16384) throw new Exception("head too large");
      if (state == 0 && b == '\r') state = 1;
      else if (state == 1 && b == '\n') state = 2;
      else if (state == 2 && b == '\r') state = 3;
      else if (state == 3 && b == '\n') break;
      else state = b == '\r' ? 1 : 0;
    }
    return out.toString("UTF-8");
  }

  private static int contentLength(String head) {
    for (String line : head.split("\r\n")) {
      int colon = line.indexOf(':');
      if (colon > 0 && line.substring(0, colon).trim().equalsIgnoreCase("content-length")) {
        try {
          return Integer.parseInt(line.substring(colon + 1).trim());
        } catch (Exception ignored) {
          return -1;
        }
      }
    }
    return -1;
  }

  private static String readBody(InputStream in, int length) throws Exception {
    if (length < 0 || length > MAX_BODY) throw new Exception("bad content length");
    byte[] data = new byte[length];
    int offset = 0;
    while (offset < length) {
      int count = in.read(data, offset, length - offset);
      if (count == -1) throw new Exception("truncated body");
      offset += count;
    }
    return new String(data, StandardCharsets.UTF_8);
  }

  private static Request readRequest(InputStream in) throws Exception {
    String head = readHead(in);
    if (head.isEmpty()) return null;
    String first = head.split("\r\n")[0];
    String[] parts = first.split(" ");
    if (parts.length < 2 || !parts[0].equals("POST")) throw new Exception("bad request");
    Request request = new Request();
    request.path = parts[1];
    request.body = readBody(in, contentLength(head));
    return request;
  }

  private static Response readResponse(InputStream in) throws Exception {
    String head = readHead(in);
    Response response = new Response();
    String[] parts = head.split("\r\n")[0].split(" ");
    if (parts.length >= 2) {
      try {
        response.status = Integer.parseInt(parts[1]);
      } catch (Exception ignored) {
      }
    }
    response.body = readBody(in, contentLength(head));
    return response;
  }

  private static void respond(Socket socket, int status, JSONObject body) throws Exception {
    byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
    OutputStream out = socket.getOutputStream();
    String head =
        "HTTP/1.1 "
            + status
            + " OK\r\nContent-Type: application/json\r\nContent-Length: "
            + payload.length
            + "\r\nConnection: close\r\n\r\n";
    out.write(head.getBytes(StandardCharsets.UTF_8));
    out.write(payload);
    out.flush();
  }
}
