import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { I18nProvider } from "@/i18n/provider";
import { NoteForm } from "./note-form";

const inEnglish = {
  wrapper: ({ children }: { children: React.ReactNode }) => (
    <I18nProvider locale="en">{children}</I18nProvider>
  ),
};

describe("NoteForm", () => {
  it("requires a title before submitting", async () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    render(<NoteForm submitLabel="Add note" pending={false} onSubmit={onSubmit} />, inEnglish);

    await userEvent.click(screen.getByRole("button", { name: "Add note" }));

    expect(await screen.findByText("Required.")).toBeInTheDocument();
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it("submits the trimmed title and the body", async () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    render(<NoteForm submitLabel="Add note" pending={false} onSubmit={onSubmit} />, inEnglish);

    await userEvent.type(screen.getByLabelText("Title"), "  Groceries  ");
    await userEvent.type(screen.getByLabelText("Body"), "milk");
    await userEvent.click(screen.getByRole("button", { name: "Add note" }));

    expect(onSubmit).toHaveBeenCalledWith({ title: "Groceries", body: "milk" });
  });
});
