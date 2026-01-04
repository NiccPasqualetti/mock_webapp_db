package com.supsi.spd.model;

public class Customer {
  public final int customerId;
  public final String firstName;
  public final String lastName;
  public final String company;
  public final String address;
  public final String city;
  public final String country;
  public final String email;
  public final int supportRepId;

  public Customer(int customerId, String firstName, String lastName, String company, String address,
                  String city, String country, String email, int supportRepId) {
    this.customerId = customerId;
    this.firstName = firstName;
    this.lastName = lastName;
    this.company = company;
    this.address = address;
    this.city = city;
    this.country = country;
    this.email = email;
    this.supportRepId = supportRepId;
  }
}
