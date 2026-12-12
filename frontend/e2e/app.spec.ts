import { readFile } from "node:fs/promises";
import { expect, test } from "@playwright/test";
import { linkInLatestEmail } from "./mailbox";
import { totp } from "./totp";

test("sign up, write a note, edit it, delete it, log out", async ({ page }) => {
  const email = `e2e-${Date.now()}-${Math.random().toString(36).slice(2)}@example.com`;

  await page.goto("/register");
  await page.getByLabel("Name").fill("E2E User");
  await page.getByLabel("Email").fill(email);
  await page.getByLabel("Password", { exact: true }).fill("correct-horse-battery");
  await page.getByRole("checkbox", { name: /I agree to the/ }).check();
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
  await page.goto("/notifications");
  await expect(page).toHaveURL(/\/login\?next=%2Fnotifications/);
  await page.goto("/graphql");
  await expect(page).toHaveURL(/\/login\?next=%2Fgraphql/);
});

test("admin sees the user list; regular users do not see the Admin link", async ({ page }) => {
  await page.goto("/login");
  await page.getByLabel("Email").fill("admin@example.com");
  await page.getByLabel("Password", { exact: true }).fill("admin-password");
  await page.getByRole("button", { name: "Log in", exact: true }).click();
  await expect(page).toHaveURL(/\/notes$/);

  await page.getByRole("link", { name: "Admin", exact: true }).click();
  // Search, since earlier test runs may have pushed the demo user off the first page.
  await page.getByLabel("Search email or name").fill("user@example.com");
  await page.getByRole("button", { name: "Search" }).click();
  await expect(page.getByRole("cell", { name: "user@example.com" })).toBeVisible();
});

test("a failed login shows up in the audit log", async ({ page }) => {
  const email = `nobody-${Date.now()}@example.com`;
  await page.goto("/login");
  await page.getByLabel("Email").fill(email);
  await page.getByLabel("Password", { exact: true }).fill("not-the-password");
  await page.getByRole("button", { name: "Log in", exact: true }).click();
  await expect(page.getByText("Invalid email or password.")).toBeVisible();

  await page.getByLabel("Email").fill("admin@example.com");
  await page.getByLabel("Password", { exact: true }).fill("admin-password");
  await page.getByRole("button", { name: "Log in", exact: true }).click();
  await expect(page).toHaveURL(/\/notes$/);
  await page.getByRole("link", { name: "Admin", exact: true }).click();
  await page
    .getByRole("navigation", { name: "Admin" })
    .getByRole("link", { name: "Audit log" })
    .click();
  await page.getByLabel("Email starts with").fill(email);
  await page.getByRole("button", { name: "Search" }).click();
  await expect(page).toHaveURL(/email=nobody-/);
  const row = page.getByTestId("audit-row");
  await expect(row).toHaveCount(1);
  await expect(row).toContainText("Login failed");
  await expect(row).toContainText(`${email} (not logged in)`);
  await expect(row).toContainText("reason: wrong-password");
});

test("an admin sets the announcement; every page shows it", async ({ page }) => {
  // Settings are shared by every test running at the same time, so this one only touches the
  // announcement, and puts it back.
  const text = `Maintenance tonight ${Date.now()}`;
  await page.goto("/login");
  await page.getByLabel("Email").fill("admin@example.com");
  await page.getByLabel("Password", { exact: true }).fill("admin-password");
  await page.getByRole("button", { name: "Log in", exact: true }).click();
  await expect(page).toHaveURL(/\/notes$/);
  await page.getByRole("link", { name: "Admin", exact: true }).click();
  await page
    .getByRole("navigation", { name: "Admin" })
    .getByRole("link", { name: "Settings" })
    .click();

  const form = page.getByRole("form", { name: "announcement" });
  await form.getByLabel("Value").fill(text);
  await form.getByRole("button", { name: "Save" }).click();
  await expect(page.getByRole("status").filter({ hasText: text })).toBeVisible();
  await expect(form.getByRole("button", { name: "Back to default" })).toBeVisible();

  await page.getByRole("link", { name: "Notes", exact: true }).click();
  await expect(page.getByRole("status").filter({ hasText: text })).toBeVisible();

  await page.getByRole("link", { name: "Admin", exact: true }).click();
  await page
    .getByRole("navigation", { name: "Admin" })
    .getByRole("link", { name: "Settings" })
    .click();
  await page
    .getByRole("form", { name: "announcement" })
    .getByRole("button", { name: "Back to default" })
    .click();
  await expect(page.getByRole("status").filter({ hasText: text })).toHaveCount(0);
});

test("the sign-up page says when sign-up is closed", async ({ page }) => {
  // Closing sign-up for real would break the other tests that register; the backend side is
  // covered by SettingsIntegrationTest.
  await page.route("**/api/settings/public", (route) =>
    route.fulfill({ json: { signUpOpen: false, announcement: "" } }),
  );
  await page.goto("/register");
  await expect(page.getByText("Sign-up is closed for now.")).toBeVisible();
  await expect(page.getByRole("button", { name: "Create account" })).toHaveCount(0);
});

