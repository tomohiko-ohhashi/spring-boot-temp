package com.example.app.cart;

import com.example.app.auth.AppUserPrincipal;
import com.example.app.cart.CartDtos.CartResponse;
import com.example.app.cart.CartDtos.SetQuantityRequest;
import com.example.app.common.ApiPaths;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The current user's shopping cart. */
@RestController
@RequestMapping(ApiPaths.CART)
@Tag(name = "cart")
public class CartController {

  private final CartService service;

  CartController(CartService service) {
    this.service = service;
  }

  @GetMapping
  public CartResponse get(@AuthenticationPrincipal AppUserPrincipal user) {
    return service.get(user.id());
  }

  /** Sets the quantity of a product (adding it when it is not in the cart yet). */
  @PutMapping("/items/{productId}")
  public CartResponse setQuantity(
      @AuthenticationPrincipal AppUserPrincipal user,
      @PathVariable UUID productId,
      @Valid @RequestBody SetQuantityRequest request) {
    return service.setQuantity(user.id(), productId, request.quantity());
  }

  @DeleteMapping("/items/{productId}")
  public ResponseEntity<Void> remove(
      @AuthenticationPrincipal AppUserPrincipal user, @PathVariable UUID productId) {
    service.remove(user.id(), productId);
    return ResponseEntity.noContent().build();
  }

  @DeleteMapping
  public ResponseEntity<Void> clear(@AuthenticationPrincipal AppUserPrincipal user) {
    service.clear(user.id());
    return ResponseEntity.noContent().build();
  }
}
