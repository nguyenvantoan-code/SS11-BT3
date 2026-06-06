package com.re.hackathong.ss11bt12;

import java.util.ArrayList;
import java.util.List;

public class ShoppingCart {
    private String userId;
    private List<CartItem> items = new ArrayList<>();

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public List<CartItem> getItems() { return items; }
    public void setItems(List<CartItem> items) { this.items = items; }
}

