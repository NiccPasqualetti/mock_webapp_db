package com.supsi.spd;

import static spark.Spark.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.supsi.spd.db.Db;
import com.supsi.spd.handlers.AuthHandlers;
import com.supsi.spd.handlers.CustomerHandlers;
import com.supsi.spd.security.JwtUtil;
import com.supsi.spd.util.Env;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class App {
  private static final Logger log = LoggerFactory.getLogger(App.class);

  public static void main(String[] args) {
    int port = Env.getInt("APP_PORT", 8080);
    port(port);

    ObjectMapper mapper = new ObjectMapper();
    Db db = new Db(Env.get("CHINOOK_DB_PATH", "../Chinook_Sqlite.sqlite"));
    db.ensureSchema();
    db.ensureAuthRecords();

    JwtUtil jwt = new JwtUtil(Env.get("JWT_SECRET", "dev-secret-change"));

    AuthHandlers authHandlers = new AuthHandlers(db, jwt, mapper);
    CustomerHandlers customerHandlers = new CustomerHandlers(db, jwt, mapper);

    before((req, res) -> {
      res.type("application/json");
      log.info("{} {}", req.requestMethod(), req.pathInfo());
    });

    options("/*", (req, res) -> {
      res.header("Access-Control-Allow-Origin", "*");
      res.header("Access-Control-Allow-Methods", "GET,POST,OPTIONS");
      res.header("Access-Control-Allow-Headers", "Authorization,Content-Type");
      return "";
    });

    exception(Exception.class, (ex, req, res) -> {
      log.error("Unhandled error", ex);
      res.status(500);
      res.body("{\"error\":\"Unexpected error\"}");
    });

    get("/api/health", (req, res) -> "{\"status\":\"ok\"}");

    post("/api/auth/login", authHandlers::login);
    post("/api/auth/change-password", authHandlers::changePassword);
    post("/api/auth/refresh", authHandlers::refresh);

    get("/api/customers", customerHandlers::listCustomers);

    after((req, res) -> {
      res.header("Cache-Control", "no-store");
      res.header("X-Content-Type-Options", "nosniff");
      res.header("Access-Control-Allow-Origin", "*");
      res.header("Access-Control-Allow-Methods", "GET,POST,OPTIONS");
      res.header("Access-Control-Allow-Headers", "Authorization,Content-Type");
    });

    log.info("Backend running on port {}", port);
  }
}
