import { expect, test } from "@playwright/test";

test("model features keep one explanation open and support keyboard navigation", async ({ page }) => {
  await page.goto("/");
  const exhibit = page.locator(".sp-feature-exhibit");
  const buttons = exhibit.getByRole("button");
  await expect(exhibit).toHaveClass(/is-ready/);
  await expect(buttons).toHaveText([
    "Connected life domains", "Behavioural responses", "Tax–benefit detail", "Alternative assumptions"
  ]);
  await expect(exhibit.locator('[aria-expanded="true"]')).toHaveCount(1);
  await expect(exhibit.locator(".sp-feature-exhibit__body:visible")).toHaveCount(1);
  await expect(exhibit.locator(".sp-feature-exhibit__visual:visible")).toHaveCount(1);
  await expect(exhibit.getByRole("region")).toHaveCount(1);
  await expect(exhibit.getByRole("heading", { level: 3 })).toHaveCount(4);
  await expect(page.locator("#feature-domains-body")).toContainText("Earlier circumstances influence later outcomes");

  await buttons.first().focus();
  await buttons.first().press("Enter");
  await expect(buttons.first()).toHaveAttribute("aria-expanded", "true");
  await buttons.first().press("ArrowDown");
  await expect(buttons.nth(1)).toBeFocused();
  await expect(buttons.first()).toHaveAttribute("aria-expanded", "true");
  await buttons.nth(1).press("Enter");
  await expect(buttons.nth(1)).toHaveAttribute("aria-expanded", "true");
  await expect(page.locator("#feature-behaviour-body")).toBeVisible();
  await expect(page.locator("#feature-domains-body")).toBeHidden();
  await buttons.nth(1).press("End");
  await expect(buttons.last()).toBeFocused();
  await buttons.last().press("Space");
  await expect(page.locator("#feature-assumptions-visual")).toBeVisible();
  await expect(exhibit.locator('[aria-expanded="true"]')).toHaveCount(1);
  await expect(exhibit.getByRole("region")).toHaveAttribute("aria-labelledby", "feature-assumptions-trigger");
  await expect(page.locator("#feature-assumptions-visual")).toHaveAttribute("data-trajectory-progress", "1.000");

  // Return through Material's instant navigation: a new page must get fresh bindings.
  await page.getByRole("link", { name: "Explore model assumptions", exact: true }).click();
  await expect(page).toHaveURL(/\/overview\/parameterisation\//);
  await page.getByRole("link", { name: "SimPaths home", exact: true }).click();
  await expect(page).toHaveURL(/\/$/);
  await expect(exhibit).toHaveClass(/is-ready/);
  await buttons.nth(2).click();
  await expect(page.locator("#feature-tax-body")).toBeVisible();
  await expect(exhibit.locator('[aria-expanded="true"]')).toHaveCount(1);
});

test("feature diagrams fit the reading layout and keep their labels visible", async ({ page }, testInfo) => {
  await page.goto("/");
  const exhibit = page.locator(".sp-feature-exhibit");
  await expect(exhibit).toHaveClass(/is-ready/);
  const buttons = exhibit.getByRole("button");
  for (let index = 0; index < 4; index++) {
    if (index) await buttons.nth(index).click();
    const figure = exhibit.locator(".sp-feature-exhibit__visual:visible");
    const diagram = figure.locator("svg:visible");
    await expect(diagram).toHaveCount(1);
    await expect(diagram).toHaveClass(new RegExp(`sp-feature-diagram--${testInfo.project.name}`));
    // Every feature name serves once as both its heading and its control.
    await expect(exhibit.getByRole("heading", { level: 3 })).toHaveCount(4);
    const composition = await figure.evaluate(visual => {
      const exhibit = visual.closest('.sp-feature-exhibit');
      const active = visual.closest('.sp-feature-exhibit__item');
      const heading = active.querySelector('h3').getBoundingClientRect();
      const body = active.querySelector('.sp-feature-exhibit__body').getBoundingClientRect();
      const figure = visual.getBoundingClientRect();
      return { explanationFollowsHeading: body.top >= heading.bottom - 1,
        illustrationBesideList: figure.left >= body.right && Math.abs(figure.top - exhibit.getBoundingClientRect().top) < 1,
        illustrationFollowsExplanation: figure.top >= body.bottom - 1 };
    });
    expect(composition.explanationFollowsHeading).toBe(true);
    expect(testInfo.project.name === 'desktop' ? composition.illustrationBesideList : composition.illustrationFollowsExplanation).toBe(true);
    const layout = await diagram.evaluate(svg => {
      const box = svg.getBoundingClientRect();
      return {
        outside: [...svg.querySelectorAll("text")].filter(text => {
          const r = text.getBoundingClientRect();
          return r.left < box.left - 1 || r.right > box.right + 1;
        }).map(text => text.textContent),
        overflow: document.documentElement.scrollWidth - innerWidth,
        labelSizes: [...svg.querySelectorAll("text.label")].map(text => text.getBoundingClientRect().height),
        description: svg.querySelector("desc")?.textContent
      };
    });
    expect(layout.outside).toEqual([]);
    expect(layout.overflow).toBeLessThanOrEqual(1);
    expect(layout.labelSizes.every(height => height <= 22)).toBe(true);
    expect(layout.description.length).toBeGreaterThan(50);
  }
  const assumptions = page.locator("#feature-assumptions-visual svg:visible");
  const paths = assumptions.locator('[data-time-reveal] path');
  expect(await paths.count()).toBeGreaterThanOrEqual(2);
  for (const path of await paths.all()) await expect(path).toHaveCSS("stroke-dasharray", "none");
  await expect(assumptions).toContainText("50.1");
  await expect(assumptions).toContainText("32.7");
  expect(await page.locator("[id]").evaluateAll(nodes => {
    const ids = nodes.map(node => node.id);
    return ids.filter((id, index) => ids.indexOf(id) !== index);
  })).toEqual([]);
});

test("method diagrams keep each step visible with and without motion", async ({ page }) => {
  await page.emulateMedia({ reducedMotion: "no-preference" });
  await page.goto("/#model-features");
  for (const name of ["Behavioural responses", "Tax–benefit detail"]) {
    await page.getByRole("button", { name, exact: true }).click();
    const figure = page.locator(".sp-feature-exhibit__visual:visible");
    await figure.scrollIntoViewIfNeeded();
    await expect(figure).toHaveCSS("opacity", "1");
    const diagram = figure.getByRole("img");
    await expect(diagram).toHaveAccessibleDescription(/disposable income/i);
    const routes = diagram.locator(".route");
    expect(await routes.count()).toBeGreaterThan(1);
    // A vertical SVG path has a zero-width bounding box even when its stroke is visible.
    const drawn = await routes.evaluateAll(paths => paths.every(path => {
      const style = getComputedStyle(path);
      return path.getTotalLength() > 0 && path.getClientRects().length > 0 &&
        style.visibility === "visible" && style.opacity === "1" && style.stroke !== "none" &&
        parseFloat(style.strokeWidth) > 0 && style.strokeDasharray === "none";
    }));
    expect(drawn).toBe(true);
    const highlights = diagram.locator("path[data-trace]");
    const junctions = diagram.locator("circle[data-emphasize]");
    await expect(junctions).toHaveCount(2);
    // The highlight fills the whole path once and stays. Only life domains use travelling trails.
    await expect.poll(() => highlights.evaluateAll(paths => paths.some(path => {
      const offset = parseFloat(getComputedStyle(path).strokeDashoffset);
      return offset > 0 && offset < 1;
    })), { intervals: [100] }).toBe(true);
    await expect.poll(() => highlights.evaluateAll(paths => paths.every(path => {
      const style = getComputedStyle(path);
      return parseFloat(style.strokeDashoffset) === 0 && style.animationName === "none" &&
        style.opacity === "1" && parseFloat(style.strokeDasharray) === 1;
    }))).toBe(true);
    await expect(diagram.locator(".junction.is-emphasized")).toHaveCount(2);
    await page.emulateMedia({ reducedMotion: "reduce" });
    await expect(figure).toHaveAttribute("data-motion-state", "complete");
    await expect(diagram.locator(".junction.is-emphasized")).toHaveCount(2);
    for (const path of await highlights.all()) await expect(path).toHaveCSS("stroke-dashoffset", "0px");
    await page.emulateMedia({ reducedMotion: "no-preference" });
  }
});

test("population trajectories reveal together and stop when complete", async ({ page }) => {
  await page.emulateMedia({ reducedMotion: "no-preference" });
  await page.goto("/");
  await page.getByRole("button", { name: "Alternative assumptions", exact: true }).click();
  const figure = page.locator("#feature-assumptions-visual");
  await figure.scrollIntoViewIfNeeded();
  await expect.poll(async () => Number(await figure.getAttribute("data-trajectory-progress"))).toBeGreaterThan(0);
  const progress = await figure.locator("[data-time-window]").evaluateAll(windows =>
    windows.map(window => Number(window.getAttribute("width")) / Number(window.getAttribute("data-reveal-width")))
  );
  expect(progress[0]).toBeCloseTo(progress[1], 5);
  await expect(figure).toHaveAttribute("data-motion-state", "complete", { timeout: 7000 });
  await expect(figure).toHaveAttribute("data-trajectory-progress", "1.000");
  await expect(figure.getByRole("button")).toHaveCount(0);
});

test("short domain highlights travel over a steady network and then disappear", async ({ page }) => {
  await page.emulateMedia({ reducedMotion: "no-preference" });
  await page.goto("/");
  const figure = page.locator("#feature-domains-visual");
  await figure.scrollIntoViewIfNeeded();
  const diagram = figure.locator("svg:visible");
  const traces = diagram.locator(".flow-trace");
  await expect(traces).toHaveCount(5);
  await expect(diagram.locator("[data-relationship]")).toHaveCount(9);
  const baseOpacity = await diagram.locator("[data-relationship]").first().evaluate(path => getComputedStyle(path).opacity);
  await expect(figure).toHaveAttribute("data-motion-state", "playing");
  await expect.poll(async () => traces.first().evaluate(path => {
    const style = getComputedStyle(path);
    const offset = parseFloat(style.strokeDashoffset);
    return Number(style.opacity) > 0.2 && offset < -0.04 && offset > -0.9;
  }), { intervals: [100] }).toBe(true);
  await expect(diagram.locator("[data-relationship]").first()).toHaveCSS("opacity", baseOpacity);
  await expect(figure).toHaveAttribute("data-motion-state", "complete", { timeout: 7000 });
  for (const trace of await traces.all()) await expect(trace).toHaveCSS("opacity", "0");
  await expect(diagram.locator("[data-relationship]").first()).toHaveCSS("opacity", baseOpacity);
  await expect(figure.getByRole("button")).toHaveCount(0);

  await page.emulateMedia({ reducedMotion: "reduce" });
  await page.reload();
  await figure.scrollIntoViewIfNeeded();
  await expect(figure).toHaveAttribute("data-motion-state", "complete");
  for (const trace of await traces.all()) await expect(trace).toHaveCSS("opacity", "0");
  await expect(diagram.locator("[data-relationship]").first()).toHaveCSS("opacity", baseOpacity);
});

test("all model feature explanations remain available without JavaScript", async ({ browser, baseURL }) => {
  const context = await browser.newContext({ javaScriptEnabled: false, baseURL });
  try {
    const page = await context.newPage();
    await page.goto("/");
    const exhibit = page.locator(".sp-feature-exhibit");
    await expect(exhibit.locator(".sp-feature-exhibit__body:visible")).toHaveCount(4);
    await expect(exhibit.locator(".sp-feature-exhibit__visual:visible")).toHaveCount(4);
    await expect(exhibit.getByRole("link")).toHaveCount(4);
    const domains = page.locator("#feature-domains-visual svg:visible");
    await expect(domains).toHaveAttribute("role", "img");
    await expect(domains.locator("[data-domain]")).toHaveCount(6);
    await expect(domains.locator(".policy")).toHaveText("Policies");
    for (const path of await domains.locator("[data-relationship]").all()) {
      await expect(path).toBeVisible();
      await expect(path).toHaveCSS("opacity", "1");
    }
    for (const trace of await domains.locator(".flow-trace").all()) {
      await expect(trace).toHaveCSS("opacity", "0");
    }
  } finally {
    await context.close();
  }
});
