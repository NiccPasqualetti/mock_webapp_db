package com.supsi.spd.security;

import org.mindrot.jbcrypt.BCrypt;

public final class PasswordUtil {
  private PasswordUtil() {}

  public static String hash(String password) {
    return BCrypt.hashpw(password, BCrypt.gensalt(12));
  }

  public static boolean verify(String password, String hash) {
    return BCrypt.checkpw(password, hash);
  }

  public static boolean isComplexEnough(String password) {
    if (password == null || password.length() < 6 || password.length() > 14) {
      return false;
    }
    int categories = 0;
    if (password.chars().anyMatch(Character::isUpperCase)) {
      categories++;
    }
    if (password.chars().anyMatch(Character::isLowerCase)) {
      categories++;
    }
    if (password.chars().anyMatch(Character::isDigit)) {
      categories++;
    }
    if (password.chars().anyMatch(c -> !Character.isLetterOrDigit(c))) {
      categories++;
    }
    return categories >= 3;
  }
}
