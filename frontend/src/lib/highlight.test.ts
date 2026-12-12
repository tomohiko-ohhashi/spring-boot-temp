import { describe, expect, it } from "vitest";
import { highlight } from "./highlight";

describe("highlight", () => {
  it("marks every place the search appears, ignoring case", () => {
    expect(highlight("Eggs, milk and more eggs", "eggs")).toEqual([
      { text: "Eggs", match: true },
      { text: ", milk and more ", match: false },
      { text: "eggs", match: true },
    ]);
  });

  it("works with Japanese", () => {
    expect(highlight("見積もりの依頼", "見積")).toEqual([
      { text: "見積", match: true },
      { text: "もりの依頼", match: false },
    ]);
  });

  it("leaves the text alone without a search or a match", () => {
    expect(highlight("Meeting notes", " ")).toEqual([{ text: "Meeting notes", match: false }]);
    expect(highlight("Meeting notes", "meting")).toEqual([{ text: "Meeting notes", match: false }]);
  });
});
