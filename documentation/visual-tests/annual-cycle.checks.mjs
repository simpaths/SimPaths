import { expect, test } from "@playwright/test";

test("model overview keeps the diagram, notes and module links usable", async ({ page }) => {
  const diagramRequests = [];
  page.on("request", request => {
    if (new URL(request.url()).pathname.endsWith("/model-structure-uk.svg")) diagramRequests.push(request.url());
  });
  await page.goto("/overview/");
  await expect(page.locator('script[src*="annual-cycle.js"]')).toHaveCount(0);
  const diagram = page.locator("figure.module-diagram");
  const intro = page.locator(".model-overview > p").first();
  await expect(intro).toContainText("SimPaths is an open-source framework for modelling individual and household life course events.");
  // The full introduction occupies the opening screen on a phone.
  if (page.viewportSize().width < 680) {
    await page.locator(".model-overview > p").getByRole("link", { name: "UK model", exact: true }).click();
    await expect(page).toHaveURL(/#model-structure$/);
  }
  await expect(diagram).toBeInViewport();
  const image = diagram.locator("svg.module-diagram__structure");
  await expect(image).toHaveCount(1);
  expect(diagramRequests).toEqual([]);
  await expect(page.getByRole("link", { name: /Full diagram/ })).toHaveAttribute("href", /model-structure-uk\.svg$/);
  await expect(diagram.getByRole("group", { name: "UK model methods" }).getByRole("link")).toHaveCount(12);

  const notes = page.locator(".diagram-key__notes");
  await expect(notes.locator("dl")).toBeHidden();
  await notes.locator(":scope > summary").click();
  await expect(notes.locator("dl")).toBeVisible();
  await notes.locator(":scope > summary").click();
  await expect(notes.locator("dl")).toBeHidden();
  await expect(page.getByRole("heading", { name: "Transitions and individual variation", exact: true })).toBeVisible();

  await page.setViewportSize({ width: 320, height: 720 });
  const flow = diagram.locator(".module-diagram__flow");
  await expect(flow).toBeVisible();
  await expect(image).toBeHidden();
  const bounds = await diagram.locator(".module-diagram__map").boundingBox();
  const arrows = await flow.boundingBox();
  expect(arrows.height).toBeCloseTo(bounds.height, 0);
  expect(arrows.width).toBeCloseTo((await diagram.boundingBox()).width, 0);

  await page.locator(".model-overview__components").getByRole("link", { name: "Social care", exact: true }).click();
  await expect(page).toHaveURL(/\/overview\/modules\/social-care\/$/);
});

test("the structure links to the methods at the centre of each module", async ({ page }) => {
  const errors = [];
  page.on("pageerror", error => errors.push(error.message));
  await page.goto("/overview/#model-structure");
  const map = page.getByRole("group", { name: "UK model methods" });
  const targets = map.getByRole("link");
  await expect(targets).toHaveCount(12);
  for (const target of await targets.all()) {
    await expect(target).toBeVisible();
    await target.scrollIntoViewIfNeeded();
    expect(await target.evaluate(node => {
      const r = node.getBoundingClientRect();
      return document.elementFromPoint(r.left + r.width / 2, r.top + r.height / 2)?.closest("a") === node.closest("a");
    })).toBe(true);
  }
  const wealth = map.getByRole("link", { name: "Wealth module" });
  await expect(wealth).toHaveCSS("background-color", "rgba(0, 0, 0, 0)");
  const restingBorder = await wealth.evaluate(link => getComputedStyle(link).boxShadow);
  await wealth.hover();
  await expect(wealth).toHaveCSS("box-shadow", restingBorder);
  if (await page.locator(".module-diagram__structure").isVisible()) {
    await expect(wealth).toHaveCSS("mix-blend-mode", "soft-light");
    await expect(wealth).not.toHaveCSS("background-color", "rgba(0, 0, 0, 0)");
  } else {
    await expect(wealth).toHaveCSS("background-color", "rgba(0, 0, 0, 0)");
  }
  await wealth.click();
  await expect(page).toHaveURL(/\/overview\/modules\/wealth\/$/);
  await expect(page.getByRole("heading", { name: "Housing and mortgages", exact: true })).toBeVisible();
  await page.getByRole("navigation", { name: "Breadcrumb" }).getByRole("link", { name: "Simulated Modules" }).click();
  await expect(page.locator("#simulated-modules")).toBeInViewport();
  const retirement = map.getByRole("link", { name: "Retirement and pension income" });
  await wealth.press("Shift+Tab");
  await expect(retirement).toBeFocused();
  await expect(retirement).toHaveCSS("outline-style", "solid");
  await retirement.press("Enter");
  await expect(page).toHaveURL(/\/investment-income\/#retirement$/);
  await expect(page.locator("#retirement")).toBeInViewport();
  expect(errors).toEqual([]);
});

test("model overview remains readable and navigable without JavaScript", async ({ browser, baseURL }) => {
  const context = await browser.newContext({ javaScriptEnabled: false, baseURL, viewport: { width: 1440, height: 900 } });
  const page = await context.newPage();
  await page.goto("/overview/");
  const structure = page.getByRole("img", { name: "SimPaths UK model structure", exact: true });
  await expect(structure).toBeVisible();
  await expect(structure).toHaveAccessibleDescription(/Conceptual annual module cycle/);
  await page.getByRole("link", { name: "Wealth module", exact: true }).click();
  await expect(page).toHaveURL(/\/overview\/modules\/wealth\/$/);
  await page.goBack();
  const notes = page.locator(".diagram-key__notes");
  await notes.locator(":scope > summary").click();
  await expect(notes.locator("dl")).toBeVisible();
  await page.locator(".model-overview__components").getByRole("link", { name: "Disposable income", exact: true }).click();
  await expect(page).toHaveURL(/\/overview\/modules\/disposable-income\/$/);
  await context.close();
});
