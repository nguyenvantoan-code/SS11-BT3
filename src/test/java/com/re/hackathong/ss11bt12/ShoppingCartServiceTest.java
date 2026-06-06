package com.re.hackathong.ss11bt12;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ShoppingCartServiceTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private CartRepository cartRepository;

    @InjectMocks
    private ShoppingCartService shoppingCartService;

    private final String USER_ID = "userA";
    private final Long PROD_ID = 100L;

    @Captor
    private ArgumentCaptor<ShoppingCart> cartCaptor;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
    }

    private Product product(long id, int stock, BigDecimal price, boolean deleted) {
        Product p = new Product();
        p.setId(id);
        p.setStock(stock);
        p.setPrice(price);
        p.setDeleted(deleted);
        return p;
    }

    private ShoppingCart cartWithItems(String userId, CartItem... items) {
        ShoppingCart cart = new ShoppingCart();
        cart.setUserId(userId);
        List<CartItem> list = new ArrayList<>();
        for (CartItem it : items) list.add(it);
        cart.setItems(list);
        return cart;
    }

    private CartItem cartItem(long productId, int qty, BigDecimal price) {
        CartItem it = new CartItem();
        it.setProductId(productId);
        it.setQuantity(qty);
        it.setUnitPrice(price);
        return it;
    }

    @Test
    void addProductToCart_createsNewCart_whenNoneExists_andStockSufficient() {
        when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.empty());
        Product p = product(PROD_ID, 10, new BigDecimal("5.00"), false);
        when(productRepository.findById(PROD_ID)).thenReturn(Optional.of(p));
        when(cartRepository.save(any(ShoppingCart.class))).thenAnswer(inv -> inv.getArgument(0));

        ShoppingCart result = shoppingCartService.addProductToCart(USER_ID, PROD_ID, 3);

        verify(productRepository).findById(PROD_ID);
        verify(cartRepository).save(cartCaptor.capture());
        ShoppingCart saved = cartCaptor.getValue();
        assertNotNull(saved);
        assertEquals(USER_ID, saved.getUserId());
        assertEquals(1, saved.getItems().size());
        CartItem savedItem = saved.getItems().get(0);
        assertEquals(PROD_ID, savedItem.getProductId());
        assertEquals(3, savedItem.getQuantity());
        assertEquals(new BigDecimal("5.00"), savedItem.getUnitPrice());
        assertEquals(saved, result);
    }

    @Test
    void addProductToCart_incrementsExistingItem_whenStockSufficient() {
        CartItem existing = cartItem(PROD_ID, 2, new BigDecimal("5.00"));
        ShoppingCart existingCart = cartWithItems(USER_ID, existing);
        when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.of(existingCart));
        Product p = product(PROD_ID, 10, new BigDecimal("5.00"), false);
        when(productRepository.findById(PROD_ID)).thenReturn(Optional.of(p));
        when(cartRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ShoppingCart result = shoppingCartService.addProductToCart(USER_ID, PROD_ID, 3);

        verify(cartRepository).save(cartCaptor.capture());
        ShoppingCart saved = cartCaptor.getValue();
        assertEquals(1, saved.getItems().size());
        assertEquals(5, saved.getItems().get(0).getQuantity());
        assertEquals(new BigDecimal("5.00"), saved.getItems().get(0).getUnitPrice());
        assertEquals(saved, result);
    }

    @Test
    void addProductToCart_throws_whenRequestedQuantityExceedsStock() {
        when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.empty());
        Product p = product(PROD_ID, 2, new BigDecimal("10.00"), false);
        when(productRepository.findById(PROD_ID)).thenReturn(Optional.of(p));

        Exception ex = assertThrows(OutOfStockException.class, () ->
            shoppingCartService.addProductToCart(USER_ID, PROD_ID, 5)
        );
        assertTrue(ex.getMessage().toLowerCase().contains("stock"));
        verify(cartRepository, never()).save(any());
    }

    @Test
    void updateProductQuantity_throws_whenQuantityNotPositive() {
        CartItem existing = cartItem(PROD_ID, 2, new BigDecimal("5.00"));
        ShoppingCart existingCart = cartWithItems(USER_ID, existing);
        when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.of(existingCart));

        Exception ex = assertThrows(IllegalArgumentException.class, () ->
            shoppingCartService.updateProductQuantity(USER_ID, PROD_ID, 0)
        );
        assertTrue(ex.getMessage().toLowerCase().contains("positive"));
        verify(cartRepository, never()).save(any());
    }

    @Test
    void updateProductQuantity_updatesQuantity_whenStockSufficient() {
        CartItem existing = cartItem(PROD_ID, 2, new BigDecimal("5.00"));
        ShoppingCart existingCart = cartWithItems(USER_ID, existing);
        when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.of(existingCart));
        Product p = product(PROD_ID, 10, new BigDecimal("6.00"), false);
        when(productRepository.findById(PROD_ID)).thenReturn(Optional.of(p));
        when(cartRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ShoppingCart updated = shoppingCartService.updateProductQuantity(USER_ID, PROD_ID, 4);

        verify(cartRepository).save(cartCaptor.capture());
        ShoppingCart saved = cartCaptor.getValue();
        assertEquals(1, saved.getItems().size());
        assertEquals(4, saved.getItems().get(0).getQuantity());
        assertEquals(new BigDecimal("6.00"), saved.getItems().get(0).getUnitPrice());
        assertEquals(saved, updated);
    }

    @Test
    void updateProductQuantity_fails_whenStockReducedByOthers_betweenAddAndUpdate() {
        CartItem existing = cartItem(PROD_ID, 5, new BigDecimal("5.00"));
        ShoppingCart existingCart = cartWithItems(USER_ID, existing);
        when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.of(existingCart));
        Product latestProduct = product(PROD_ID, 2, new BigDecimal("5.00"), false);
        when(productRepository.findById(PROD_ID)).thenReturn(Optional.of(latestProduct));

        Exception ex = assertThrows(OutOfStockException.class, () ->
            shoppingCartService.updateProductQuantity(USER_ID, PROD_ID, 7)
        );
        assertTrue(ex.getMessage().toLowerCase().contains("only"));
        verify(cartRepository, never()).save(any());
    }

    @Test
    void removeProductFromCart_removesItem_whenPresent() {
        CartItem existing = cartItem(PROD_ID, 3, new BigDecimal("5.00"));
        ShoppingCart existingCart = cartWithItems(USER_ID, existing);
        when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.of(existingCart));
        when(cartRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ShoppingCart after = shoppingCartService.removeProductFromCart(USER_ID, PROD_ID);

        verify(cartRepository).save(cartCaptor.capture());
        ShoppingCart saved = cartCaptor.getValue();
        assertTrue(saved.getItems().isEmpty());
        assertEquals(saved, after);
    }

    @Test
    void removeProductFromCart_handlesDeletedProduct_gracefully() {
        CartItem existing = cartItem(PROD_ID, 1, new BigDecimal("5.00"));
        ShoppingCart existingCart = cartWithItems(USER_ID, existing);
        when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.of(existingCart));
        when(productRepository.findById(PROD_ID)).thenReturn(Optional.empty());
        when(cartRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ShoppingCart after = shoppingCartService.removeProductFromCart(USER_ID, PROD_ID);

        verify(cartRepository).save(cartCaptor.capture());
        ShoppingCart saved = cartCaptor.getValue();
        assertTrue(saved.getItems().isEmpty());
        assertEquals(saved, after);
    }

    @Test
    void addProductToCart_throws_whenProductNotFound() {
        when(productRepository.findById(PROD_ID)).thenReturn(Optional.empty());

        Exception ex = assertThrows(ProductNotFoundException.class, () ->
            shoppingCartService.addProductToCart(USER_ID, PROD_ID, 1)
        );
        verify(cartRepository, never()).save(any());
    }
}

