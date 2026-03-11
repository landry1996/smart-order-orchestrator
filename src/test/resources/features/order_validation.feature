Feature: Order Validation — Règles métier
  As a system
  I want to enforce business rules on order creation
  So that invalid orders never reach the processing pipeline

  Background:
    Given the payment service is available
    And the inventory service is available
    And the license service is available
    And the credit service is available

  # ── PHYSICAL validation ───────────────────────────────────────────────────

  Scenario Outline: Rejeter une commande PHYSICAL avec adresse invalide
    Given an invalid physical order for customer "<customerId>" with amount <amount>.00 EUR and no address
    When the order is submitted
    Then the order creation fails with a validation error

    Examples:
      | customerId | amount |
      | cust-bad-1 |    100 |
      | cust-bad-2 |    200 |
      | cust-bad-3 |     50 |

  # ── DIGITAL validation ────────────────────────────────────────────────────

  Scenario: Rejeter une commande DIGITAL avec 0 licences
    Given a digital order with zero licenses for customer "cust-digital-bad"
    When the order is submitted
    Then the order creation fails with a validation error

  Scenario: Rejeter une commande DIGITAL avec plus de 100 licences
    Given a digital order with too many licenses for customer "cust-digital-bad"
    When the order is submitted
    Then the order creation fails with a validation error

  Scenario Outline: DIGITAL avec un nombre de licences valide passe
    Given a digital order for customer "<customerId>" with amount 49.00 EUR
    And the product key is "PROD-TEST" with <count> licenses
    When the order is submitted
    Then the result status is "PENDING"

    Examples:
      | customerId     | count |
      | cust-digital-1 |     1 |
      | cust-digital-2 |    50 |
      | cust-digital-3 |   100 |

  # ── TOPUP validation ──────────────────────────────────────────────────────

  Scenario: Rejeter un TOPUP à montant zéro
    Given a top-up order for customer "cust-topup-bad" with amount 0.00 EUR
    And the account id is "ACC-BAD"
    When the order is submitted
    Then the order creation fails with a validation error

  Scenario: Rejeter un TOPUP au-dessus du plafond de 1000 EUR
    Given a top-up order for customer "cust-rich" with amount 1500.00 EUR
    And the account id is "ACC-RICH"
    When the order is submitted
    Then the order creation fails with a validation error

  Scenario: TOPUP exactement au plafond de 1000 EUR passe
    Given a top-up order for customer "cust-ok" with amount 1000.00 EUR
    And the account id is "ACC-OK"
    When the order is submitted
    Then the result status is "PENDING"
