import { GraphQLPlayground } from "@/components/graphql/graphql-playground";
import { titleFrom } from "@/i18n/server";

export const generateMetadata = titleFrom((m) => m.graphql.title);

export default function GraphQLPage() {
  return <GraphQLPlayground />;
}
