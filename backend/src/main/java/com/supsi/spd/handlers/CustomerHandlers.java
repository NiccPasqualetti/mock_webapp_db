package com.supsi.spd.handlers;

import com.auth0.jwt.exceptions.JWTVerificationException;
import com.auth0.jwt.interfaces.DecodedJWT;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.supsi.spd.db.Db;
import com.supsi.spd.security.JwtUtil;
import com.supsi.spd.util.Validation;
import java.time.Instant;
import java.util.List;
import spark.Request;
import spark.Response;

public class CustomerHandlers {
  private final Db db;
  private final JwtUtil jwt;
  private final ObjectMapper mapper;

  public CustomerHandlers(Db db, JwtUtil jwt, ObjectMapper mapper) {
    this.db = db;
    this.jwt = jwt;
    this.mapper = mapper;
  }

  public Object listCustomers(Request req, Response res) throws Exception {
    DecodedJWT decoded = requireToken(req, res);
    if (decoded == null) {
      return res.body();
    }

    String name = Validation.normalizeFilter(req.queryParams("name"));
    String city = Validation.normalizeFilter(req.queryParams("city"));
    String country = Validation.normalizeFilter(req.queryParams("country"));

    if ((req.queryParams("name") != null && name == null)
        || (req.queryParams("city") != null && city == null)
        || (req.queryParams("country") != null && country == null)) {
      res.status(400);
      return "{\"error\":\"Invalid filter input\"}";
    }

    boolean manager = decoded.getClaim("manager").asBoolean();
    int employeeId = decoded.getClaim("employeeId").asInt();

    Db.CustomerFilter filter = new Db.CustomerFilter(name, city, country);
    List<?> customers = db.listCustomers(manager, employeeId, filter);
    return mapper.writeValueAsString(customers);
  }

  private DecodedJWT requireToken(Request req, Response res) {
    String header = req.headers("Authorization");
    if (header == null || !header.startsWith("Bearer ")) {
      res.status(401);
      res.body("{\"error\":\"Missing token\"}");
      return null;
    }
    String token = header.substring("Bearer ".length()).trim();
    try {
      DecodedJWT decoded = jwt.verify(token);
      int employeeId = decoded.getClaim("employeeId").asInt();
      String tokenId = decoded.getId();
      if (tokenId == null || tokenId.isEmpty()) {
        res.status(401);
        res.body("{\"error\":\"Invalid token\"}");
        return null;
      }
      Db.SessionRecord session = db.findSession(employeeId);
      if (session == null || !tokenId.equals(session.tokenId)) {
        res.status(401);
        res.body("{\"error\":\"Session expired\"}");
        return null;
      }
      long nowSeconds = Instant.now().getEpochSecond();
      if (nowSeconds - session.lastActivitySeconds > 120L) {
        db.clearSession(employeeId);
        res.status(401);
        res.body("{\"error\":\"Session expired\"}");
        return null;
      }
      db.updateSessionActivity(employeeId, nowSeconds);
      return decoded;
    } catch (JWTVerificationException ex) {
      res.status(401);
      res.body("{\"error\":\"Invalid token\"}");
      return null;
    }
  }
}
