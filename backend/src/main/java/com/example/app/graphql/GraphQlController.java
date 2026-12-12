package com.example.app.graphql;

import com.example.app.auth.AppUserPrincipal;
import com.example.app.cart.CartService;
import com.example.app.common.CursorQuery;
import com.example.app.common.LikePatterns;
import com.example.app.common.NotFoundException;
import com.example.app.graphql.GraphQlTypes.CartLineNode;
import com.example.app.graphql.GraphQlTypes.CartNode;
import com.example.app.graphql.GraphQlTypes.NoteConnection;
import com.example.app.graphql.GraphQlTypes.UserNode;
import com.example.app.note.NoteDtos.CreateNoteRequest;
import com.example.app.note.NoteDtos.NoteResponse;
import com.example.app.note.NoteService;
import com.example.app.product.ProductController.ProductResponse;
import com.example.app.product.ProductMapper;
import com.example.app.user.UserMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.BatchMapping;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.graphql.data.method.annotation.SchemaMapping;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;

/**
 * Resolvers for schema.graphqls. Each method fills one field; GraphQL calls only the ones a query
 * asks for, so {@code { me { displayName } }} never touches notes or the cart.
 *
 * <p>Everything goes through the same services as the REST controllers, so a user still only sees
 * their own data. The endpoint itself needs a session and a CSRF token like any other POST (see
 * SecurityConfig).
 */
@Controller
public class GraphQlController {

  private final UserMapper users;
  private final NoteService notes;
  private final CartService carts;
  private final ProductMapper products;

  GraphQlController(
      UserMapper users, NoteService notes, CartService carts, ProductMapper products) {
    this.users = users;
    this.notes = notes;
    this.carts = carts;
    this.products = products;
  }

  @QueryMapping
  public UserNode me(@AuthenticationPrincipal AppUserPrincipal principal) {
    return users
        .findById(principal.id())
        .map(UserNode::from)
        .orElseThrow(() -> new NotFoundException("error.notFound.user"));
  }

  @QueryMapping("products")
  public List<ProductResponse> listProducts(@Argument @Size(max = 100) @Nullable String query) {
    return products.findActive(LikePatterns.contains(query), LikePatterns.words(query)).stream()
        .map(ProductResponse::from)
        .toList();
  }

  /** {@code User.notes}: runs only when the query selects it. */
  @SchemaMapping(typeName = "User", field = "notes")
  public NoteConnection userNotes(
      UserNode user,
      @Argument @Min(1) @Max(100) int first,
      @Argument @Size(max = 200) @Nullable String after) {
    return NoteConnection.from(notes.list(user.id(), null, new CursorQuery(after, first)));
  }

  @SchemaMapping(typeName = "User", field = "cart")
  public CartNode userCart(UserNode user) {
    return CartNode.from(carts.get(user.id()));
  }

  /**
   * {@code CartLine.product} for every line of the response at once. A plain {@code @SchemaMapping}
   * would run once per line, one query each (the "N+1" problem); {@code @BatchMapping} collects the
   * lines first and loads their products with a single {@code WHERE id IN (...)}.
   */
  @BatchMapping(typeName = "CartLine", field = "product")
  public Map<CartLineNode, ProductResponse> cartLineProducts(List<CartLineNode> lines) {
    Map<UUID, ProductResponse> byId =
        products.findActiveByIds(lines.stream().map(CartLineNode::productId).toList()).stream()
            .map(ProductResponse::from)
            .collect(Collectors.toMap(ProductResponse::id, Function.identity()));
    // CartService has just dropped lines whose product is gone, so every line has its product.
    return lines.stream()
        .filter(line -> byId.containsKey(line.productId()))
        .collect(Collectors.toMap(Function.identity(), line -> byId.get(line.productId())));
  }

  /**
   * The same validation as {@code POST /api/notes}: the rules live on {@link CreateNoteRequest}.
   */
  @MutationMapping
  public NoteResponse createNote(
      @AuthenticationPrincipal AppUserPrincipal principal,
      @Argument @Valid CreateNoteRequest input) {
    return notes.create(principal.id(), input);
  }
}
