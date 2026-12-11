import type { Metadata } from "next";
import { GraphQLPlayground } from "@/components/graphql/graphql-playground";

export const metadata: Metadata = { title: "GraphQL sample" };

export default function GraphQLPage() {
  return <GraphQLPlayground />;
}
