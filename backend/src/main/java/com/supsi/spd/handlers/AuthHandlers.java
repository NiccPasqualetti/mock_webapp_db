package com.supsi.spd.handlers;

import com.auth0.jwt.exceptions.JWTVerificationException;
import com.auth0.jwt.interfaces.DecodedJWT;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.supsi.spd.db.Db;
import com.supsi.spd.model.Employee;
import com.supsi.spd.security.JwtUtil;
import com.supsi.spd.security.PasswordUtil;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import spark.Request;
import spark.Response;

public class AuthHandlers {
  private final Db db;
  private final JwtUtil jwt;
  private final ObjectMapper mapper;

  public AuthHandlers(Db db, JwtUtil jwt, ObjectMapper mapper) {
    this.db = db;
    this.jwt = jwt;
    this.mapper = mapper;
  }

  public Object login(Request req, Response res) throws Exception {
    JsonNode body = mapper.readTree(req.body());
    if (body == null || body.get("employeeId") == null || body.get("password") == null) {
      res.status(400);
      return "{\"error\":\"Missing credentials\"}";
    }
    int employeeId = body.get("employeeId").asInt();
    String password = body.get("password").asText();

    Employee employee = db.findEmployeeById(employeeId);
    if (employee == null) {
      res.status(401);
      return "{\"error\":\"Invalid credentials\"}";
    }

    Db.AuthRecord auth = db.findAuthRecord(employeeId);
    if (auth == null || !PasswordUtil.verify(password, auth.passwordHash)) {
      res.status(401);
      return "{\"error\":\"Invalid credentials\"}";
    }

    String tokenId = UUID.randomUUID().toString();
    String token = jwt.createToken(employee.employeeId, employee.manager, employee.title, tokenId);
    db.upsertSession(employee.employeeId, tokenId, Instant.now().getEpochSecond());

    Map<String, Object> payload = new HashMap<>();
    payload.put("token", token);
    payload.put("mustChange", auth.mustChange);
    payload.put("employee", employee);
    return mapper.writeValueAsString(payload);
  }

  public Object changePassword(Request req, Response res) throws Exception {
    DecodedJWT decoded = requireToken(req, res);
    if (decoded == null) {
      return res.body();
    }
    int employeeId = decoded.getClaim("employeeId").asInt();

    JsonNode body = mapper.readTree(req.body());
    if (body == null || body.get("oldPassword") == null || body.get("newPassword") == null) {
      res.status(400);
      return "{\"error\":\"Missing password fields\"}";
    }
    String oldPassword = body.get("oldPassword").asText();
    String newPassword = body.get("newPassword").asText();

    Db.AuthRecord auth = db.findAuthRecord(employeeId);
    if (auth == null || !PasswordUtil.verify(oldPassword, auth.passwordHash)) {
      res.status(401);
      return "{\"error\":\"Invalid credentials\"}";
    }
    if (!PasswordUtil.isComplexEnough(newPassword)) {
      res.status(400);
      return "{\"error\":\"Password too weak\"}";
    }
    if (PasswordUtil.verify(newPassword, auth.passwordHash)) {
      res.status(400);
      return "{\"error\":\"New password must differ from old\"}";
    }

    db.updatePassword(employeeId, PasswordUtil.hash(newPassword));

    Employee employee = db.findEmployeeById(employeeId);
    String tokenId = UUID.randomUUID().toString();
    String token = jwt.createToken(employeeId, employee.manager, employee.title, tokenId);
    db.upsertSession(employeeId, tokenId, Instant.now().getEpochSecond());

    Map<String, Object> payload = new HashMap<>();
    payload.put("token", token);
    payload.put("mustChange", false);
    return mapper.writeValueAsString(payload);
  }

  public Object refresh(Request req, Response res) throws Exception {
    DecodedJWT decoded = requireToken(req, res);
    if (decoded == null) {
      return res.body();
    }
    boolean manager = decoded.getClaim("manager").asBoolean();
    if (!manager) {
      res.status(403);
      return "{\"error\":\"Forbidden\"}";
    }
    int employeeId = decoded.getClaim("employeeId").asInt();
    String title = decoded.getClaim("title").asString();
    String tokenId = UUID.randomUUID().toString();
    String token = jwt.createToken(employeeId, manager, title, tokenId);
    db.upsertSession(employeeId, tokenId, Instant.now().getEpochSecond());
    return mapper.writeValueAsString(Map.of("token", token));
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
