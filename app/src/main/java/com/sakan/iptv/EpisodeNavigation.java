package com.sakan.iptv;

import java.util.ArrayList;
import java.util.List;

/** Pure helpers for the series-episode player button row. */
final class EpisodeNavigation {
  private EpisodeNavigation() {}

  /** Next episode in provider order (seasons ascending), crossing seasons. */
  static Provider.Item next(List<Provider.Item> episodes, String currentId) {
    if (episodes == null || currentId == null) return null;
    for (int i = 0; i < episodes.size(); i++)
      if (currentId.equals(episodes.get(i).id))
        return i + 1 < episodes.size() ? episodes.get(i + 1) : null;
    return null;
  }

  /** Episodes of one season; season 0 (unknown) returns the whole list. */
  static List<Provider.Item> season(List<Provider.Item> episodes, int season) {
    List<Provider.Item> result = new ArrayList<>();
    if (episodes == null) return result;
    for (Provider.Item episode : episodes)
      if (season <= 0 || episode.season == season) result.add(episode);
    return result;
  }

  static String speedLabel(float speed) {
    if (speed == Math.round(speed)) return Math.round(speed) + "x";
    String value = String.valueOf(speed);
    return value + "x";
  }
}
