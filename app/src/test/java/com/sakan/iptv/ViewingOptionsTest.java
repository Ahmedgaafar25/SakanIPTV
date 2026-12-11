package com.sakan.iptv;

import static org.junit.Assert.*;

import java.util.*;
import org.junit.Test;

public class ViewingOptionsTest {
  @Test
  public void bufferProfilesRespectEngineConstraintsAndFallback() {
    for (String id : Arrays.asList("fast", "balanced", "stable", "bad")) {
      BufferProfile b = BufferProfile.of(id);
      assertTrue(b.maximum >= b.minimum);
      assertTrue(b.minimum >= b.start);
      assertTrue(b.minimum >= b.rebuffer);
      assertTrue(b.start > 0);
    }
    assertEquals("balanced", BufferProfile.of("bad").id);
    assertTrue(BufferProfile.of("stable").rebuffer > BufferProfile.of("fast").rebuffer);
  }

  @Test
  public void recallIgnoresSameChannelAndAlternatesConfirmedChannels() {
    ChannelRecall r = new ChannelRecall();
    r.ready("live:item:1");
    assertEquals("", r.previous());
    r.ready("live:item:1");
    assertEquals("", r.previous());
    r.ready("live:item:2");
    assertEquals("live:item:1", r.previous());
    r.ready(r.previous());
    assertEquals("live:item:2", r.previous());
    r.clear();
    assertEquals("", r.previous());
  }

  @Test
  public void customOrderSurvivesProviderAdditionsAndTemporaryRemoval() {
    CatalogLayout l = new CatalogLayout("{}");
    List<String> all = Arrays.asList("a", "b", "c");
    l.move(false, "c", "a", all);
    assertEquals(Arrays.asList("c", "a", "b"), l.ordered(false, all));
    assertEquals(
        Arrays.asList("c", "a", "b", "d"), l.ordered(false, Arrays.asList("a", "b", "c", "d")));
    l.move(false, "b", "a", Arrays.asList("a", "b"));
    assertEquals(Arrays.asList("b", "a", "c"), l.ordered(false, all));
  }

  @Test
  public void moveDownEndAndAlreadyAtTopRemainPredictable() {
    CatalogLayout l = new CatalogLayout("{}");
    List<String> all = Arrays.asList("a", "b", "c");
    l.move(false, "a", "c", all);
    assertEquals(Arrays.asList("b", "a", "c"), l.ordered(false, all));
    l.move(false, "a", null, all);
    assertEquals(Arrays.asList("b", "c", "a"), l.ordered(false, all));
    l.move(false, "b", "b", all);
    assertEquals(Arrays.asList("b", "c", "a"), l.ordered(false, all));
  }

  @Test
  public void hiddenEntriesPersistAndResetIsScopedToOneList() {
    CatalogLayout l = new CatalogLayout("{}");
    l.hide(false, "item:2", true);
    l.hide(true, "7", true);
    l.move(false, "item:2", "item:1", Arrays.asList("item:1", "item:2"));
    CatalogLayout restored = new CatalogLayout(l.toString());
    assertTrue(restored.hidden(false, "item:2"));
    assertTrue(restored.hidden(true, "7"));
    restored.hide(false, "item:2", false);
    assertFalse(restored.hidden(false, "item:2"));
    restored.hide(false, "item:2", true);
    restored.reset(true);
    assertFalse(restored.hidden(true, "7"));
    assertTrue(restored.hidden(false, "item:2"));
    assertEquals(
        Arrays.asList("item:2", "item:1"),
        restored.ordered(false, Arrays.asList("item:1", "item:2")));
  }

