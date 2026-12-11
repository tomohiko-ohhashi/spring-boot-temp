"use client";

import { type KeyboardEvent, useState } from "react";
import { ExternalLinkIcon, PlayIcon } from "lucide-react";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Label } from "@/components/ui/label";
import { Textarea } from "@/components/ui/textarea";
import { type GraphQLResponse, graphql, parseVariables } from "@/lib/graphql";
import { cn } from "@/lib/utils";
import { EXAMPLES } from "./examples";

type Result = { response: GraphQLResponse; millis: number };

/**
 * A small GraphQL playground for learning: pick an example, edit it, run it against the same
 * backend as the rest of the app, and compare with what the REST API would need.
 */
export function GraphQLPlayground() {
  const [exampleId, setExampleId] = useState(EXAMPLES[0].id);
  const [query, setQuery] = useState(EXAMPLES[0].query);
  const [variables, setVariables] = useState(EXAMPLES[0].variables);
  const [result, setResult] = useState<Result | null>(null);
  const [failure, setFailure] = useState<string | null>(null);
  const [running, setRunning] = useState(false);
  const example = EXAMPLES.find((item) => item.id === exampleId);

  const choose = (id: string) => {
    const next = EXAMPLES.find((item) => item.id === id);
    if (!next) return;
    setExampleId(id);
    setQuery(next.query);
    setVariables(next.variables);
    setResult(null);
    setFailure(null);
  };

  const run = async () => {
    setRunning(true);
    setFailure(null);
    const started = performance.now();
    try {
      const response = await graphql(query, parseVariables(variables));
      setResult({ response, millis: Math.round(performance.now() - started) });
    } catch (error) {
      setResult(null);
      setFailure(error instanceof Error ? error.message : String(error));
    } finally {
      setRunning(false);
    }
  };

  const runOnCtrlEnter = (event: KeyboardEvent) => {
    if (event.key === "Enter" && (event.ctrlKey || event.metaKey)) {
      event.preventDefault();
      void run();
    }
  };

  const errorCount = result?.response.errors?.length ?? 0;

  return (
    <div className="flex flex-col gap-6">
      <div className="flex flex-col gap-2">
        <h1 className="text-2xl font-semibold tracking-tight">GraphQL sample</h1>
        <p className="text-sm text-muted-foreground">
          The app itself uses the REST API. This page sends GraphQL to{" "}
          <code className="font-mono">POST /api/graphql</code>, which reads the same data: ask for
          exactly the fields you want, from several places, in one request.
        </p>
      </div>

      <div className="flex flex-wrap gap-2" role="group" aria-label="Examples">
        {EXAMPLES.map((item) => (
          <Button
            key={item.id}
            size="sm"
            variant={item.id === exampleId ? "default" : "outline"}
            aria-pressed={item.id === exampleId}
            onClick={() => choose(item.id)}
          >
            {item.label}
          </Button>
        ))}
      </div>

      <div className="grid gap-6 lg:grid-cols-2">
        <div className="flex flex-col gap-4">
          <div className="flex flex-col gap-2">
            <Label htmlFor="graphql-query">Query</Label>
            <Textarea
              id="graphql-query"
              value={query}
              onChange={(event) => setQuery(event.target.value)}
              onKeyDown={runOnCtrlEnter}
              spellCheck={false}
              className="min-h-64 font-mono text-sm"
            />
          </div>
          <div className="flex flex-col gap-2">
            <Label htmlFor="graphql-variables">Variables (JSON)</Label>
            <Textarea
              id="graphql-variables"
              value={variables}
              onChange={(event) => setVariables(event.target.value)}
              onKeyDown={runOnCtrlEnter}
              spellCheck={false}
              placeholder="{}"
              className="font-mono text-sm"
            />
          </div>
          <div className="flex flex-wrap items-center gap-3">
            <Button onClick={() => void run()} disabled={running || !query.trim()}>
              <PlayIcon data-icon="inline-start" />
              Run
            </Button>
            <span className="text-xs text-muted-foreground">Ctrl + Enter also runs it.</span>
            <a
              href="/api/graphql/schema"
              target="_blank"
              rel="noreferrer"
              className="ml-auto inline-flex items-center gap-1 text-sm underline-offset-4 hover:underline"
            >
              Schema
              <ExternalLinkIcon className="size-3.5" aria-hidden />
            </a>
          </div>
          {example && <p className="text-sm text-muted-foreground">{example.rest}</p>}
        </div>

        <div className="flex min-w-0 flex-col gap-2">
          <div className="flex items-center gap-2">
            <h2 className="text-sm font-medium">Response</h2>
            {result && (
              <span
                className={cn(
                  "text-xs",
                  errorCount > 0 ? "text-destructive" : "text-muted-foreground",
                )}
              >
                1 request · {result.millis} ms
                {errorCount > 0 && ` · ${errorCount} error${errorCount > 1 ? "s" : ""} (still 200)`}
              </span>
            )}
          </div>
          {failure ? (
            <Alert variant="destructive">
              <AlertDescription>{failure}</AlertDescription>
            </Alert>
          ) : (
            <pre
              aria-label="Response"
              className="min-h-64 overflow-auto rounded-lg border bg-muted/40 p-3 font-mono text-xs"
            >
              {result ? JSON.stringify(result.response, null, 2) : "Run a query to see the answer."}
            </pre>
          )}
        </div>
      </div>
    </div>
  );
}
