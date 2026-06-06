package com.re.hackathong.ss11bt12;

import java.util.Optional;

public class ShoppingCartService {

    private final ProductRepository productRepository;
    private final CartRepository cartRepository;

    public ShoppingCartService(ProductRepository productRepository, CartRepository cartRepository) {
        this.productRepository = productRepository;
        this.cartRepository = cartRepository;
    }

    // for @InjectMocks in tests
    public ShoppingCartService() {
        this.productRepository = null;
        this.cartRepository = null;
    }

    public ShoppingCart addProductToCart(String userId, Long productId, int qty) {
        if (qty <= 0) throw new IllegalArgumentException("Quantity must be positive");
        Product p = productRepository.findById(productId).orElseThrow(() -> new ProductNotFoundException("Product not found"));
        if (p.isDeleted()) throw new ProductNotFoundException("Product not available");

        ShoppingCart cart = cartRepository.findByUserId(userId).orElseGet(() -> {
            ShoppingCart c = new ShoppingCart();
            c.setUserId(userId);
            return c;
        });

        int existingQty = 0;
        CartItem found = null;
        for (CartItem it : cart.getItems()) {
            if (productId.equals(it.getProductId())) { found = it; existingQty = it.getQuantity(); break; }
        }
        int total = existingQty + qty;
        if (total > p.getStock()) throw new OutOfStockException("Only " + p.getStock() + " items left in stock");

        if (found != null) {
            found.setQuantity(total);
            found.setUnitPrice(p.getPrice());
        } else {
            CartItem it = new CartItem();
            it.setProductId(productId);
            it.setQuantity(qty);
            it.setUnitPrice(p.getPrice());
            cart.getItems().add(it);
        }

        return cartRepository.save(cart);
    }

    public ShoppingCart updateProductQuantity(String userId, Long productId, int qty) {
        if (qty <= 0) throw new IllegalArgumentException("Quantity must be positive");

        Product p = productRepository.findById(productId).orElseThrow(() -> new ProductNotFoundException("Product not found"));
        if (qty > p.getStock()) throw new OutOfStockException("Only " + p.getStock() + " items left in stock");

        ShoppingCart cart = cartRepository.findByUserId(userId).orElseThrow(() -> new IllegalArgumentException("Cart not found"));
        CartItem found = null;
        for (CartItem it : cart.getItems()) {
            if (productId.equals(it.getProductId())) { found = it; break; }
        }
        if (found == null) throw new IllegalArgumentException("Product not in cart");

        found.setQuantity(qty);
        found.setUnitPrice(p.getPrice());
        return cartRepository.save(cart);
    }

    public ShoppingCart removeProductFromCart(String userId, Long productId) {
        ShoppingCart cart = cartRepository.findByUserId(userId).orElseThrow(() -> new IllegalArgumentException("Cart not found"));
        cart.getItems().removeIf(it -> productId.equals(it.getProductId()));
        return cartRepository.save(cart);
    }
}

