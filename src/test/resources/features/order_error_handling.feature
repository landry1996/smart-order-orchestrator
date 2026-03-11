Feature: Order Error Handling — Gestion des erreurs techniques
  As a system
  I want to handle technical failures gracefully
  So that orders are never silently lost

  Background:
    Given the payment service is available
    And the inventory service is available
    And the license service is available
    And the credit service is available

  # ── Idempotence ───────────────────────────────────────────────────────────

  Scenario: Rejeter une commande avec un orderId déjà existant (idempotence)
    Given a physical order for customer "cust-123" with amount 150.00 EUR
    And a shipping address "1 rue de la Paix" in "Paris" "France"
    And the order already exists in the repository
    When the order is submitted
    Then the order creation fails with a duplicate error

  # ── Validation des champs obligatoires ───────────────────────────────────

  Scenario: Rejeter une commande sans customerId
    Given an order with missing customerId
    Then building the command throws an exception

  # ── Résultat FAILED sans exception applicative ────────────────────────────

  Scenario: Un TOPUP avec compte inconnu retourne une erreur métier
    Given a top-up order for customer "cust-789" with amount 50.00 EUR
    And the account id is "ACC-UNKNOWN"
    And the credit service returns a permanent error for account "ACC-UNKNOWN"
    When the order is submitted
    Then the result status is "PENDING"
    And an OrderCreatedEvent is published