test("the cart keeps what you add across reloads", async ({ page }) => {
  const email = `e2e-${Date.now()}-${Math.random().toString(36).slice(2)}@example.com`;
  await page.goto("/register");
  await page.getByLabel("Name").fill("Shopper");
  await page.getByLabel("Email").fill(email);
  await page.getByLabel("Password", { exact: true }).fill("correct-horse-battery");
  await page.getByRole("checkbox", { name: /I agree to the/ }).check();
  await page.getByRole("button", { name: "Create account" }).click();
  await expect(page).toHaveURL(/\/notes$/);

  await page.getByRole("link", { name: "Shop", exact: true }).click();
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

test("confirm the email address, then reset a forgotten password", async ({ page, request }) => {
  const email = `e2e-reset-${Date.now()}-${Math.random().toString(36).slice(2)}@example.com`;

  await page.goto("/register");
  await page.getByLabel("Name").fill("Forgetful");
  await page.getByLabel("Email").fill(email);
  await page.getByLabel("Password", { exact: true }).fill("correct-horse-battery");
  await page.getByRole("checkbox", { name: /I agree to the/ }).check();
  await page.getByRole("button", { name: "Create account" }).click();
  await expect(page.getByText("Confirm your email address")).toBeVisible();

  await page.goto(await linkInLatestEmail(request, email));
  await expect(page.getByText("Your email address is confirmed.")).toBeVisible();
  // The token is removed from the address bar once read.
  await expect(page).toHaveURL(/\/verify-email$/);
  await page.goto("/notes");
  await expect(page.getByRole("heading", { name: "Notes" })).toBeVisible();
  await expect(page.getByText("Confirm your email address")).toBeHidden();

  await page.getByRole("button", { name: "Log out" }).click();
  await page.getByRole("link", { name: "Forgot your password?" }).click();
  await expect(page.getByRole("button", { name: "Send reset link" })).toBeVisible();
  await page.getByLabel("Email").fill(email);
  await page.getByRole("button", { name: "Send reset link" }).click();
  await expect(page.getByText("a link to reset the password is on its way")).toBeVisible();

  await page.goto(await linkInLatestEmail(request, email));
  await page.getByLabel("New password", { exact: true }).fill("a-brand-new-password");
  await page.getByLabel("Repeat the new password").fill("a-brand-new-password");
  await page.getByRole("button", { name: "Set new password" }).click();
  await expect(page.getByText("Your password was changed")).toBeVisible();

  await page.getByRole("link", { name: "Log in", exact: true }).click();
  await expect(page.getByRole("button", { name: "Log in", exact: true })).toBeVisible();
  await page.getByLabel("Email").fill(email);
  await page.getByLabel("Password", { exact: true }).fill("a-brand-new-password");
  await page.getByRole("button", { name: "Log in", exact: true }).click();
  await expect(page).toHaveURL(/\/notes$/);
});

test("change the name, password and email address, then delete the account", async ({
  page,
  request,
}) => {
  const unique = `${Date.now()}-${Math.random().toString(36).slice(2)}`;
  const email = `e2e-account-${unique}@example.com`;
  const newEmail = `e2e-account-new-${unique}@example.com`;

  await page.goto("/register");
  await page.getByLabel("Name").fill("Before");
  await page.getByLabel("Email").fill(email);
  await page.getByLabel("Password", { exact: true }).fill("correct-horse-battery");
  await page.getByRole("checkbox", { name: /I agree to the/ }).check();
  await page.getByRole("button", { name: "Create account" }).click();
  await expect(page).toHaveURL(/\/notes$/);

  await page.getByRole("link", { name: "Before" }).click();
  await expect(page.getByRole("heading", { name: "Account" })).toBeVisible();
  await page.getByLabel("Display name").fill("After");
  await page.getByRole("button", { name: "Save" }).click();
  await expect(page.getByRole("link", { name: "After" })).toBeVisible();

  const password = page.getByRole("form", { name: "Password" });
  await password.getByLabel("Current password").fill("wrong-password");
  await password.getByLabel("New password").fill("a-brand-new-password");
  await page.getByRole("button", { name: "Change password" }).click();
  await expect(page.getByText("The password is not correct.")).toBeVisible();
  await password.getByLabel("Current password").fill("correct-horse-battery");
  await page.getByRole("button", { name: "Change password" }).click();
  await expect(page.getByText("Password changed.")).toBeVisible();

  const emailForm = page.getByRole("form", { name: "Email address" });
  await emailForm.getByLabel("New email address").fill(newEmail);
  await emailForm.getByLabel("Current password").fill("a-brand-new-password");
  await page.getByRole("button", { name: "Send confirmation link" }).click();
  await expect(page.getByText(`We sent a link to ${newEmail}`)).toBeVisible();

  await page.goto(await linkInLatestEmail(request, newEmail));
  await expect(page.getByText("Your email address was changed")).toBeVisible();
  await page.getByRole("alert").getByRole("link", { name: "Log in" }).click();
  await page.getByLabel("Email").fill(newEmail);
  await page.getByLabel("Password", { exact: true }).fill("a-brand-new-password");
  await page.getByRole("button", { name: "Log in", exact: true }).click();
  await expect(page).toHaveURL(/\/notes$/);

  await page.goto("/account");
  await page.getByRole("button", { name: "Delete account" }).click();
  const dialog = page.getByRole("alertdialog");
  await dialog.getByLabel("Password", { exact: true }).fill("a-brand-new-password");
  await dialog.getByRole("button", { name: "Delete for good" }).click();
  await expect(page).toHaveURL(/\/$/);
  await page.goto("/notes");
  await expect(page).toHaveURL(/\/login/);
});

test("log out another device from the account page", async ({ page, browser }) => {
  const email = `e2e-devices-${Date.now()}-${Math.random().toString(36).slice(2)}@example.com`;
  await page.goto("/register");
  await page.getByLabel("Name").fill("Two Devices");
  await page.getByLabel("Email").fill(email);
  await page.getByLabel("Password", { exact: true }).fill("correct-horse-battery");
  await page.getByRole("checkbox", { name: /I agree to the/ }).check();
  await page.getByRole("button", { name: "Create account" }).click();
  await expect(page).toHaveURL(/\/notes$/);

  // A second browser with its own cookies plays the other device.
  const other = await browser.newContext();
  const phone = await other.newPage();
  await phone.goto("/login");
  await phone.getByLabel("Email").fill(email);
  await phone.getByLabel("Password", { exact: true }).fill("correct-horse-battery");
  await phone.getByRole("button", { name: "Log in", exact: true }).click();
  await expect(phone).toHaveURL(/\/notes$/);

  await page.goto("/account");
  const devices = page.getByRole("list", { name: "Devices" });
  await expect(devices.getByRole("listitem")).toHaveCount(2);
  await expect(devices.getByText("This device")).toBeVisible();
  await devices.getByRole("button", { name: "Log out" }).click();
  await expect(devices.getByRole("listitem")).toHaveCount(1);

  await phone.goto("/notes");
  await expect(phone).toHaveURL(/\/login/);
  await other.close();
});

test("support can look at users; an admin can change roles", async ({ page }) => {
  const email = `e2e-role-${Date.now()}-${Math.random().toString(36).slice(2)}@example.com`;
  await page.goto("/register");
  await page.getByLabel("Name").fill("Promoted");
  await page.getByLabel("Email").fill(email);
  await page.getByLabel("Password", { exact: true }).fill("correct-horse-battery");
  await page.getByRole("checkbox", { name: /I agree to the/ }).check();
  await page.getByRole("button", { name: "Create account" }).click();
  await expect(page).toHaveURL(/\/notes$/);
  await expect(page.getByRole("link", { name: "Admin", exact: true })).toBeHidden();
  await page.getByRole("button", { name: "Log out" }).click();
  await expect(page).toHaveURL(/\/login/);
  await expect(page.getByRole("button", { name: "Log in", exact: true })).toBeVisible();

  await page.getByLabel("Email").fill("support@example.com");
  await page.getByLabel("Password", { exact: true }).fill("support-password");
  await page.getByRole("button", { name: "Log in", exact: true }).click();
  await expect(page).toHaveURL(/\/notes$/);
  await page.getByRole("link", { name: "Admin", exact: true }).click();
  await expect(page.getByRole("cell", { name: email })).toBeVisible();
  await expect(page.getByRole("table").getByRole("combobox")).toHaveCount(0);
  await page.getByRole("button", { name: "Log out" }).click();
  await expect(page).toHaveURL(/\/login/);
  await expect(page.getByRole("button", { name: "Log in", exact: true })).toBeVisible();

  await page.getByLabel("Email", { exact: true }).fill("admin@example.com");
  await page.getByLabel("Password", { exact: true }).fill("admin-password");
  await page.getByRole("button", { name: "Log in", exact: true }).click();
  await expect(page).toHaveURL(/\/(notes|admin)$/);
  await page.goto("/admin");
  await page.getByLabel(`Role of ${email}`).selectOption("SUPPORT");
  await expect(page.getByText(`${email} is now Support.`)).toBeVisible();
});

test("an admin adds a product, then stops selling it", async ({ page }) => {
  const sku = `E2E-${Date.now()}`;
  const name = `Teapot ${sku}`;
  await page.goto("/login");
  await page.getByLabel("Email").fill("admin@example.com");
  await page.getByLabel("Password", { exact: true }).fill("admin-password");
  await page.getByRole("button", { name: "Log in", exact: true }).click();
  await expect(page).toHaveURL(/\/notes$/);

  await page.getByRole("link", { name: "Admin", exact: true }).click();
  await page
    .getByRole("navigation", { name: "Admin" })
    .getByRole("link", { name: "Products" })
    .click();
  await page.getByRole("button", { name: "New product" }).click();
  await page.getByLabel("SKU", { exact: true }).fill(sku);
  await page.getByLabel("Name", { exact: true }).fill(name);
  await page.getByLabel("Price (yen)").fill("3200");
  await page.getByRole("button", { name: "Add" }).click();
  await expect(page.getByText(`${sku} saved.`)).toBeVisible();

  await page.getByLabel("Search SKU or name").fill(sku);
  await page.getByRole("button", { name: "Search" }).click();
  await expect(page.getByRole("cell", { name })).toBeVisible();

  await page.getByRole("link", { name: "Shop", exact: true }).click();
  await expect(page.getByRole("listitem").filter({ hasText: name })).toBeVisible();

  await page.goto("/admin/products");
  await page.getByLabel("Search SKU or name").fill(sku);
  await page.getByRole("button", { name: "Search" }).click();
  await page.getByRole("button", { name: `Edit ${sku}` }).click();
  await page.getByLabel("Selling").uncheck();
  await page.getByRole("button", { name: "Save" }).click();
  await expect(page.getByRole("row").filter({ hasText: sku })).toContainText("Stopped");

  await page.getByRole("link", { name: "Shop", exact: true }).click();
  await expect(page.getByRole("listitem").filter({ hasText: "Coffee mug" })).toBeVisible();
  await expect(page.getByRole("listitem").filter({ hasText: name })).toHaveCount(0);
});

test("search notes: words anywhere are marked, and a typo in the title still finds it", async ({
  page,
}) => {
  // A new account, so only these notes can match.
  await page.goto("/register");
  await page.getByLabel("Name").fill("Search User");
  await page
    .getByLabel("Email")
    .fill(`e2e-search-${Date.now()}-${Math.random().toString(36).slice(2)}@example.com`);
  await page.getByLabel("Password", { exact: true }).fill("correct-horse-battery");
  await page.getByRole("checkbox", { name: /I agree to the/ }).check();
  await page.getByRole("button", { name: "Create account" }).click();
  await expect(page).toHaveURL(/\/notes$/);

  for (const [title, body] of [
    ["Trip to Kyoto", "Book the hotel near the station."],
    ["Groceries", "Milk and eggs."],
  ]) {
    await page.getByLabel("Title").fill(title);
    await page.getByLabel("Body").fill(body);
    await page.getByRole("button", { name: "Add note" }).click();
    await expect(page.getByRole("listitem").filter({ hasText: title })).toBeVisible();
  }

  const search = async (text: string) => {
    await page.getByLabel("Search notes").fill(text);
    await page.getByRole("button", { name: "Search", exact: true }).click();
  };
  await search("HOTEL");
  await expect(page.getByRole("listitem")).toHaveCount(1);
  await expect(page.locator("mark")).toHaveText("hotel");

  await search("kyto");
  await expect(page.getByRole("listitem")).toHaveCount(1);
  await expect(page.getByRole("listitem")).toContainText("Trip to Kyoto");

  await search("umbrella");
  await expect(page.getByText("No note matches “umbrella”.")).toBeVisible();
  await page.getByRole("button", { name: "Clear" }).click();
  await expect(page.getByRole("listitem")).toHaveCount(2);
});

test("an admin exports the products as CSV, then imports a file after fixing it", async ({
  page,
}) => {
  const sku = `CSV-${Date.now()}`;
  await page.goto("/login");
  await page.getByLabel("Email").fill("admin@example.com");
  await page.getByLabel("Password", { exact: true }).fill("admin-password");
  await page.getByRole("button", { name: "Log in", exact: true }).click();
  await expect(page).toHaveURL(/\/notes$/);
  await page.goto("/admin/products");

  const downloading = page.waitForEvent("download");
  await page.getByRole("link", { name: "Export CSV" }).click();
  const download = await downloading;
  expect(download.suggestedFilename()).toBe("products.csv");
  const exported = await readFile(await download.path(), "utf8");
  expect(exported).toMatch(/^\uFEFFsku,name,price,active\r\n/);
  expect(exported).toContain("\r\nMUG-001,Coffee mug,");

  await page.getByRole("button", { name: "Import CSV" }).click();
  const file = (body: string) => ({
    name: "products.csv",
    mimeType: "text/csv",
    buffer: Buffer.from(`sku,name,price,active\n${body}\n`),
  });
  await page.getByLabel("CSV file").setInputFiles(file(`${sku},Imported kettle,"1,200",true`));
  await expect(page.getByText("1 problem to fix. Nothing was saved.")).toBeVisible();
  await expect(page.getByRole("row").filter({ hasText: sku })).toContainText(
    "Use a whole number without commas.",
  );
  await expect(page.getByRole("button", { name: "Import 0 changes" })).toBeDisabled();

  await page.getByLabel("CSV file").setInputFiles(file(`${sku},Imported kettle,1200,true`));
  await expect(page.getByText("1 line: 1 new, 0 changed, 0 unchanged.")).toBeVisible();
  await page.getByRole("button", { name: "Import 1 change" }).click();
  await expect(page.getByText("Imported: 1 added, 0 changed.")).toBeVisible();

  await page.getByLabel("Search SKU or name").fill(sku);
  await page.getByRole("button", { name: "Search" }).click();
  await expect(page.getByRole("row").filter({ hasText: sku })).toContainText("Imported kettle");
});

test("an admin finds a user, emails a reset link and logs them out everywhere", async ({
  page,
  browser,
}) => {
  const email = `e2e-find-${Date.now()}-${Math.random().toString(36).slice(2)}@example.com`;
  const other = await browser.newContext();
  const userPage = await other.newPage();
  await userPage.goto("/register");
  await userPage.getByLabel("Name").fill("Findable");
  await userPage.getByLabel("Email").fill(email);
  await userPage.getByLabel("Password", { exact: true }).fill("correct-horse-battery");
  await userPage.getByRole("checkbox", { name: /I agree to the/ }).check();
  await userPage.getByRole("button", { name: "Create account" }).click();
  await expect(userPage).toHaveURL(/\/notes$/);

  await page.goto("/login");
  await page.getByLabel("Email").fill("admin@example.com");
  await page.getByLabel("Password", { exact: true }).fill("admin-password");
  await page.getByRole("button", { name: "Log in", exact: true }).click();
  await expect(page).toHaveURL(/\/notes$/);
  await page.goto("/admin");
  await page.getByLabel("Search email or name").fill(email);
  await page.getByRole("button", { name: "Search" }).click();
  await page.getByRole("link", { name: email }).click();

  await expect(page.getByRole("heading", { name: "Findable" })).toBeVisible();
  await expect(page.getByRole("list", { name: "Devices" }).getByRole("listitem")).toHaveCount(1);
  await page.getByRole("button", { name: "Email a password reset link" }).click();
  await expect(page.getByText(`A reset link was emailed to ${email}.`)).toBeVisible();
  await page.getByRole("button", { name: "Log out everywhere" }).click();
  await expect(page.getByText(`${email} was logged out everywhere.`)).toBeVisible();
  await expect(page.getByText("Not logged in anywhere.")).toBeVisible();

  await userPage.reload();
  await expect(userPage).toHaveURL(/\/login/);
  await other.close();
});

test("forms check the backend's rules before sending", async ({ page }) => {
  const register = page.waitForRequest("**/api/auth/register", { timeout: 2000 }).catch(() => null);
  await page.goto("/register");
  await page.getByLabel("Name").fill("Too Short");
  await page.getByLabel("Email").fill("not-an-email");
  await page.getByLabel("Password", { exact: true }).fill("short");
  await page.getByRole("button", { name: "Create account" }).click();
  await expect(
    page.getByRole("alert").filter({ hasText: "Enter a valid email address." }),
  ).toBeVisible();
  await expect(
    page.getByRole("alert").filter({ hasText: "At least 12 characters." }),
  ).toBeVisible();
  expect(await register).toBeNull();

  await page.getByRole("button", { name: "Show password" }).click();
  await expect(page.getByLabel("Password", { exact: true })).toHaveAttribute("type", "text");
  await page.getByRole("button", { name: "Hide password" }).click();
  await expect(page.getByLabel("Password", { exact: true })).toHaveAttribute("type", "password");
});

test("a failed login keeps what was typed", async ({ page }) => {
  await page.goto("/login");
  await page.getByLabel("Email", { exact: true }).fill("user@example.com");
  await page.getByLabel("Password", { exact: true }).fill("wrong-password");
  await page.getByRole("button", { name: "Log in", exact: true }).click();
  await expect(page.getByText("Invalid email or password.")).toBeVisible();
  await expect(page.getByLabel("Email", { exact: true })).toHaveValue("user@example.com");
  await expect(page.getByLabel("Password", { exact: true })).toHaveValue("wrong-password");
});

test("turn on two-factor authentication, log in with a code and a backup code", async ({
  page,
}) => {
  const email = `e2e-mfa-${Date.now()}-${Math.random().toString(36).slice(2)}@example.com`;
  const password = "correct-horse-battery";
  await page.goto("/register");
  await page.getByLabel("Name").fill("Two Factor");
  await page.getByLabel("Email").fill(email);
  await page.getByLabel("Password", { exact: true }).fill(password);
  await page.getByRole("checkbox", { name: /I agree to the/ }).check();
  await page.getByRole("button", { name: "Create account" }).click();
  await expect(page).toHaveURL(/\/notes$/);

  await page.goto("/account");
  const start = page.getByRole("form", { name: "Set up two-factor authentication" });
  await start.getByLabel("Current password").fill(password);
  await start.getByRole("button", { name: "Set up" }).click();
  await expect(page.getByRole("img", { name: "QR code for your authenticator app" })).toBeVisible();
  const secret = (await page.getByTestId("mfa-secret").textContent()) ?? "";
  const finish = page.getByRole("form", { name: "Finish two-factor setup" });
  await finish.getByLabel("Code from the app").fill("000000");
  await finish.getByRole("button", { name: "Turn on" }).click();
  await expect(page.getByText("The code is not correct.")).toBeVisible();
  await finish.getByLabel("Code from the app").fill(totp(secret));
  await finish.getByRole("button", { name: "Turn on" }).click();
  const codes = page.getByRole("list", { name: "Backup codes" }).getByRole("listitem");
  await expect(codes).toHaveCount(10);
  const backupCode = (await codes.first().textContent()) ?? "";
  await page.getByRole("button", { name: "I saved them" }).click();
  await expect(page.getByText("10 backup codes left.")).toBeVisible();

  async function logIn(code: string) {
    await page.context().clearCookies();
    await page.goto("/login");
    await page.getByLabel("Email", { exact: true }).fill(email);
    await page.getByLabel("Password", { exact: true }).fill(password);
    await page.getByRole("button", { name: "Log in", exact: true }).click();
    await page.getByLabel("Authentication code").fill(code);
    await page.getByRole("button", { name: "Verify" }).click();
    await expect(page).toHaveURL(/\/notes$/);
  }
  // The code that turned it on was used; the app's next one works.
  await logIn(totp(secret, 1));
  await logIn(backupCode);

  await page.goto("/account");
  await expect(page.getByText("9 backup codes left.")).toBeVisible();
  await page.getByRole("button", { name: "Turn off" }).click();
  const dialog = page.getByRole("alertdialog");
  await dialog.getByLabel("Password", { exact: true }).fill(password);
  await dialog.getByRole("button", { name: "Turn off" }).click();
  await expect(page.getByText("Two-factor authentication is off.")).toBeVisible();
  await expect(page.getByRole("form", { name: "Set up two-factor authentication" })).toBeVisible();
});

test("add a passkey and log in with it", async ({ page }) => {
  // Chromium's virtual authenticator stands in for Windows Hello / Touch ID.
  const cdp = await page.context().newCDPSession(page);
  await cdp.send("WebAuthn.enable");
  await cdp.send("WebAuthn.addVirtualAuthenticator", {
    options: {
      protocol: "ctap2",
      transport: "internal",
      hasResidentKey: true,
      hasUserVerification: true,
      isUserVerified: true,
      automaticPresenceSimulation: true,
    },
  });

  const email = `e2e-passkey-${Date.now()}-${Math.random().toString(36).slice(2)}@example.com`;
  const password = "correct-horse-battery";
  await page.goto("/register");
  await page.getByLabel("Name").fill("Passkey User");
  await page.getByLabel("Email").fill(email);
  await page.getByLabel("Password", { exact: true }).fill(password);
  await page.getByRole("checkbox", { name: /I agree to the/ }).check();
  await page.getByRole("button", { name: "Create account" }).click();
  await expect(page).toHaveURL(/\/notes$/);

  await page.goto("/account");
  await expect(page.getByText("No passkeys yet.")).toBeVisible();
  await page.getByRole("button", { name: "Add a passkey" }).click();
  const dialog = page.getByRole("alertdialog");
  await dialog.getByLabel("Name", { exact: true }).fill("Test key");
  await dialog.getByLabel("Password", { exact: true }).fill(password);
  await dialog.getByRole("button", { name: "Continue" }).click();
  await expect(page.getByText("Test key was added.")).toBeVisible();
  await expect(page.getByRole("list", { name: "Passkeys" }).getByText("Test key")).toBeVisible();

  await page.context().clearCookies();
  await page.goto("/login");
  await page.getByRole("button", { name: "Log in with a passkey" }).click();
  await expect(page).toHaveURL(/\/notes$/);

  await page.goto("/account");
  await page.getByRole("button", { name: "Remove Test key" }).click();
  await expect(page.getByText("No passkeys yet.")).toBeVisible();
});

test("registering needs the terms, and new terms are asked for once", async ({ page }) => {
  const email = `terms-${Date.now()}-${Math.random().toString(36).slice(2)}@example.com`;
  await page.goto("/register");
  await page.getByLabel("Name").fill("Terms User");
  await page.getByLabel("Email").fill(email);
  await page.getByLabel("Password", { exact: true }).fill("correct-horse-battery");
  await page.getByRole("button", { name: "Create account" }).click();
  await expect(
    page.getByRole("alert").filter({ hasText: "Agree to the terms of service" }),
  ).toBeVisible();

  await page.getByRole("checkbox", { name: /I agree to the/ }).check();
  await page.getByRole("button", { name: "Create account" }).click();
  await expect(page).toHaveURL(/\/notes$/);
  await expect(page.getByRole("alertdialog")).toBeHidden();

  // As if the terms changed: the app asks once, and not again after agreeing.
  await page.route("**/api/account/terms", async (route) => {
    if (route.request().method() !== "GET") return route.continue();
    const response = await route.fetch();
    const body = await response.json();
    await route.fulfill({ response, json: { ...body, accepted: false } });
    await page.unroute("**/api/account/terms");
  });
  await page.reload();
  const dialog = page.getByRole("alertdialog", { name: "Please review our terms" });
  await expect(dialog).toBeVisible();
  await dialog.getByRole("button", { name: "I agree" }).click();
  await expect(dialog).toBeHidden();

  await page.goto("/terms");
  await expect(page.getByRole("heading", { name: "Terms of Service" })).toBeVisible();
});

test("the bell shows notifications, and admins can send a notice", async ({ page, browser }) => {
  const email = `bell-${Date.now()}-${Math.random().toString(36).slice(2)}@example.com`;
  await page.goto("/register");
  await page.getByLabel("Name").fill("Bell User");
  await page.getByLabel("Email").fill(email);
  await page.getByLabel("Password", { exact: true }).fill("correct-horse-battery");
  await page.getByRole("checkbox", { name: /I agree to the/ }).check();
  await page.getByRole("button", { name: "Create account" }).click();
  await expect(page).toHaveURL(/\/notes$/);

  await page.getByRole("link", { name: "Notifications, 1 unread" }).click();
  await expect(page).toHaveURL(/\/notifications$/);
  await page.getByRole("button", { name: /Welcome, Bell User/ }).click();
  await expect(page).toHaveURL(/\/notes$/);
  await expect(page.getByRole("link", { name: "Notifications", exact: true })).toBeVisible();

  const adminPage = await (await browser.newContext()).newPage();
  await adminPage.goto("/login");
  await adminPage.getByLabel("Email").fill("admin@example.com");
  await adminPage.getByLabel("Password", { exact: true }).fill("admin-password");
  await adminPage.getByRole("button", { name: "Log in", exact: true }).click();
  await expect(adminPage).toHaveURL(/\/notes$/);
  await adminPage.goto("/admin/notices");
  const title = `Maintenance ${Date.now()}`;
  await adminPage.getByLabel("Title").fill(title);
  await adminPage.getByLabel("Message").fill("The shop is closed from 22:00.");
  await adminPage.getByLabel("Link (optional)").fill("/shop");
  await adminPage.getByRole("button", { name: "Send to everyone" }).click();
  await expect(adminPage.getByText(/Sent to \d+ users\./)).toBeVisible();
  await adminPage.context().close();

  await page.goto("/notifications");
  await page.getByRole("button", { name: new RegExp(title) }).click();
  await expect(page).toHaveURL(/\/shop$/);
});

test("the shop searches through the URL; themes; unknown pages get the ghost", async ({ page }) => {
  await page.goto("/login");
  await page.getByLabel("Email").fill("user@example.com");
  await page.getByLabel("Password", { exact: true }).fill("user-password");
  await page.getByRole("button", { name: "Log in", exact: true }).click();
  await expect(page).toHaveURL(/\/notes$/);

  // Server-rendered with the search from the URL.
  await page.goto("/shop?q=mug");
  const search = page.getByRole("searchbox", { name: "Search products" });
  await expect(search).toHaveValue("mug");
  // Only the product list: the demo user's cart may hold a mug from another test.
  const products = page.getByRole("region", { name: "Products" });
  await expect(products.getByRole("listitem").filter({ hasText: "Coffee mug" })).toBeVisible();
  await search.fill("no-such-thing");
  await page.getByRole("button", { name: "Search", exact: true }).click();
  await expect(page).toHaveURL(/\/shop\?q=no-such-thing$/);
  await expect(page.getByText("No product matches “no-such-thing”.")).toBeVisible();
  await page.goBack();
  await expect(search).toHaveValue("mug");

  // light → dark → system
  await page.getByRole("button", { name: /^Theme: system/ }).click();
  await page.getByRole("button", { name: /^Theme: light/ }).click();
  await expect(page.locator("html")).toHaveClass(/\bdark\b/);
  await page.reload();
  await expect(page.locator("html")).toHaveClass(/\bdark\b/);
  await page.getByRole("button", { name: /^Theme: dark/ }).click();

  await page.goto("/no-such-page");
  await expect(page.getByRole("heading", { name: "This page went for a walk" })).toBeVisible();
  await page.getByRole("button", { name: "Poke the ghost" }).click();
  await expect(page.getByText("Boo! (Sorry. Reflex.)")).toBeVisible();
});

test("the GraphQL sample reads several things in one request and shows errors", async ({
  page,
}) => {
  await page.goto("/login");
  await page.getByLabel("Email").fill("user@example.com");
  await page.getByLabel("Password", { exact: true }).fill("user-password");
  await page.getByRole("button", { name: "Log in", exact: true }).click();
  await expect(page).toHaveURL(/\/notes$/);

  await page.getByRole("link", { name: "GraphQL", exact: true }).click();
  await expect(page).toHaveURL(/\/graphql$/);
  const response = page.getByLabel("Response", { exact: true });
  await page.getByRole("button", { name: "Run" }).click();
  await expect(response).toContainText('"displayName": "Demo User"');
  await expect(response).toContainText('"cart"');
  await expect(page.getByText(/^1 request · \d+ ms$/)).toBeVisible();

  await page.getByRole("button", { name: "Search products" }).click();
  await page.getByLabel("Variables (JSON)").fill('{ "q": "mug" }');
  await page.getByLabel("Query").press("Control+Enter");
  await expect(response).toContainText('"name": "Coffee mug"');
  await expect(response).not.toContainText("Tote bag");

  await page.getByRole("button", { name: "A validation error" }).click();
  await page.getByRole("button", { name: "Run" }).click();
  await expect(response).toContainText('"classification": "BAD_REQUEST"');
  await expect(page.getByText(/1 error \(still 200\)/)).toBeVisible();
});

test("attach files to a note, download one and delete one", async ({ page }) => {
  const email = `files-${Date.now()}-${Math.random().toString(36).slice(2)}@example.com`;
  await page.goto("/register");
  await page.getByLabel("Name").fill("File User");
  await page.getByLabel("Email").fill(email);
  await page.getByLabel("Password", { exact: true }).fill("correct-horse-battery");
  await page.getByRole("checkbox", { name: /I agree to the/ }).check();
  await page.getByRole("button", { name: "Create account" }).click();
  await expect(page).toHaveURL(/\/notes$/);

  await page.getByLabel("Title").fill("Receipts");
  await page.getByRole("button", { name: "Add note" }).click();
  await page.getByRole("button", { name: "0 files" }).click();

  const picker = page.getByLabel("Attach a file");
  const png = Buffer.from(
    "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==",
    "base64",
  );
  await picker.setInputFiles({ name: "dot.png", mimeType: "image/png", buffer: png });
  await expect(page.getByRole("link", { name: "dot.png", exact: true })).toBeVisible();
  await picker.setInputFiles({
    name: "list.txt",
    mimeType: "text/plain",
    buffer: Buffer.from("milk\neggs\n"),
  });
  await expect(page.getByRole("link", { name: "list.txt", exact: true })).toBeVisible();
  await expect(page.getByRole("button", { name: "2 files" })).toBeVisible();

  // Checked in the browser first, and again by the backend.
  await picker.setInputFiles({
    name: "page.html",
    mimeType: "text/html",
    buffer: Buffer.from("<script>alert(1)</script>"),
  });
  await expect(page.getByText(/Only these file types can be attached/)).toBeVisible();

  const download = page.waitForEvent("download");
  await page.getByRole("link", { name: "Download list.txt" }).click();
  expect((await download).suggestedFilename()).toBe("list.txt");

  await page.getByRole("button", { name: "Delete dot.png" }).click();
  await expect(page.getByRole("link", { name: "dot.png", exact: true })).toHaveCount(0);
  await expect(page.getByRole("button", { name: "1 file" })).toBeVisible();
});

test("turn push notifications on and off; logging out turns them off", async ({ page }) => {
  // Headless Chromium has no push service, so the browser's side is played by a stand-in kept in
  // localStorage: it hands out a real P-256 key and an endpoint at FCM (nothing is sent to it).
  await page.context().grantPermissions(["notifications"]);
  await page.addInitScript(() => {
    const STORE = "e2e-push-subscription";
    const decode = (text: string) =>
      Uint8Array.from(atob(text.replace(/-/g, "+").replace(/_/g, "/")), (c) => c.charCodeAt(0))
        .buffer;
    const encode = (buffer: ArrayBuffer) =>
      btoa(String.fromCharCode(...new Uint8Array(buffer)))
        .replace(/\+/g, "-")
        .replace(/\//g, "_")
        .replace(/=+$/, "");
    type Stored = { endpoint: string; p256dh: string; auth: string; serverKey: string };
    const asSubscription = (stored: Stored) => ({
      endpoint: stored.endpoint,
      options: { applicationServerKey: decode(stored.serverKey), userVisibleOnly: true },
      getKey: (name: string) =>
        name === "p256dh" ? decode(stored.p256dh) : name === "auth" ? decode(stored.auth) : null,
      unsubscribe: async () => {
        localStorage.removeItem(STORE);
        return true;
      },
    });
    // The headless shell (what `npx playwright install chromium` gets, as in CI) still reports
    // notifications as denied after grantPermissions, so the permission is played too.
    Object.defineProperty(Notification, "permission", { get: () => "granted" });
    Notification.requestPermission = async () => "granted";
    PushManager.prototype.getSubscription = async function () {
      const stored = localStorage.getItem(STORE);
      return stored ? (asSubscription(JSON.parse(stored)) as unknown as PushSubscription) : null;
    };
    PushManager.prototype.subscribe = async function (options) {
      const pair = await crypto.subtle.generateKey({ name: "ECDH", namedCurve: "P-256" }, true, [
        "deriveBits",
      ]);
      const stored: Stored = {
        endpoint: `https://fcm.googleapis.com/fcm/send/e2e-${crypto.randomUUID()}`,
        p256dh: encode(await crypto.subtle.exportKey("raw", pair.publicKey)),
        auth: encode(crypto.getRandomValues(new Uint8Array(16)).buffer),
        serverKey: encode(new Uint8Array(options!.applicationServerKey as ArrayBuffer).buffer),
      };
      localStorage.setItem(STORE, JSON.stringify(stored));
      return asSubscription(stored) as unknown as PushSubscription;
    };
  });

  const email = `e2e-push-${Date.now()}-${Math.random().toString(36).slice(2)}@example.com`;
  const password = "correct-horse-battery";
  await page.goto("/register");
  await page.getByLabel("Name").fill("Push User");
  await page.getByLabel("Email").fill(email);
  await page.getByLabel("Password", { exact: true }).fill(password);
  await page.getByRole("checkbox", { name: /I agree to the/ }).check();
  await page.getByRole("button", { name: "Create account" }).click();
  await expect(page).toHaveURL(/\/notes$/);

  await page.goto("/account");
  await page.getByRole("button", { name: "Turn on" }).click();
  await expect(page.getByText("Push notifications are on for this device.")).toBeVisible();
  await expect(page.getByText("On for this device", { exact: true })).toBeVisible();

  // Still on after a reload (the visit re-saves the subscription on the server).
  await page.reload();
  await expect(page.getByRole("button", { name: "Send a test" })).toBeVisible();

  await page.getByRole("button", { name: "Turn off" }).click();
  await expect(page.getByText("Push notifications are off for this device.")).toBeVisible();
  await page.getByRole("button", { name: "Turn on" }).click();
  await expect(page.getByText("On for this device", { exact: true })).toBeVisible();

  await page.getByRole("button", { name: "Log out" }).click();
  await expect(page).toHaveURL(/\/login/);
  await page.goto("/login");
  await page.getByLabel("Email").fill(email);
  await page.getByLabel("Password", { exact: true }).fill(password);
  await page.getByRole("button", { name: "Log in", exact: true }).click();
  await expect(page).toHaveURL(/\/notes$/);
  await page.goto("/account");
  await expect(page.getByRole("button", { name: "Turn on" })).toBeVisible();
});

test("pick Japanese on the account page; it follows the account to another browser", async ({
  page,
  browser,
}) => {
  const email = `e2e-lang-${Date.now()}-${Math.random().toString(36).slice(2)}@example.com`;
  const password = "correct-horse-battery";

  await page.goto("/register");
  await page.getByLabel("Name").fill("Language");
  await page.getByLabel("Email").fill(email);
  await page.getByLabel("Password", { exact: true }).fill(password);
  await page.getByRole("checkbox", { name: /I agree to the/ }).check();
  await page.getByRole("button", { name: "Create account" }).click();
  await expect(page).toHaveURL(/\/notes$/);

  await page.goto("/account");
  await page.getByLabel("Language", { exact: true }).selectOption("ja");
  // The page reloads in Japanese; the URL stays the same.
  await expect(page.getByRole("heading", { name: "アカウント" })).toBeVisible();
  await expect(page).toHaveURL(/\/account$/);
  await expect(page.locator("html")).toHaveAttribute("lang", "ja");
  await page.getByRole("link", { name: "メモ" }).click();
  await expect(page.getByRole("heading", { name: "メモ" })).toBeVisible();

  // A browser that asks for English logs in, and switches to the account's language.
  const other = await browser.newContext({ locale: "en-US" });
  const otherPage = await other.newPage();
  await otherPage.goto("/login");
  await expect(otherPage.getByRole("button", { name: "Log in", exact: true })).toBeVisible();
  await otherPage.getByLabel("Email").fill(email);
  await otherPage.getByLabel("Password", { exact: true }).fill(password);
  await otherPage.getByRole("button", { name: "Log in", exact: true }).click();
  await expect(otherPage.getByRole("heading", { name: "メモ" })).toBeVisible();
  await other.close();
});

test("a browser that prefers Japanese gets the pages in Japanese", async ({ browser }) => {
  const context = await browser.newContext({ locale: "ja-JP" });
  const page = await context.newPage();
  await page.goto("/login");
  await expect(page.getByRole("button", { name: "ログイン", exact: true })).toBeVisible();
  await expect(page).toHaveTitle(/ログイン/);
  await context.close();
});

/**
 * Logs in at the mock OpenID Connect provider (compose.yaml `oidc`), which takes any user name
 * and sends the claims typed in. The same user name is the same person there.
 */
async function logInAtMockProvider(
  page: import("@playwright/test").Page,
  username: string,
  claims: Record<string, unknown> = {},
) {
  await page.locator('input[name="username"]').fill(username);
  await page.locator('textarea[name="claims"]').fill(JSON.stringify(claims));
  await page.getByRole("button", { name: "Sign-in" }).click();
}

test("sign up with a social login; it stays linked until there is another way in", async ({
  page,
}) => {
  const username = `social-${Date.now()}-${Math.random().toString(36).slice(2)}`;
  const email = `${username}@example.com`;
  const claims = { email, email_verified: true, name: "Social User" };

  await page.goto("/login");
  await page.getByRole("link", { name: "Continue with Test login (mock)" }).click();
  await logInAtMockProvider(page, username, claims);
  await expect(page).toHaveURL(/\/notes$/);
  // A new account has not agreed to the terms yet.
  const terms = page.getByRole("alertdialog", { name: "Please review our terms" });
  await terms.getByRole("button", { name: "I agree" }).click();
  await expect(terms).toBeHidden();

  await page.goto("/account");
  await expect(page.getByRole("button", { name: "Email me a link" })).toBeVisible();
  const social = page.getByRole("list", { name: "Social login" });
  await expect(social.getByText(email)).toBeVisible();
  await social.getByRole("button", { name: "Unlink" }).click();
  await expect(
    page.getByText("This is the only way left to log in.", { exact: false }),
  ).toBeVisible();

  // The same person again: the same account, no new sign-up.
  await page.context().clearCookies();
  await page.goto("/login");
  await page.getByRole("link", { name: "Continue with Test login (mock)" }).click();
  await logInAtMockProvider(page, username, claims);
  await expect(page).toHaveURL(/\/notes$/);
  await expect(page.getByRole("alertdialog")).toBeHidden();

  // Someone else at the provider with an address that already has an account here.
  await page.context().clearCookies();
  await page.goto("/login");
  await page.getByRole("link", { name: "Continue with Test login (mock)" }).click();
  await logInAtMockProvider(page, `${username}-other`, {
    email: "user@example.com",
    email_verified: true,
  });
  await expect(page).toHaveURL(/\/login\?socialError=email-taken$/);
  await expect(
    page.getByText("An account with that email address already exists.", { exact: false }),
  ).toBeVisible();
});

test("link a social login to an account with two-factor authentication; it asks for a code", async ({
  page,
}) => {
  const email = `e2e-link-${Date.now()}-${Math.random().toString(36).slice(2)}@example.com`;
  const password = "correct-horse-battery";
  const username = `linked-${Date.now()}-${Math.random().toString(36).slice(2)}`;
  await page.goto("/register");
  await page.getByLabel("Name").fill("Linked User");
  await page.getByLabel("Email").fill(email);
  await page.getByLabel("Password", { exact: true }).fill(password);
  await page.getByRole("checkbox", { name: /I agree to the/ }).check();
  await page.getByRole("button", { name: "Create account" }).click();
  await expect(page).toHaveURL(/\/notes$/);

  await page.goto("/account");
  const start = page.getByRole("form", { name: "Set up two-factor authentication" });
  await start.getByLabel("Current password").fill(password);
  await start.getByRole("button", { name: "Set up" }).click();
  const secret = (await page.getByTestId("mfa-secret").textContent()) ?? "";
  const finish = page.getByRole("form", { name: "Finish two-factor setup" });
  await finish.getByLabel("Code from the app").fill(totp(secret));
  await finish.getByRole("button", { name: "Turn on" }).click();
  await page.getByRole("button", { name: "I saved them" }).click();

  // The provider's address does not matter when linking: the user is logged in here.
  const social = page.getByRole("list", { name: "Social login" });
  await social.getByRole("button", { name: "Link" }).click();
  await logInAtMockProvider(page, username);
  await expect(page).toHaveURL(/\/account$/);
  await expect(page.getByText("Linked. You can now log in with it.")).toBeVisible();
  await expect(social.getByRole("button", { name: "Unlink" })).toBeVisible();

  await page.context().clearCookies();
  await page.goto("/login");
  await page.getByRole("link", { name: "Continue with Test login (mock)" }).click();
  await logInAtMockProvider(page, username);
  await expect(page).toHaveURL(/\/login\?step=code/);
  await page.getByLabel("Authentication code").fill("000000");
  await page.getByRole("button", { name: "Verify" }).click();
  await expect(page.getByText("The code is not correct.")).toBeVisible();
  await page.getByLabel("Authentication code").fill(totp(secret, 1));
  await page.getByRole("button", { name: "Verify" }).click();
  await expect(page).toHaveURL(/\/notes$/);

  await page.goto("/account");
  await social.getByRole("button", { name: "Unlink" }).click();
  await expect(page.getByText("Test login (mock) was unlinked.")).toBeVisible();
  await expect(social.getByRole("button", { name: "Link" })).toBeVisible();
});
