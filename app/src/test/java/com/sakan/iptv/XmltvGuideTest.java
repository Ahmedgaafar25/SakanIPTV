package com.sakan.iptv;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.BufferedReader;
import java.io.StringReader;
import java.util.List;
import org.junit.Test;

public class XmltvGuideTest {
  // 2026-12-10T12:00:00Z
  private static final long NOW = 1796904000L;

  private static XmltvGuide parse(String xml) throws Exception {
    return XmltvGuide.parse(new BufferedReader(new StringReader(xml)), NOW);
  }

  @Test
  public void parsesProgrammesAndMatchesByIdAndName() throws Exception {
    XmltvGuide guide =
        parse(
            "<?xml version=\"1.0\" encoding=\"UTF-8\"?><tv>"
                + "<channel id=\"news1\"><display-name>News One</display-name></channel>"
                + "<programme start=\"20261210110000 +0000\" stop=\"20261210130000 +0000\""
                + " channel=\"news1\"><title>Midday &amp; More</title>"
                + "<desc><![CDATA[Live <coverage>]]></desc></programme>"
                + "<programme start=\"20261210130000 +0000\" stop=\"20261210140000 +0000\""
                + " channel=\"news1\"><title>Next Show</title></programme>"
                + "</tv>");
    List<Programme> byId = guide.forChannel("news1", "");
    assertEquals(2, byId.size());
    assertEquals("Midday & More", byId.get(0).title);
    assertEquals("Live <coverage>", byId.get(0).description);
    assertEquals(NOW - 3600, byId.get(0).start);
    assertEquals(1, Programme.current(byId, NOW) == 0 ? 1 : 0);
    assertEquals(2, guide.forChannel("", "news one").size());
    assertTrue(guide.forChannel("missing", "Nope").isEmpty());
  }

  @Test
  public void honoursTimezoneOffsetsAndWindow() throws Exception {
    XmltvGuide guide =
        parse(
            "<tv><channel id=\"c\"><display-name>C</display-name></channel>"
                // 16:00 at +0400 == 12:00 UTC == NOW
                + "<programme start=\"20261210160000 +0400\" stop=\"20261210170000 +0400\""
                + " channel=\"c\"><title>Now</title></programme>"
                // Far outside the kept window
                + "<programme start=\"20260101000000 +0000\" stop=\"20260101010000 +0000\""
                + " channel=\"c\"><title>Old</title></programme></tv>");
    List<Programme> list = guide.forChannel("c", "");
    assertEquals(1, list.size());
    assertEquals(NOW, list.get(0).start);
  }

  @Test
  public void timestampParsing() {
    assertEquals(NOW, XmltvGuide.timestamp("20261210120000 +0000"));
    assertEquals(NOW, XmltvGuide.timestamp("20261210160000 +0400"));
    assertEquals(0, XmltvGuide.timestamp("garbage"));
    assertEquals(0, XmltvGuide.timestamp(""));
  }
}
