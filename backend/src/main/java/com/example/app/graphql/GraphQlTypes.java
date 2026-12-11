package com.example.app.graphql;

import com.example.app.cart.CartDtos.CartLineResponse;
import com.example.app.cart.CartDtos.CartResponse;
import com.example.app.common.CursorPage;
import com.example.app.note.NoteDtos.NoteResponse;
import com.example.app.user.User;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * The Java side of the object types in schema.graphqls. Spring for GraphQL reads a field from the
 * record component of the same name, unless a {@code @SchemaMapping} method resolves it.
 */
public final class GraphQlTypes {

  private GraphQlTypes() {}

  /** {@code User}. Its {@code notes} and {@code cart} fields are resolved only when asked for. */
  public record UserNode(UUID id, String email, String displayName) {

    static UserNode from(User user) {
      return new UserNode(user.id(), user.email(), user.displayName());
    }
  }

  /** {@code NoteConnection}: a cursor page in GraphQL's usual shape. */
  public record NoteConnection(
      List<NoteResponse> nodes, @Nullable String endCursor, boolean hasNextPage) {

    static NoteConnection from(CursorPage<NoteResponse> page) {
      return new NoteConnection(page.items(), page.nextCursor(), page.nextCursor() != null);
    }
  }

  /** {@code Cart}. */
  public record CartNode(List<CartLineNode> lines, int itemCount, long total) {

    static CartNode from(CartResponse cart) {
      return new CartNode(
          cart.items().stream().map(CartLineNode::from).toList(), cart.itemCount(), cart.total());
    }
  }

  /** {@code CartLine}. Holds only the product id; {@code product} is loaded in a batch. */
  public record CartLineNode(UUID productId, int quantity, long subtotal) {

    static CartLineNode from(CartLineResponse line) {
      return new CartLineNode(line.productId(), line.quantity(), line.subtotal());
    }
  }
}
