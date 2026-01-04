package com.supsi.spd.util;

import java.util.regex.Pattern;

public final class Validation {
  private Validation() {}

  private static final Pattern SAFE_TEXT = Pattern.compile("[A-Za-z0-9 .,'-]{1,50}");

  public static String normalizeFilter(String input) {
    if (input == null || input.isBlank()) {
      return null;
    }
    String trimmed = input.trim();
    if (!SAFE_TEXT.matcher(trimmed).matches()) {
      return null;
    }
    return trimmed;
  }
}
