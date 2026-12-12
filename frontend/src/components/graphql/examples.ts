/**
 * Ready-made queries for the GraphQL playground. Their names, and what REST needs for the same
 * thing, are in the messages (m.graphql.example[id]).
 */
export type Example = {
  id: string;
  query: string;
  variables: string;
};

export const EXAMPLES: Example[] = [
  {
    id: "me",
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
  },
  {
    id: "name",
    query: `{
  me { displayName }
}`,
    variables: "",
  },
  {
    id: "products",
    query: `query Search($q: String) {
  products(query: $q) { sku name price }
}`,
    variables: `{ "q": "bag" }`,
  },
  {
    id: "create",
    query: `mutation Create($input: CreateNoteInput!) {
  createNote(input: $input) { id title createdAt }
}`,
    variables: `{ "input": { "title": "Written with GraphQL", "body": "Hello" } }`,
  },
  {
    id: "error",
    query: `mutation Create($input: CreateNoteInput!) {
  createNote(input: $input) { id }
}`,
    variables: `{ "input": { "title": " ", "body": "" } }`,
  },
];
