package com.supsi.spd.security;

import com.auth0.jwt.JWT;
import com.auth0.jwt.JWTVerifier;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.exceptions.JWTVerificationException;
import com.auth0.jwt.interfaces.DecodedJWT;
import java.time.Instant;
import java.util.Date;

public class JwtUtil {
  private final Algorithm algorithm;
  private final JWTVerifier verifier;

  public JwtUtil(String secret) {
    this.algorithm = Algorithm.HMAC256(secret);
    this.verifier = JWT.require(algorithm).build();
  }

  public String createToken(int employeeId, boolean manager, String title, String tokenId) {
    Instant now = Instant.now();
    Instant exp = now.plusSeconds(5 * 60L);
    return JWT.create()
        .withIssuedAt(Date.from(now))
        .withExpiresAt(Date.from(exp))
        .withJWTId(tokenId)
        .withClaim("employeeId", employeeId)
        .withClaim("manager", manager)
        .withClaim("title", title == null ? "" : title)
        .sign(algorithm);
  }

  public DecodedJWT verify(String token) throws JWTVerificationException {
    return verifier.verify(token);
  }
}
