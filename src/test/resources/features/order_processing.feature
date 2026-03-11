Feature: Order Processing — Partie 2
  As a customer
  I want to place different types of orders
  So that I can receive my products and services

  Background:
    Given the payment service is available
    And the inventory service is available
    And the license service is available
    And the credit service is available

  # ── Création de commandes ───────────────────────────────────────────────────

  Scenario: Successfully create a physical order
    Given a physical order for customer "cust-123" with amount 150.00 EUR
    And a shipping address "1 rue de la Paix" in "Paris" "France"
    When the order is submitted
    Then the result status is "PENDING"
    And the order is accepted
    And an OrderCreatedEvent is published
    And the order is persisted in repository

  Scenario: Successfully create a digital order
    Given a digital order for customer "cust-456" with amount 49.99 EUR
    And the product key is "PROD-KEY-XYZ" with 5 licenses
    When the order is submitted
    Then the result status is "PENDING"
    And an OrderCreatedEvent is published

  Scenario: Successfully create a top-up order
    Given a top-up order for customer "cust-789" with amount 50.00 EUR
    And the account id is "ACC-123"
    When the order is submitted
    Then the result status is "PENDING"
    And an OrderCreatedEvent is published

  # ── Validation métier ───────────────────────────────────────────────────────

  Scenario: Reject physical order without shipping address
    Given an invalid physical order for customer "cust-bad" with amount 100.00 EUR and no address
    When the order is submitted
    Then the order creation fails with a validation error

  Scenario: Reject top-up order above 1000 EUR limit
    Given a top-up order for customer "cust-rich" with amount 1500.00 EUR
    And the account id is "ACC-RICH"
    When the order is submitted
    Then the order creation fails with a validation error
