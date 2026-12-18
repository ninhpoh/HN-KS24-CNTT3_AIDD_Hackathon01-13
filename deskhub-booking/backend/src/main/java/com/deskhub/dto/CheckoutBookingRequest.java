package com.deskhub.dto;

import com.fasterxml.jackson.databind.JsonNode;

public class CheckoutBookingRequest {
  private JsonNode cardReturned;

  public JsonNode getCardReturned() {
    return cardReturned;
  }

  public void setCardReturned(JsonNode cardReturned) {
    this.cardReturned = cardReturned;
  }

  public Boolean parseCardReturned() {
    if (cardReturned == null || !cardReturned.isBoolean()) {
      return null;
    }
    return cardReturned.booleanValue();
  }
}
