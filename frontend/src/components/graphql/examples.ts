/** Ready-made queries for the GraphQL playground, each with what REST needs for the same thing. */
export type Example = {
  id: string;
  label: string;
  query: string;
  variables: string;
  rest: string;
};

export const EXAMPLES: Example[] = [
  {
    id: "me",
    label: "Me, my notes and my cart",
    query: `query Overview {
  me {
    displayName
    notes(first: 3) {
      nodes { title updatedAt }
      hasNextPage
    }
    cart {
      itemCount
      total
      lines {
        quantity
        product { name price }
      }
    }
  }
}`,
    variables: "",
    rest: "REST needs 3 requests: GET /api/auth/me, GET /api/notes?size=3 and GET /api/cart.",
  },
  {
    id: "name",
    label: "Only my name",
    query: `{
  me { displayName }
}`,
    variables: "",
    rest: "REST: GET /api/auth/me returns every field of the user, whether you need it or not.",
  },
  {
    id: "products",
    label: "Search products",
    query: `query Search($q: String) {
  products(query: $q) { sku name price }
}`,
    variables: `{ "q": "bag" }`,
    rest: "REST: GET /api/products?q=bag.",
  },
  {
    id: "create",
    label: "Create a note",
    query: `mutation Create($input: CreateNoteInput!) {
  createNote(input: $input) { id title createdAt }
}`,
    variables: `{ "input": { "title": "Written with GraphQL", "body": "Hello" } }`,
    rest: "REST: POST /api/notes with the same JSON body. The validation rules are shared.",
  },
  {
    id: "error",
    label: "A validation error",
    query: `mutation Create($input: CreateNoteInput!) {
  createNote(input: $input) { id }
}`,
    variables: `{ "input": { "title": " ", "body": "" } }`,
    rest: "REST answers 400. GraphQL answers 200 and puts the problem in errors.",
  },
];