  @Test
  public void bulkHideAndShowAllPersistAndStayScoped() {
    CatalogLayout l =
        new CatalogLayout("{\"hiddenCategories\":[\"old\"],\"categoryOrder\":[\"b\",\"a\"]}");
    List<String> cats = Arrays.asList("a", "b", "c");
    l.hideAll(true, cats);
    l.hideAll(true, cats);
    assertEquals(3, l.hiddenCount(true, cats));
    assertTrue(l.hidden(true, "old"));
    CatalogLayout restored = new CatalogLayout(l.toString());
    assertEquals(3, restored.hiddenCount(true, cats));
    restored.hideAll(false, Arrays.asList("item:1", "item:2"));
    restored.showAll(true);
    assertEquals(0, restored.hiddenCount(true, cats));
    assertFalse(restored.hidden(true, "old"));
    assertTrue(restored.hidden(false, "item:1"));
    assertEquals(Arrays.asList("b", "a", "c"), restored.ordered(true, cats));
    CatalogLayout again = new CatalogLayout(restored.toString());
    assertEquals(0, again.hiddenCount(true, cats));
    assertTrue(again.hidden(false, "item:2"));
    again.showAll(false);
    assertEquals(0, again.hiddenCount(false, Arrays.asList("item:1", "item:2")));
  }

  @Test
  public void bulkMoveToTopPreservesRelativeOrder() {
    CatalogLayout l = new CatalogLayout("{}");
    List<String> cats = Arrays.asList("a", "b", "c", "d", "e");
    // Selection order is c then e in the list, regardless of tap order.
    l.moveAllToTop(true, Arrays.asList("e", "c"), cats);
    assertEquals(Arrays.asList("c", "e", "a", "b", "d"), l.ordered(true, cats));
    CatalogLayout restored = new CatalogLayout(l.toString());
    assertEquals(Arrays.asList("c", "e", "a", "b", "d"), restored.ordered(true, cats));
    // Already at top / unknown ids are harmless.
    l.moveAllToTop(true, Arrays.asList("c", "missing"), cats);
    assertEquals(Arrays.asList("c", "e", "a", "b", "d"), l.ordered(true, cats));
  }

  @Test
  public void bulkStepMovePreservesRelativeOrderAndEdges() {
    CatalogLayout l = new CatalogLayout("{}");
    List<String> cats = Arrays.asList("a", "b", "c", "d", "e");
    // Non-contiguous selection steps up once each.
    assertTrue(l.moveAll(true, Arrays.asList("d", "b"), cats, -1));
    assertEquals(Arrays.asList("b", "a", "d", "c", "e"), l.ordered(true, cats));
    // And back down.
    assertTrue(l.moveAll(true, Arrays.asList("b", "d"), cats, 1));
    assertEquals(Arrays.asList("a", "b", "c", "d", "e"), l.ordered(true, cats));
    // Contiguous block moves as a block.
    assertTrue(l.moveAll(true, Arrays.asList("c", "d"), cats, -1));
    assertEquals(Arrays.asList("a", "c", "d", "b", "e"), l.ordered(true, cats));
    // Edges are no-ops.
    assertFalse(l.moveAll(true, Arrays.asList("a"), cats, -1));
    assertFalse(l.moveAll(true, Arrays.asList("e"), cats, 1));
    assertEquals(Arrays.asList("a", "c", "d", "b", "e"), l.ordered(true, cats));
    // Persisted order survives a reload.
    CatalogLayout restored = new CatalogLayout(l.toString());
    assertEquals(Arrays.asList("a", "c", "d", "b", "e"), restored.ordered(true, cats));
  }

  @Test
  public void damagedSettingsAndDuplicateIdsDoNotLoseNewProviderItems() {
    CatalogLayout damaged = new CatalogLayout("not json");
    assertEquals(Arrays.asList("a", "b"), damaged.ordered(true, Arrays.asList("a", "b")));
    CatalogLayout l = new CatalogLayout("{\"categoryOrder\":[\"b\",\"b\",\"missing\"]}");
    assertEquals(Arrays.asList("b", "a", "c"), l.ordered(true, Arrays.asList("a", "b", "c")));
  }
}
