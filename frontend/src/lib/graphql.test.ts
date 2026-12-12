import { afterEach, describe, expect, it, vi } from "vitest";
import { graphql, parseVariables } from "./graphql";

describe("parseVariables", () => {
  it("treats an empty box as no variables", () => {
    expect(parseVariables("  \n")).toBeUndefined();
  });

  it("reads a JSON object", () => {
    expect(parseVariables('{"q": "tea"}')).toEqual({ q: "tea" });
  });

  it("rejects anything but an object", () => {
    expect(() => parseVariables("[1]")).toThrow(/JSON object/);
    expect(() => parseVariables("{oops")).toThrow();
  });
});

describe("graphql", () => {
  afterEach(() => {
    vi.unstubAllGlobals();
    document.cookie = "XSRF-TOKEN=; max-age=0";
  });

  it("posts the query with the CSRF header and returns the body, errors included", async () => {
    document.cookie = "XSRF-TOKEN=token-1";
    const body = { data: null, errors: [{ message: "input.title: must not be blank" }] };
    const fetchMock = vi.fn().mockResolvedValue(new Response(JSON.stringify(body)));
    vi.stubGlobal("fetch", fetchMock);

    await expect(graphql("{ me { id } }", { a: 1 })).resolves.toEqual(body);
    const [url, init] = fetchMock.mock.calls[0] as [string, RequestInit];
    expect(url).toBe("/api/graphql");
    expect(new Headers(init.headers).get("X-XSRF-TOKEN")).toBe("token-1");
    expect(JSON.parse(init.body as string)).toEqual({
      query: "{ me { id } }",
      variables: { a: 1 },
    });
  });

  it("throws when the request never reached GraphQL", async () => {
    document.cookie = "XSRF-TOKEN=token-1";
    vi.stubGlobal("fetch", vi.fn().mockResolvedValue(new Response("", { status: 401 })));
    await expect(graphql("{ me { id } }")).rejects.toThrow("HTTP 401");
  });
});
