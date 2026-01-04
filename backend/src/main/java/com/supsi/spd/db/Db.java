package com.supsi.spd.db;

import com.supsi.spd.model.Customer;
import com.supsi.spd.model.Employee;
import com.supsi.spd.security.PasswordUtil;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Db {
  private static final Logger log = LoggerFactory.getLogger(Db.class);
  private final String jdbcUrl;

  public Db(String dbPath) {
    String normalized = dbPath.startsWith("jdbc:sqlite:") ? dbPath : "jdbc:sqlite:" + dbPath;
    this.jdbcUrl = normalized;
  }

  public Connection getConnection() throws SQLException {
    return DriverManager.getConnection(jdbcUrl);
  }

  public void ensureSchema() {
    String sql = "CREATE TABLE IF NOT EXISTS EmployeeAuth ("
        + "EmployeeId INTEGER PRIMARY KEY,"
        + "PasswordHash TEXT NOT NULL,"
        + "MustChange INTEGER NOT NULL DEFAULT 1,"
        + "FOREIGN KEY(EmployeeId) REFERENCES Employee(EmployeeId)"
        + ")";
    try (Connection conn = getConnection(); Statement stmt = conn.createStatement()) {
      stmt.execute(sql);
      stmt.execute(
          "CREATE TABLE IF NOT EXISTS EmployeeSession ("
              + "EmployeeId INTEGER PRIMARY KEY,"
              + "TokenId TEXT NOT NULL,"
              + "LastActivity INTEGER NOT NULL,"
              + "FOREIGN KEY(EmployeeId) REFERENCES Employee(EmployeeId)"
              + ")"
      );
    } catch (SQLException ex) {
      throw new RuntimeException("Failed to ensure schema", ex);
    }
  }

  public void ensureAuthRecords() {
    String select = "SELECT EmployeeId FROM Employee";
    String insert = "INSERT OR IGNORE INTO EmployeeAuth (EmployeeId, PasswordHash, MustChange) VALUES (?, ?, 1)";
    String defaultHash = PasswordUtil.hash("Jo5hu4!");
    try (Connection conn = getConnection();
         Statement stmt = conn.createStatement();
         ResultSet rs = stmt.executeQuery(select);
         PreparedStatement ps = conn.prepareStatement(insert)) {
      while (rs.next()) {
        ps.setInt(1, rs.getInt("EmployeeId"));
        ps.setString(2, defaultHash);
        ps.addBatch();
      }
      ps.executeBatch();
      log.info("Ensured auth records for employees");
    } catch (SQLException ex) {
      throw new RuntimeException("Failed to seed auth records", ex);
    }
  }

  public Employee findEmployeeById(int employeeId) {
    String sql = "SELECT EmployeeId, FirstName, LastName, Title FROM Employee WHERE EmployeeId = ?";
    try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
      ps.setInt(1, employeeId);
      try (ResultSet rs = ps.executeQuery()) {
        if (!rs.next()) {
          return null;
        }
        String title = rs.getString("Title");
        boolean isManager = title != null && title.toLowerCase().contains("manager");
        return new Employee(
            rs.getInt("EmployeeId"),
            rs.getString("FirstName"),
            rs.getString("LastName"),
            title,
            isManager
        );
      }
    } catch (SQLException ex) {
      throw new RuntimeException("Failed to load employee", ex);
    }
  }

  public AuthRecord findAuthRecord(int employeeId) {
    String sql = "SELECT EmployeeId, PasswordHash, MustChange FROM EmployeeAuth WHERE EmployeeId = ?";
    try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
      ps.setInt(1, employeeId);
      try (ResultSet rs = ps.executeQuery()) {
        if (!rs.next()) {
          return null;
        }
        return new AuthRecord(
            rs.getInt("EmployeeId"),
            rs.getString("PasswordHash"),
            rs.getInt("MustChange") == 1
        );
      }
    } catch (SQLException ex) {
      throw new RuntimeException("Failed to load auth record", ex);
    }
  }

  public void updatePassword(int employeeId, String newHash) {
    String sql = "UPDATE EmployeeAuth SET PasswordHash = ?, MustChange = 0 WHERE EmployeeId = ?";
    try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
      ps.setString(1, newHash);
      ps.setInt(2, employeeId);
      ps.executeUpdate();
    } catch (SQLException ex) {
      throw new RuntimeException("Failed to update password", ex);
    }
  }

  public void upsertSession(int employeeId, String tokenId, long lastActivitySeconds) {
    String sql = "INSERT INTO EmployeeSession (EmployeeId, TokenId, LastActivity) "
        + "VALUES (?, ?, ?) "
        + "ON CONFLICT(EmployeeId) DO UPDATE SET TokenId = excluded.TokenId, LastActivity = excluded.LastActivity";
    try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
      ps.setInt(1, employeeId);
      ps.setString(2, tokenId);
      ps.setLong(3, lastActivitySeconds);
      ps.executeUpdate();
    } catch (SQLException ex) {
      throw new RuntimeException("Failed to update session", ex);
    }
  }

  public SessionRecord findSession(int employeeId) {
    String sql = "SELECT EmployeeId, TokenId, LastActivity FROM EmployeeSession WHERE EmployeeId = ?";
    try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
      ps.setInt(1, employeeId);
      try (ResultSet rs = ps.executeQuery()) {
        if (!rs.next()) {
          return null;
        }
        return new SessionRecord(
            rs.getInt("EmployeeId"),
            rs.getString("TokenId"),
            rs.getLong("LastActivity")
        );
      }
    } catch (SQLException ex) {
      throw new RuntimeException("Failed to load session", ex);
    }
  }

  public void updateSessionActivity(int employeeId, long lastActivitySeconds) {
    String sql = "UPDATE EmployeeSession SET LastActivity = ? WHERE EmployeeId = ?";
    try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
      ps.setLong(1, lastActivitySeconds);
      ps.setInt(2, employeeId);
      ps.executeUpdate();
    } catch (SQLException ex) {
      throw new RuntimeException("Failed to update session activity", ex);
    }
  }

  public void clearSession(int employeeId) {
    String sql = "DELETE FROM EmployeeSession WHERE EmployeeId = ?";
    try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
      ps.setInt(1, employeeId);
      ps.executeUpdate();
    } catch (SQLException ex) {
      throw new RuntimeException("Failed to clear session", ex);
    }
  }

  public List<Customer> listCustomers(boolean isManager, int employeeId, CustomerFilter filter) {
    StringBuilder sql = new StringBuilder("SELECT CustomerId, FirstName, LastName, Company, Address, City, Country, Email, SupportRepId FROM Customer");
    List<Object> params = new ArrayList<>();
    boolean whereAdded = false;

    if (!isManager) {
      sql.append(" WHERE SupportRepId = ?");
      params.add(employeeId);
      whereAdded = true;
    }

    if (filter != null) {
      if (filter.name != null) {
        sql.append(whereAdded ? " AND" : " WHERE");
        sql.append(" (FirstName LIKE ? OR LastName LIKE ?)");
        String like = "%" + filter.name + "%";
        params.add(like);
        params.add(like);
        whereAdded = true;
      }
      if (filter.city != null) {
        sql.append(whereAdded ? " AND" : " WHERE");
        sql.append(" City = ?");
        params.add(filter.city);
        whereAdded = true;
      }
      if (filter.country != null) {
        sql.append(whereAdded ? " AND" : " WHERE");
        sql.append(" Country = ?");
        params.add(filter.country);
      }
    }

    sql.append(" ORDER BY LastName, FirstName");

    try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql.toString())) {
      for (int i = 0; i < params.size(); i++) {
        ps.setObject(i + 1, params.get(i));
      }
      try (ResultSet rs = ps.executeQuery()) {
        List<Customer> results = new ArrayList<>();
        while (rs.next()) {
          results.add(new Customer(
              rs.getInt("CustomerId"),
              rs.getString("FirstName"),
              rs.getString("LastName"),
              rs.getString("Company"),
              rs.getString("Address"),
              rs.getString("City"),
              rs.getString("Country"),
              rs.getString("Email"),
              rs.getInt("SupportRepId")
          ));
        }
        return results;
      }
    } catch (SQLException ex) {
      throw new RuntimeException("Failed to list customers", ex);
    }
  }

  public static class AuthRecord {
    public final int employeeId;
    public final String passwordHash;
    public final boolean mustChange;

    public AuthRecord(int employeeId, String passwordHash, boolean mustChange) {
      this.employeeId = employeeId;
      this.passwordHash = passwordHash;
      this.mustChange = mustChange;
    }
  }

  public static class CustomerFilter {
    public final String name;
    public final String city;
    public final String country;

    public CustomerFilter(String name, String city, String country) {
      this.name = name;
      this.city = city;
      this.country = country;
    }
  }

  public static class SessionRecord {
    public final int employeeId;
    public final String tokenId;
    public final long lastActivitySeconds;

    public SessionRecord(int employeeId, String tokenId, long lastActivitySeconds) {
      this.employeeId = employeeId;
      this.tokenId = tokenId;
      this.lastActivitySeconds = lastActivitySeconds;
    }
  }
}
