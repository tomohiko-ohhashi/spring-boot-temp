import { describe, expect, it } from "vitest";
import { fileExtension, formatFileSize } from "./file-size";

describe("formatFileSize", () => {
  it("shows small sizes in bytes", () => {
    expect(formatFileSize(0)).toBe("0 B");
    expect(formatFileSize(1023)).toBe("1023 B");
  });

  it("keeps one decimal below ten and rounds above", () => {
    expect(formatFileSize(1536)).toBe("1.5 KB");
    expect(formatFileSize(10 * 1024 * 1024)).toBe("10 MB");
    expect(formatFileSize(15.4 * 1024)).toBe("15 KB");
  });
});

describe("fileExtension", () => {
  it("returns the lower-case extension", () => {
    expect(fileExtension("Photo.JPG")).toBe("jpg");
    expect(fileExtension("archive.tar.gz")).toBe("gz");
    expect(fileExtension("README")).toBe("");
  });
});
