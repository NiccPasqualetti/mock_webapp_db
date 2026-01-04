package com.supsi.spd.model;

public class Employee {
  public final int employeeId;
  public final String firstName;
  public final String lastName;
  public final String title;
  public final boolean manager;

  public Employee(int employeeId, String firstName, String lastName, String title, boolean manager) {
    this.employeeId = employeeId;
    this.firstName = firstName;
    this.lastName = lastName;
    this.title = title;
    this.manager = manager;
  }
}
