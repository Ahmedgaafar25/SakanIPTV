package com.sakan.iptv;

final class DiagnosticText {
  static String redact(String message) {
    String value =
        message
            .replaceAll("https?://\\S+", "[server address]")
            // Bare socket text ("failed to connect to /<ip> (port 80) …")
            // must never reach the screen either.
            .replaceAll("\\b\\d{1,3}(?:\\.\\d{1,3}){3}\\b", "[server address]")
            .replaceAll("(?i)\\(port \\d+\\)", "")
            .replaceAll(
                "(?i)(password|username|token|authorization|mac)(\\s*[=:]\\s*)[^\\s&,;]+",
                "$1$2[redacted]");
    return value.substring(0, Math.min(value.length(), 240));
  }
}
