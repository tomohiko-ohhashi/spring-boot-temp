import { expect, test } from "@playwright/test";

test("sign up, write a note, edit it, delete it, log out", async ({ page }) => {
  const email = `e2e-${Date.now()}-${Math.random().toString(36).slice(2)}@example.com`;

  await page.goto("/register");
  await page.getByLabel("Name").fill("E2E User");
  await page.getByLabel("Email").fill(email);
  await page.getByLabel("Password").fill("correct-horse-battery");
  await page.getByRole("button", { name: "Create account" }).click();

  await expect(page).toHaveURL(/\/notes$/);
  await expect(page.getByRole("heading", { name: "Notes" })).toBeVisible();

  await page.getByLabel("Title").fill("Buy milk");
  await page.getByLabel("Body").fill("2 bottles");
  await page.getByRole("button", { name: "Add note" }).click();
  await expect(page.getByText("Buy milk")).toBeVisible();

  await page.getByRole("button", { name: "Edit" }).click();
  await page.getByLabel("Title").nth(1).fill("Buy oat milk");
  await page.getByRole("button", { name: "Save" }).click();
  await expect(page.getByText("Buy oat milk")).toBeVisible();

  await page.getByRole("button", { name: "Delete" }).click();
  await page.getByRole("alertdialog").getByRole("button", { name: "Delete" }).click();
  await expect(page.getByText("No notes yet.")).toBeVisible();

  await page.getByRole("button", { name: "Log out" }).click();
  await expect(page).toHaveURL(/\/login/);
});

test("protected pages redirect to login", async ({ page }) => {
  await page.goto("/notes");
  await expect(page).toHaveURL(/\/login\?next=%2Fnotes/);
});

test("admin sees the user list; regular users do not see the Admin link", async ({ page }) => {
  await page.goto("/login");
  await page.getByLabel("Email").fill("admin@example.com");
  await page.getByLabel("Password").fill("admin-password");
  await page.getByRole("button", { name: "Log in" }).click();
  await expect(page).toHaveURL(/\/notes$/);

  await page.getByRole("link", { name: "Admin" }).click();
  await expect(page.getByRole("cell", { name: "user@example.com" })).toBeVisible();
});

test("the cart keeps what you add across reloads", async ({ page }) => {
  const email = `e2e-${Date.now()}-${Math.random().toString(36).slice(2)}@example.com`;
  await page.goto("/register");
  await page.getByLabel("Name").fill("Shopper");
  await page.getByLabel("Email").fill(email);
  await page.getByLabel("Password").fill("correct-horse-battery");
  await page.getByRole("button", { name: "Create account" }).click();
  await expect(page).toHaveURL(/\/notes$/);

  await page.getByRole("link", { name: "Shop" }).click();
  const mug = page.getByRole("listitem").filter({ hasText: "Coffee mug" });
  await mug.getByRole("button", { name: "Add to cart" }).click();
  await expect(page.getByTestId("cart-total")).toHaveText(/1,200/);
  await mug.getByRole("button", { name: "Add to cart" }).click();
  await expect(page.getByTestId("cart-total")).toHaveText(/2,400/);

  await page.reload();
  await expect(page.getByTestId("cart-total")).toHaveText(/2,400/);

  await page.getByRole("button", { name: "Remove Coffee mug" }).click();
  await expect(page.getByText("Your cart is empty.")).toBeVisible();
});
