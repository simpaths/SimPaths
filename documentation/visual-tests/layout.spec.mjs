import { expect, test } from "@playwright/test";
import "./annual-cycle.checks.mjs";
import "./home-features.checks.mjs";


test("TOC label keeps the navigation font when Inter cannot load", async ({ page }, testInfo) => {
  test.skip(testInfo.project.name !== "desktop", "The secondary TOC is hidden on mobile.");
  await page.route("**/assets/fonts/Inter.woff2", route => route.abort());
  const client = await page.context().newCDPSession(page);
  await client.send("DOM.enable");
  await client.send("CSS.enable");

  // Inspect the font actually painting the generated label, not only its CSS.
  async function renderedFonts(selector, pseudoType) {
    const { root } = await client.send("DOM.getDocument");
    const result = await client.send("DOM.querySelector", { nodeId: root.nodeId, selector });
    let nodeId = result.nodeId;
    if (pseudoType) {
      const { node } = await client.send("DOM.describeNode", { nodeId, depth: 1 });
      nodeId = node.pseudoElements.find(element => element.pseudoType === pseudoType).nodeId;
    }
    const { fonts } = await client.send("CSS.getPlatformFontsForNode", { nodeId });
    return [...new Set(fonts.filter(font => font.glyphCount > 0).map(font => font.familyName))].sort();
  }

  async function expectConsistentFallback() {
    await expect(page.locator(".md-sidebar--secondary .md-nav__title")).toBeVisible();
    await page.evaluate(() => document.fonts.ready);
    expect(await page.evaluate(() => document.fonts.check("13.4px Inter"))).toBe(false);
    const linkSelector = ".md-sidebar--secondary .md-nav__list > .md-nav__item > .md-nav__link";
    await expect(page.locator(linkSelector).first()).toHaveCSS("font-family", /sans-serif/);
    const linkFonts = await renderedFonts(linkSelector);
    expect(linkFonts.length).toBeGreaterThan(0);
    expect(await renderedFonts(".md-sidebar--secondary .md-nav__title", "after")).toEqual(linkFonts);
  }

  await page.goto("/user-guide/uncertainty-analysis/");
  await expectConsistentFallback();
  await page.locator(".md-sidebar--primary").getByRole("link", { name: "Multiple Runs", exact: true }).click();
  await page.waitForURL("**/user-guide/multiple-runs/");
  await expectConsistentFallback();
  await page.reload();
  await expectConsistentFallback();
});


test("validation uses consistent body typography and correctly nested instructions", async ({ page }) => {
  await page.goto("/validation/");
  const article = page.locator(".md-content__inner");
  const sectionTitles = [
    "Scope of the checks",
    "Obtaining the validation scripts",
    "Running the validation scripts",
    "Validating regression estimates",
    "Validating the simulated output"
  ];
  await expect(article.locator("h2, h3")).toHaveText(sectionTitles.map(title => new RegExp(`^${title}(?:¶)?$`)));
  await expect(page.locator(".md-sidebar--secondary")).toBeHidden();
  expect(await article.locator("h2, h3").evaluateAll(elements => elements.map(element => element.id))).toEqual([
    "1-introduction",
    "2-obtaining-the-validation-scripts",
    "3-running-the-validation-scripts",
    "31-validating-regression-estimates",
    "32-validating-the-simulated-output"
  ]);
  await expect(article.locator(".page-intro, em")).toHaveCount(0);
  await expect(article.locator(".validation-scope strong, .validation-downloads strong")).toHaveCount(5);
  await page.evaluate(() => document.fonts.ready);
  const typography = await article.locator("p, li, code").filter({hasNot: page.locator(".sp-version")}).evaluateAll(elements =>
    elements.filter(element => element.textContent.trim()).map(element => {
      const style = getComputedStyle(element);
      return [style.fontFamily, style.fontSize, style.fontWeight, style.color].join("|");
    })
  );
  expect(new Set(typography).size).toBe(1);
  const lists = article.locator(".validation-scope > ol, .validation-downloads > ol, .validation-run__grid > section > ol");
  await expect(lists).toHaveCount(4);
  for (const [index, count] of [2, 3, 4, 4].entries()) {
    await expect(lists.nth(index).locator(":scope > li")).toHaveCount(count);
  }
  await expect(lists.nth(1).locator(":scope > li > ul")).toHaveCount(2);
  await expect(article).not.toContainText("To be completed");
  await expect(article).not.toContainText("ablility");
  const headings = await article.locator("h1, h2, h3").evaluateAll(elements => Object.fromEntries(
    elements.map(element => [element.tagName, parseFloat(getComputedStyle(element).fontSize)])
  ));
  expect(headings.H1).toBeGreaterThan(headings.H2);
  expect(headings.H2).toBeGreaterThan(headings.H3);
});


test("inline code is readable and uses restrained syntax colours", async ({ page }) => {
  await page.goto("/developer-guide/repository-guide/");
  const method = page.locator("li > code").filter({ hasText: /^SimPathsModel\.buildSchedule\(\)$/ }).first();
  await expect(method).toHaveText("SimPathsModel.buildSchedule()");
  await expect(method.locator(".sp-code-type")).toHaveText("SimPathsModel");
  await expect(method.locator(".sp-code-function")).toHaveText("buildSchedule");
  const inline = await method.evaluate(element => ({
    size: parseFloat(getComputedStyle(element).fontSize),
    surroundingSize: parseFloat(getComputedStyle(element.parentElement).fontSize),
    family: getComputedStyle(element).fontFamily,
    surroundingFamily: getComputedStyle(element.parentElement).fontFamily,
    weight: Number(getComputedStyle(element).fontWeight),
    background: getComputedStyle(element).backgroundColor
  }));
  expect(inline.size / inline.surroundingSize).toBeCloseTo(1, 2);
  expect(inline.family).toBe(inline.surroundingFamily);
  expect(inline.weight).toBeLessThanOrEqual(500);
  expect(inline.background).toBe("rgba(0, 0, 0, 0)");

  for (const scheme of ["default", "slate"]) {
    await page.locator("body").evaluate((body, value) => body.setAttribute("data-md-color-scheme", value), scheme);
    const colours = await method.evaluate(element => [element, ...element.querySelectorAll("span")].map(
      node => getComputedStyle(node).color
    ));
    expect(new Set(colours).size).toBe(3);
  }
  await page.locator("body").evaluate(body => body.setAttribute("data-md-color-scheme", "default"));

  const java = page.locator(".language-java").filter({ hasText: "getProbabilities" });
  await expect(java.locator(".nc").filter({ hasText: /^ManagerRegressions$/ })).toHaveCount(1);
  await expect(java.locator(".nf").filter({ hasText: /^getProbabilities$/ })).toHaveCount(1);
  await expect(java.locator("code")).toHaveText(/ManagerRegressions\.getProbabilities\(this, RegressionName\.HealthH1\);/);
  await expect(java.locator(".md-clipboard, .md-code__button").first()).toBeVisible();

  await page.goto("/user-guide/single-runs/");
  const option = page.locator("p > code").filter({ hasText: /^--rewrite-policy-schedule$/ }).first();
  await expect(option.locator("span")).toHaveCount(0);
  await expect(option).toHaveCSS("color", "rgb(36, 42, 49)");
});

const routes = [
  ["home", "/"],
  ["model", "/overview/"],
  ["documentation", "/documentation/"],
  ["roadmap", "/overview/roadmap/"],
  ["research", "/research/"],
  ["funding", "/funding/"],
  ["single-runs", "/user-guide/single-runs/"],
  ["uncertainty-analysis", "/user-guide/uncertainty-analysis/"],
  ["repository-guide", "/developer-guide/repository-guide/"],
  ["developer-guide", "/developer-guide/"],
  ["new-variable", "/developer-guide/how-to/new-variable/"],
  ["querying-database", "/jasmine-reference/querying-database/"],
  ["saving-outputs", "/jasmine-reference/saving-outputs/"],
  ["matching-library", "/jasmine-reference/matching-library/"],
  ["regression-library", "/jasmine-reference/regression-library/"],
  ["module-ageing", "/overview/modules/ageing/"],
  ["module-education", "/overview/modules/education/"],
  ["module-health", "/overview/modules/health/"],
  ["module-family-composition", "/overview/modules/family-composition/"],
  ["module-social-care", "/overview/modules/social-care/"],
  ["module-investment-income", "/overview/modules/investment-income/"],
  ["module-labour-income", "/overview/modules/labour-income/"],
  ["module-disposable-income", "/overview/modules/disposable-income/"],
  ["module-consumption", "/overview/modules/consumption/"],
  ["module-wealth", "/overview/modules/wealth/"],
  ["module-mental-health", "/overview/modules/mental-health/"],
  ["module-statistical-display", "/overview/modules/statistical-display/"]
];

for (const [name, path] of routes) {
  test(`${name} keeps its layout at the current viewport`, async ({ page }, testInfo) => {
    await page.goto(path, { waitUntil: "domcontentloaded" });
    await page.evaluate(() => document.fonts.ready);

    await expect(page.locator("main")).toBeVisible();
    await expect(page.locator("h1").first()).toBeVisible();

    const titlePresentation = await page.locator("h1").first().evaluate((element) => ({
      borderBottomWidth: getComputedStyle(element).borderBottomWidth,
      markerContent: getComputedStyle(element, "::after").content
    }));
    expect(titlePresentation).toEqual({
      borderBottomWidth: "0px",
      markerContent: "none"
    });

    const layout = await page.evaluate(() => ({
      horizontalOverflow: document.documentElement.scrollWidth - window.innerWidth,
      dimensions: {
        innerWidth: window.innerWidth,
        documentClientWidth: document.documentElement.clientWidth,
        documentScrollWidth: document.documentElement.scrollWidth,
        bodyClientWidth: document.body.clientWidth,
        bodyScrollWidth: document.body.scrollWidth,
        bodyRect: Math.round(document.body.getBoundingClientRect().width)
      },
      overflowingElements: [...document.querySelectorAll("body *")]
        .map((element) => {
          const rect = element.getBoundingClientRect();
          return {
            tag: element.tagName.toLowerCase(),
            classes: element.className?.toString().slice(0, 120),
            left: Math.round(rect.left),
            right: Math.round(rect.right),
            width: Math.round(rect.width)
          };
        })
        .filter(({ left, right }) => left < -1 || right > window.innerWidth + 1)
        .slice(0, 12),
      loadedStyles: [...document.styleSheets]
        .map((sheet) => sheet.href)
        .filter((href) => href && href.includes("/assets/css/"))
        .map((href) => new URL(href).pathname.split("/").pop())
    }));

    expect(
      layout.horizontalOverflow,
      `Dimensions: ${JSON.stringify(layout.dimensions)}; overflowing elements: ${JSON.stringify(layout.overflowingElements)}`
    ).toBeLessThanOrEqual(8);
    expect(layout.loadedStyles).toEqual([
      "01-foundation.css",
      "02-shell-navigation.css",
      "03-content.css",
      "04-landing-components.css",
      "05-site-chrome.css",
      "06-page-sections.css",
      "07-roadmap.css",
      "08-home.css",
      "09-model-explorer.css",
      "10-developer-guide.css"
    ]);

    if (name === "home") {
      await expect(page.getByRole("link", { name: "All research" })).toBeVisible();
    }

    await page.screenshot({
      path: testInfo.outputPath(`${name}.png`),
      fullPage: true,
      animations: "disabled"
    });
  });
}

test("audited guides expose the checked specifications and usable examples", async ({ page }) => {
  for (const [route, title] of [
    ["/documentation/", "Documentation"],
    ["/research/", "Research"],
    ["/funding/", "Funding"]
  ]) {
    await page.goto(route);
    await expect(page).toHaveTitle(new RegExp(title + ".*SimPaths"));
    await expect(page.locator("h1")).toHaveCount(1);
  }

  await page.goto("/overview/modules/health/");
  await expect(page.locator("article")).toContainText("generalised ordered logit");
  await expect(page.locator("article")).toContainText("Self-rated health is projected on a five-point scale");
  await expect(page.locator("article")).toContainText("continuous SF-12 physical and mental component scores");

  await page.goto("/overview/modules/education/");
  await expect(page.locator("article")).toContainText("generalised ordered logit model (E2)");

  await page.goto("/user-guide/single-runs/");
  await expect(page.locator("article")).toContainText("They cannot be used together");
  await expect(page.locator("article pre")).not.toHaveCount(0);

  await page.goto("/user-guide/uncertainty-analysis/");
  await expect(page.locator("article")).toContainText("SimPathsMultiRun sets it to true before reading configuration");
  await expect(page.locator("article pre").filter({ hasText: "--bootstrap false" })).toBeVisible();
  await expect(page.locator("article pre").filter({ hasText: "bootstrapAll: false" })).toBeVisible();
  await expect(page.locator("article")).toContainText("The command-line option overrides the YAML value");

  await page.goto("/jasmine-reference/querying-database/");
  await expect(page.locator("article table tbody tr")).toHaveCount(3);
  await expect(page.locator("article")).not.toContainText("erDiagram");

  await page.goto("/overview/how-to-cite/");
  await expect(page.locator("article a[href*='research']")).toHaveCount(1);
  await expect(page.locator("article")).not.toContainText("CeMPA WP");

  await page.goto("/overview/");
  await expect(page.locator('.model-overview__components a[href*="/modules/"]')).toHaveCount(12);
  await expect(page.locator('article a[href$="/modules/statistical-display/"]')).toHaveCount(1);
  await expect(page.locator('a[href*="overview/simulated-modules/"]')).toHaveCount(0);
});

test("interior pages keep a contained reading measure and consistent alignment", async ({ page }) => {
  const paths = ["/overview/", "/documentation/", "/getting-started/",
    "/validation/", "/research/", "/funding/", "/overview/modules/health/"];
  for (const width of [1512, 1280, 1024, 768, 390]) {
    await page.setViewportSize({ width, height: 900 });
    const measurements = [];
    for (const path of paths) {
      await page.goto(path, { waitUntil: "domcontentloaded" });
      await page.evaluate(() => document.fonts.ready);
      const measurement = await page.evaluate(() => {
        const title = document.querySelector("h1").getBoundingClientRect();
        // Validation has a full-width masthead above its reading area.
        const article = (document.querySelector(".validation-scope") || document.querySelector(".md-content__inner")).getBoundingClientRect();
        const frame = document.querySelector(".md-main__inner").getBoundingClientRect();
        return { titleX: title.x, articleX: article.x, articleRight: article.right, width: article.width,
          frameX: frame.x, noSectionNav: document.documentElement.classList.contains("sp-no-section-nav"),
          readingMeasure: parseFloat(getComputedStyle(document.documentElement).getPropertyValue("--sp-reading-measure")) * parseFloat(getComputedStyle(document.documentElement).fontSize),
          overflow: document.documentElement.scrollWidth - innerWidth };
      });
      expect(Math.abs(measurement.titleX - measurement.articleX), path).toBeLessThanOrEqual(1);
      expect(measurement.overflow, path).toBeLessThanOrEqual(1);
      if (measurement.noSectionNav) {
        const expectedX = (width - measurement.width) / 2;
        expect(Math.abs(measurement.articleX - expectedX), path).toBeLessThanOrEqual(1);
      }
      measurements.push({ ...measurement, path });
    }
    for (const noSectionNav of [true, false]) {
      const starts = measurements.filter(item => item.noSectionNav === noSectionNav).map(item => item.titleX);
      expect(Math.max(...starts) - Math.min(...starts), `${width}px: content start`).toBeLessThanOrEqual(1);
    }
    if (width >= 960) {
      const byPath = Object.fromEntries(measurements.map(item => [item.path, item]));
      const prose = byPath["/overview/"];
      expect(prose.width).toBeLessThanOrEqual(prose.readingMeasure + 1);
      for (const path of ["/documentation/", "/getting-started/"]) {
        expect(Math.abs(byPath[path].width - prose.width), path).toBeLessThanOrEqual(1);
      }
      for (const path of ["/research/", "/funding/"]) {
        expect(Math.abs(byPath[path].width - byPath["/validation/"].width), path).toBeLessThanOrEqual(1);
      }
    }
  }
});

test("model overview uses a contents sidebar beside the established reading measure", async ({ page }) => {
  await page.setViewportSize({ width: 1512, height: 900 });
  await page.goto("/overview/", { waitUntil: "domcontentloaded" });

  await expect(page.locator(".md-sidebar--secondary")).toBeVisible();

  const overviewMeasure = await page.locator(".model-overview").evaluate((element) => {
    return {
      width: element.getBoundingClientRect().width,
      overflow: document.documentElement.scrollWidth - window.innerWidth
    };
  });

  await page.goto("/overview/modules/health/", { waitUntil: "domcontentloaded" });
  const standardMeasure = await page.locator(".md-content__inner").evaluate((element) =>
    element.getBoundingClientRect().width
  );

  expect(Math.abs(overviewMeasure.width - standardMeasure)).toBeLessThanOrEqual(1);
  expect(overviewMeasure.overflow).toBeLessThanOrEqual(8);
});

test("validation uses its standalone width for parallel checks and stacks them on smaller screens", async ({ page }) => {
  await page.setViewportSize({ width: 1512, height: 900 });
  await page.goto("/validation/", { waitUntil: "domcontentloaded" });

  await expect(page.locator("body")).toHaveClass(/sp-page-validation/);
  await expect(page.locator(".md-sidebar--secondary")).toBeHidden();

  const desktop = await page.evaluate(() => ({
    primaryDisplay: getComputedStyle(document.querySelector(".md-sidebar--primary")).display,
    frameWidth: document.querySelector(".validation-sheet").getBoundingClientRect().width,
    contentX: document.querySelector(".validation-scope").getBoundingClientRect().x,
    contentWidth: document.querySelector(".validation-scope").getBoundingClientRect().width,
    mastheadX: document.querySelector(".validation-masthead__inner").getBoundingClientRect().x,
    introWidth: document.querySelector(".validation-masthead__intro").getBoundingClientRect().width,
    overlap: document.querySelector(".validation-masthead").getBoundingClientRect().bottom - document.querySelector(".validation-sheet").getBoundingClientRect().top,
    readingMeasure: parseFloat(getComputedStyle(document.documentElement).getPropertyValue("--sp-reading-measure")) * parseFloat(getComputedStyle(document.documentElement).fontSize),
    pageMeasure: parseFloat(getComputedStyle(document.documentElement).getPropertyValue("--sp-wide-measure")) * parseFloat(getComputedStyle(document.documentElement).fontSize)
  }));

  expect(desktop.primaryDisplay).toBe("none");
  expect(desktop.frameWidth).toBeGreaterThan(desktop.contentWidth);
  expect(Math.abs(desktop.mastheadX - desktop.contentX)).toBeLessThanOrEqual(1);
  expect(Math.abs(desktop.overlap)).toBeLessThanOrEqual(1);
  expect(Math.abs(desktop.contentX - (1512 - desktop.contentWidth) / 2)).toBeLessThanOrEqual(1);
  expect(desktop.contentWidth).toBeGreaterThan(desktop.readingMeasure);
  expect(desktop.contentWidth).toBeLessThanOrEqual(desktop.pageMeasure + 1);
  expect(Math.abs(desktop.introWidth - desktop.contentWidth)).toBeLessThanOrEqual(1);

  for (const width of [1512, 1280, 1100, 1024, 768, 390]) {
    await page.setViewportSize({ width, height: 900 });
    const layout = await page.evaluate(() => ({
      columns: [...document.querySelectorAll(".validation-scope > ol, .validation-downloads > ol, .validation-run__grid")]
        .map(element => getComputedStyle(element).gridTemplateColumns.split(" ").length),
      workflowWidths: [...document.querySelectorAll(".validation-run__grid > section")]
        .map(element => element.getBoundingClientRect().width),
      overflow: document.documentElement.scrollWidth - innerWidth
    }));
    expect(layout.columns, `${width}px`).toEqual(width >= 1280 ? [2, 3, 2] : [1, 1, 1]);
    expect(Math.max(...layout.workflowWidths)).toBeLessThanOrEqual(desktop.readingMeasure + 1);
    expect(layout.overflow).toBeLessThanOrEqual(1);
  }

  await page.setViewportSize({ width: 390, height: 844 });
  const mobilePrimaryVisibility = await page
    .locator(".md-sidebar--primary")
    .evaluate((element) => getComputedStyle(element).visibility);
  expect(mobilePrimaryVisibility).toBe("visible");

  const sectionLinks = page.getByRole("navigation", { name: "Validation sections" }).getByRole("link");
  await expect(sectionLinks).toHaveCount(3);
  for (const link of await sectionLinks.all()) {
    const destination = new URL(await link.getAttribute("href"), page.url());
    await link.click();
    await expect(page).toHaveURL(destination.href);
    const heading = page.locator(`[id="${destination.hash.slice(1)}"]`);
    await expect(heading).toBeInViewport();
    const headingTop = await heading.evaluate(element => element.getBoundingClientRect().top);
    const headerBottom = await page.locator(".md-header").evaluate(element => element.getBoundingClientRect().bottom);
    expect(headingTop).toBeGreaterThanOrEqual(headerBottom);
  }
});

test("roadmap contains public priorities rather than editorial notes", async ({ page }) => {
  await page.goto("/overview/roadmap/", { waitUntil: "domcontentloaded" });

  await expect(page.getByRole("heading", { name: "Working on now", exact: true })).toBeVisible();
  await expect(page.getByRole("heading", { name: "Planned work", exact: true })).toBeVisible();
  await expect(page.getByRole("heading", { name: "Capabilities in the pipeline", exact: true })).toBeVisible();
  await expect(page.getByRole("heading", { name: "Model foundations", exact: true })).toHaveCount(0);
  await expect(
    page.locator(".roadmap-stage--now").getByRole("heading", {
      name: "Wealth across the life course",
      exact: true
    })
  ).toBeVisible();
  await expect(page.locator(".roadmap-stage")).toHaveCount(3);
  await expect(page.locator(".roadmap-item")).toHaveCount(13);
  await expect(page.locator(".roadmap-impact")).toHaveCount(0);
  await expect(page.locator(".roadmap-page > ol")).toHaveCount(0);
  await expect(page.locator('.roadmap-meta a[href*="/issues/"]')).toHaveCount(25);

  const content = await page.locator(".roadmap-page").innerText();
  for (const editorialNote of [
    "Public issue state",
    "Proposed update cycle",
    "reconfirmed before publication",
    "How this roadmap is maintained",
    "internal development project",
    "Recent progress"
  ]) {
    expect(content).not.toContain(editorialNote);
  }

  for (const completedIssue of [404, 428, 432, 436]) {
    await expect(page.locator(`a[href$="/issues/${completedIssue}"]`)).toHaveCount(0);
  }

  const presentation = await page.evaluate(() => ({
    headingRules: [...document.querySelectorAll(".roadmap-horizon h2, .roadmap-item h3")].map(
      (heading) => getComputedStyle(heading).borderTopWidth
    ),
    sectionHeadingMaxWidths: [...document.querySelectorAll(".roadmap-stage__heading")].map(
      (heading) => getComputedStyle(heading).maxWidth
    ),
    sectionSummaryMaxWidths: [...document.querySelectorAll(".roadmap-stage__heading > p")].map(
      (paragraph) => getComputedStyle(paragraph).maxWidth
    ),
    itemAlignment: [...document.querySelectorAll(".roadmap-item > p:not(.roadmap-meta)")].map(
      (paragraph) => getComputedStyle(paragraph).textAlign
    ),
    overflow: document.documentElement.scrollWidth - window.innerWidth
  }));

  expect(presentation.headingRules.every((width) => width === "0px")).toBe(true);
  expect(presentation.sectionHeadingMaxWidths.every((width) => width === "none")).toBe(true);
  expect(presentation.sectionSummaryMaxWidths.every((width) => width === "none")).toBe(true);
  expect(presentation.itemAlignment.every((alignment) => alignment === "left")).toBe(true);
  expect(presentation.overflow).toBeLessThanOrEqual(8);
});

test("site state exposes explicit styling hooks", async ({ page }) => {
  await page.setViewportSize({ width: 1512, height: 900 });
  await page.emulateMedia({ reducedMotion: "reduce" });
  await page.goto("/documentation/", { waitUntil: "domcontentloaded" });

  await expect(page.locator("body")).toHaveClass(/sp-page-docs-index/);
  await expect(page.locator("body")).toHaveClass(/sp-tab-documentation/);
  await expect(page.locator(".sp-nav-container-active")).not.toHaveCount(0);

  const searchTrigger = page.locator('.md-search__form > button[data-sp-toggle="search"]');
  const closedSearch = await page.locator(".md-search").boundingBox();
  expect(closedSearch.width).toBeGreaterThanOrEqual(190);
  expect(closedSearch.width).toBeLessThanOrEqual(210);

  await searchTrigger.click();
  await expect(page.locator("body")).toHaveClass(/sp-search-open/);
  await expect(page.locator(".md-search__input")).toHaveAttribute("placeholder", "Search SimPaths");
  await expect.poll(async () => (await page.locator(".md-search").boundingBox()).width).toBeGreaterThan(740);

  const openSearch = await page.evaluate(() => {
    const rect = (selector) => document.querySelector(selector).getBoundingClientRect();
    const search = rect(".md-search");
    const inner = rect(".md-search__inner");
    const output = rect(".md-search__output");
    const form = rect(".md-search__form");
    const arrow = rect('.md-search__form > button[data-sp-toggle="search"] svg:last-child');
    const title = getComputedStyle(document.querySelector(".md-header__title"));
    const overlay = getComputedStyle(document.querySelector(".md-search__overlay"));
    return {
      searchWidth: search.width,
      innerWidth: inner.width,
      rightEdgeDifference: Math.abs(search.right - output.right),
      arrowVerticalOffset: Math.abs((form.top + form.bottom - arrow.top - arrow.bottom) / 2),
      titleOpacity: title.opacity,
      searchTransition: getComputedStyle(document.querySelector('.md-search')).transitionDuration,
      inputDelay: getComputedStyle(document.querySelector('.md-search__input')).transitionDelay,
      overlayBackground: overlay.backgroundColor
    };
  });

  expect(openSearch.searchWidth).toBeGreaterThan(740);
  expect(openSearch.searchWidth).toBeLessThanOrEqual(760);
  expect(Math.abs(openSearch.searchWidth - openSearch.innerWidth)).toBeLessThanOrEqual(1);
  expect(openSearch.rightEdgeDifference).toBeLessThanOrEqual(1);
  expect(openSearch.arrowVerticalOffset).toBeLessThanOrEqual(1);
  expect(openSearch.titleOpacity).toBe("1");
  expect(openSearch.searchTransition).toBe("0s");
  expect(openSearch.inputDelay).toBe("0s");
  expect(openSearch.overlayBackground).toBe("rgba(0, 0, 0, 0)");

  const searchInput = page.locator(".md-search__input");
  await searchInput.fill("regression");
  await expect(searchInput).toHaveValue("regression");
  await searchInput.fill("");

  await searchTrigger.click();
  await expect(page.locator("body")).not.toHaveClass(/sp-search-open/);
  await expect.poll(async () => (await page.locator(".md-search").boundingBox()).width).toBeLessThanOrEqual(210);
  const restoredSearch = await page.locator(".md-search").boundingBox();
  expect(Math.abs(restoredSearch.width - closedSearch.width)).toBeLessThanOrEqual(1);

  await page.goto("/funding/", { waitUntil: "domcontentloaded" });
  await expect(page.locator("body")).toHaveClass(/sp-page-funding/);

  await page.goto("/overview/modules/ageing/", { waitUntil: "domcontentloaded" });
  await expect(page.locator("body")).toHaveClass(/sp-tab-model/);
  await expect(page.locator(".sp-modules-branch")).not.toHaveCount(0);
});

test("search has a subtle resting field and retains clear keyboard focus", async ({ page }, testInfo) => {
  test.skip(testInfo.project.name !== "desktop");
  await page.setViewportSize({ width: 1440, height: 900 });
  await page.emulateMedia({ reducedMotion: "reduce" });
  await page.goto("/documentation/", { waitUntil: "domcontentloaded" });
  const appearance = () => page.evaluate(() => {
    const header = document.querySelector(".md-header");
    const form = document.querySelector(".md-search__form");
    const style = getComputedStyle(form);
    return {
      background: style.backgroundColor, border: style.borderColor, shadow: style.boxShadow,
      radius: parseFloat(style.borderRadius),
      height: form.getBoundingClientRect().height,
      headerBackground: getComputedStyle(header).backgroundImage,
      headerWash: getComputedStyle(header, "::before").content,
      inputDecoration: getComputedStyle(form, "::after").content
    };
  });
  const closed = await appearance();
  expect(closed.background).not.toBe("rgba(0, 0, 0, 0)");
  expect(closed.border).toBe("rgba(37, 54, 47, 0.14)");
  expect(closed.shadow).toBe("none");
  expect(closed.radius).toBeGreaterThanOrEqual(closed.height / 2);
  expect(closed.headerWash).toBe("none");
  expect(closed.inputDecoration).toBe("none");
  await page.locator(".md-search").hover();
  expect((await appearance()).background).toBe(closed.background);
  // Keyboard focus must have the same visible emphasis as opening with the mouse.
  await page.keyboard.press("/");
  await expect(page.locator(".md-search__input")).toBeFocused();
  await expect(page.locator("body")).toHaveClass(/sp-search-open/);
  const open = await appearance();
  expect(open.background).toBe("rgb(255, 255, 255)");
  expect(open.border).toBe("rgba(37, 54, 47, 0.16)");
  expect(open.shadow).toContain("rgba(25, 45, 35, 0.07)");
  expect(open.radius).toBeGreaterThanOrEqual(open.height / 2);
  expect(open.height).toBe(closed.height);
  expect(open.headerBackground).toBe(closed.headerBackground);
  expect(open.headerWash).toBe("none");
  expect(open.inputDecoration).toBe("none");
  await page.keyboard.press("Escape");
  await expect(page.locator("body")).not.toHaveClass(/sp-search-open/);
});

test("search results form one aligned opaque panel at desktop breakpoints", async ({ page }, testInfo) => {
  test.skip(testInfo.project.name !== "desktop");
  for (const width of [1000, 1440]) {
    await page.setViewportSize({ width, height: 720 });
    await page.goto("/", { waitUntil: "domcontentloaded" });
    await page.locator('.md-search__form > button[data-sp-toggle="search"]').click();
    const input = page.locator(".md-search__input");
    for (const query of ["", "naming", "noresultsxyz987"]) {
      await input.press("ControlOrMeta+A");
      await input.press("Backspace");
      if (query) await input.pressSequentially(query);
      await expect(page.locator(".md-search__output")).toBeVisible();
      if (query === "naming") await expect(page.locator(".md-search-result__link").first()).toBeVisible();
      if (query === "noresultsxyz987") await expect(page.locator(".md-search-result__meta")).toContainText("No matching");
      for (const scheme of ["default", "slate"]) {
        await page.locator("body").evaluate((body, value) => body.setAttribute("data-md-color-scheme", value), scheme);
        const geometry = await page.evaluate(() => {
          const form = document.querySelector(".md-search__form").getBoundingClientRect();
          const output = document.querySelector(".md-search__output");
          const scroll = document.querySelector(".md-search__scrollwrap");
          const input = getComputedStyle(document.querySelector(".md-search__input"));
          const suggest = getComputedStyle(document.querySelector(".md-search__suggest"));
          const panel = output.getBoundingClientRect(), inner = scroll.getBoundingClientRect();
          return {
            edgeError: Math.max(Math.abs(form.left - panel.left), Math.abs(form.right - panel.right)),
            innerError: Math.max(Math.abs(inner.left - panel.left - 1), Math.abs(panel.right - inner.right - 1)),
            clippedHeight: inner.height - (panel.height - 2),
            bottom: panel.bottom, viewport: innerHeight,
            background: getComputedStyle(output).backgroundColor,
            innerBackground: getComputedStyle(scroll).backgroundColor,
            outerShadow: getComputedStyle(output).boxShadow,
            innerShadow: getComputedStyle(scroll).boxShadow,
            suggestionMatches: input.padding === suggest.padding && input.fontSize === suggest.fontSize && input.letterSpacing === suggest.letterSpacing
          };
        });
        expect(geometry.edgeError).toBeLessThanOrEqual(1);
        expect(geometry.innerError).toBeLessThanOrEqual(1);
        expect(geometry.clippedHeight).toBeLessThanOrEqual(1);
        expect(geometry.bottom).toBeLessThan(geometry.viewport);
        expect(geometry.background).not.toBe("rgba(0, 0, 0, 0)");
        expect(geometry.innerBackground).toBe("rgba(0, 0, 0, 0)");
        expect(geometry.outerShadow).not.toBe("none");
        expect(geometry.innerShadow).toBe("none");
        expect(geometry.suggestionMatches).toBe(true);
      }
    }
    await input.press("Escape");
    await expect(page.locator(".md-search__output")).not.toBeVisible();
  }
});

test("setup guides keep content readable and notes responsive", async ({ page }, testInfo) => {
  for (const name of ["environment-setup", "first-simulation"]) {
    await page.setViewportSize({ width: testInfo.project.name === "desktop" ? 1280 : 390, height: 900 });
    await page.goto(`/getting-started/${name}/`);
    const guide = page.locator(".setup-guide");
    await expect(guide.locator("h1")).toHaveCount(1);
    await expect(guide.locator(".setup-guide__context")).toHaveCount(0);
    await expect(guide.locator(".setup-guide__intro")).not.toContainText("Documentation / Getting Started");
    await expect(guide.locator("table").first()).toBeVisible();
    await expect(guide).not.toContainText("IN PROGRESS");
    await expect(guide).not.toContainText("3.9.16");
    const layout = await guide.locator(".setup-guide__note").evaluateAll(nodes => nodes.map(note => {
      const command = note.closest("section").querySelector(".highlight").getBoundingClientRect();
      const column = note.closest(".setup-guide").getBoundingClientRect();
      return { stacked: note.getBoundingClientRect().top >= command.bottom,
        fullWidth: Math.abs(command.width - column.width) < 1,
        noteSize: parseFloat(getComputedStyle(note).fontSize),
        bodySize: parseFloat(getComputedStyle(note.closest("section")).fontSize) };
    }));
    expect(layout.length).toBeGreaterThan(0);
    expect(layout.every(row => row.fullWidth && row.stacked)).toBe(true);
    expect(layout.every(row => row.noteSize >= 13 && row.noteSize < row.bodySize)).toBe(true);
    const inlineStyles = await guide.locator(":not(pre) > code").evaluateAll(nodes => nodes.map(node => {
      const css = getComputedStyle(node), parent = getComputedStyle(node.parentElement);
      return css.fontFamily === parent.fontFamily && css.fontSize === parent.fontSize &&
        css.letterSpacing === "normal" && css.wordSpacing === "0px";
    }));
    expect(inlineStyles.length).toBeGreaterThan(0);
    expect(inlineStyles.every(Boolean)).toBe(true);
    await expect(guide.locator(".highlight code").first()).toHaveCSS("font-family", /monospace/);
    const problems = await guide.locator("code, table, .setup-guide__note").evaluateAll(nodes => nodes.filter(node => {
      const bounds = node.getBoundingClientRect();
      return bounds.left < 0 || bounds.right > innerWidth + 1;
    }).map(node => node.textContent));
    expect(problems).toEqual([]);
    expect(await page.evaluate(() => document.documentElement.scrollWidth - innerWidth)).toBeLessThanOrEqual(1);
    await page.context().grantPermissions(["clipboard-read", "clipboard-write"]);
    const command = (await guide.locator(".highlight code").first().textContent()).trim();
    await guide.locator(".md-clipboard, .md-code__button").first().click();
    expect((await page.evaluate(() => navigator.clipboard.readText())).trim()).toBe(command);
    if (name === "environment-setup") {
      const requirements = guide.locator("table").first();
      await expect(requirements.locator("th")).toHaveText(["Component", "Version", "Sources"]);
      await expect(requirements.getByRole("link", { name: "Adoptium", exact: true })).toHaveAttribute("href", "https://adoptium.net/temurin/releases/?version=25");
      await expect(requirements.getByRole("link", { name: "Apache Maven", exact: true })).toHaveAttribute("href", "https://maven.apache.org/download.cgi");
      await expect(requirements.getByRole("link", { name: "Git", exact: true })).toHaveAttribute("href", "https://git-scm.com/install/");
      await expect(requirements).not.toContainText("—");
      await expect(requirements).toContainText("Not pinned");
      const note = guide.locator('aside[aria-label="Java version requirement"]');
      await expect(note).toBeVisible();
      const tableBox = await requirements.boundingBox();
      const guideBox = await guide.boundingBox();
      const commandBox = await guide.locator('.highlight').first().boundingBox();
      const noteBox = await note.boundingBox();
      expect(noteBox.y).toBeGreaterThanOrEqual(commandBox.y + commandBox.height);
      expect(Math.abs(noteBox.x - tableBox.x)).toBeLessThan(1);
      expect(Math.abs(tableBox.width - guideBox.width)).toBeLessThan(1);
      for (const id of ["1-local-requirements", "2-clone-the-repository", "3-build-the-executables", "4-check-the-required-input-layout", "5-understand-first-time-setup", "6-training-data-fallback", "7-policy-schedule-file", "8-common-setup-problems"])
        await expect(guide.locator(`[id="${id}"]`)).toHaveCount(1);
      await expect(guide.locator(".highlight").filter({ hasText: "mvn clean package" })).toHaveCount(1);
      await expect(guide.locator(".highlight").filter({ hasText: "java -jar" })).toHaveCount(0);
    } else {
      await expect(guide.locator(".highlight code")).toHaveText([
        "java -jar singlerun.jar -Setup -c UK -s 2021 -g false",
        "java -jar singlerun.jar -Run -g false"
      ]);
      await expect(guide).toContainText("DemographicStatistics.csv");
    }
  }
});

test("setup and run reference tables fit the phone without sideways scrolling", async ({ page }, testInfo) => {
  test.skip(testInfo.project.name !== "mobile");
  for (const path of ["/getting-started/first-simulation/", "/user-guide/single-runs/"]) {
    await page.goto(path);
    await page.evaluate(() => document.fonts.ready);
    const table = page.locator(".technical-table--prose");
    await expect(table).toBeVisible();
    expect(await table.evaluate(el => el.scrollWidth - el.clientWidth)).toBeLessThanOrEqual(1);
  }
});

test("contents marker follows headings without shifting the rail", async ({ page }, testInfo) => {
  test.skip(testInfo.project.name !== "desktop");
  await page.setViewportSize({ width: 1440, height: 900 });
  await page.goto("/getting-started/environment-setup/", { waitUntil: "domcontentloaded" });
  const nav = page.locator(".md-sidebar--secondary .sp-toc");
  const list = nav.locator(":scope > .md-nav__list");
  await page.emulateMedia({ reducedMotion: "reduce" });
  await expect(nav).toHaveClass(/sp-toc--ready/);
  await expect(nav.locator('[aria-current="location"]')).toHaveCount(1);
  const sizes = await nav.evaluate(element => ({
    title: parseFloat(getComputedStyle(element.querySelector('.md-nav__title'), '::after').fontSize),
    link: parseFloat(getComputedStyle(element.querySelector('a.md-nav__link')).fontSize),
    root: parseFloat(getComputedStyle(document.documentElement).fontSize)
  }));
  expect(sizes.title / sizes.root).toBeCloseTo(0.67);
  expect(sizes.link / sizes.root).toBeCloseTo(0.67);
  const initialTop = (await nav.boundingBox()).y;
  const links = nav.locator("a.md-nav__link");
  for (const index of [1, 2, 0]) {
    await links.nth(index).focus();
    await links.nth(index).press("Enter");
    await expect(links.nth(index)).toHaveAttribute("aria-current", "location");
    expect(await links.nth(index).evaluate(link => {
      const heading = document.getElementById(decodeURIComponent(link.hash.slice(1)));
      return heading.getBoundingClientRect().top - document.querySelector('.md-header').getBoundingClientRect().bottom;
    })).toBeGreaterThanOrEqual(0);
    await expect.poll(async () => list.evaluate(element => {
      const active = element.querySelector('[aria-current="location"]');
      return Math.abs(parseFloat(getComputedStyle(element).getPropertyValue("--sp-toc-offset")) -
        (active.getBoundingClientRect().top - element.getBoundingClientRect().top));
    })).toBeLessThan(1);
    expect(Math.abs((await nav.boundingBox()).y - initialTop)).toBeLessThan(1);
  }
  await expect(list).toHaveCSS("transition-duration", "0s");
  await page.emulateMedia({ reducedMotion: "no-preference" });
  await expect(list).toHaveCSS("transition-duration", "0.18s, 0.18s");
  await page.evaluate(() => window.scrollTo(0, document.documentElement.scrollHeight));
  await expect(links.last()).toHaveAttribute("aria-current", "location");

  // Exercise instant navigation rather than remounting a whole document.
  await page.locator('.md-tabs').getByRole("link", { name: "Funding", exact: true }).click();
  await expect(page).toHaveURL(/\/funding\//);
  await expect(page.locator(".sp-toc")).toHaveCount(0);
  await page.locator('.md-tabs').getByRole("link", { name: "Documentation", exact: true }).click();
  await expect(page).toHaveURL(/\/documentation\//);
  await expect(page.locator(".sp-toc")).toHaveCount(0);
  await page.locator('.md-sidebar--primary').getByRole("link", { name: "Environment Setup", exact: true }).click();
  await expect(page).toHaveURL(/\/getting-started\/environment-setup\//);
  await expect(page.locator(".sp-toc--ready")).toHaveCount(1);
  await expect(page.locator('.md-sidebar--secondary [aria-current="location"]')).toHaveCount(1);
});

test("long nested contents keep the current entry visible", async ({ page }, testInfo) => {
  test.skip(testInfo.project.name !== "desktop");
  await page.setViewportSize({ width: 1440, height: 650 });
  await page.goto("/jasmine-reference/regression-library/", { waitUntil: "domcontentloaded" });
  const nav = page.locator(".md-sidebar--secondary .sp-toc");
  await expect(nav).toHaveClass(/sp-toc--ready/);
  for (const id of ["23-generalised-ordered-logit-and-probit", "31-single-equation-models", "32-multiple-equation-models"]) {
    await page.locator(`.md-content__inner [id="${id}"]`).evaluate(element => {
      const clearance = parseFloat(getComputedStyle(element).scrollMarginTop);
      window.scrollTo(0, window.scrollY + element.getBoundingClientRect().top - clearance);
    });
    const active = nav.locator(`a[href$="#${id}"]`);
    await expect(active).toHaveAttribute("aria-current", "location");
    await expect.poll(() => active.evaluate(element => {
      const bounds = element.getBoundingClientRect();
      const container = element.closest(".md-sidebar__scrollwrap").getBoundingClientRect();
      return bounds.top >= container.top && bounds.bottom <= Math.min(container.bottom, innerHeight);
    })).toBe(true);
  }
  const nested = nav.locator(".md-nav .md-nav__link").first();
  const parent = nav.locator(":scope > .md-nav__list > li > a").first();
  expect((await nested.boundingBox()).x).toBeGreaterThan((await parent.boundingBox()).x);
});

test("mobile keeps native search and contents navigation", async ({ page }, testInfo) => {
  test.skip(testInfo.project.name !== "mobile");
  await page.goto("/getting-started/environment-setup/", { waitUntil: "domcontentloaded" });
  await expect(page.locator(".md-sidebar--secondary")).not.toBeVisible();
  await page.locator('.md-header__button[data-sp-toggle="search"]').click();
  await page.locator(".md-search__input").fill("regression");
  await page.locator(".md-search__input").press("ArrowRight");
  await expect(page.locator(".md-search-result__link").first()).toBeVisible();
  expect(await page.evaluate(() => document.documentElement.scrollWidth - innerWidth)).toBeLessThanOrEqual(1);
  await page.locator('.md-search__form > button[data-sp-toggle="search"]').click();
  await expect(page.locator("#__search")).not.toBeChecked();
  await page.locator('.md-header__button[data-sp-toggle="drawer"]').click();
  await page.locator('.md-sidebar--primary label.md-nav__link[for="__toc"]').click();
  const link = page.locator('.md-sidebar--primary .md-nav--secondary a[href$="#3-build-the-executables"]');
  await expect(link).toBeVisible();
  await link.click();
  await expect(page).toHaveURL(/#3-build-the-executables/);
});

test("mobile navigation is keyboard accessible on every top-level destination", async ({ page }) => {
  await page.setViewportSize({ width: 390, height: 844 });
  for (const route of ["/", "/overview/", "/documentation/", "/validation/", "/research/", "/funding/"]) {
    await page.goto(route);
    // The button's accessible name changes while the drawer is open.
    const opener = page.locator('.md-header__button[data-sp-toggle="drawer"]');
    await expect(opener).toBeVisible();
    await expect(opener).toHaveAccessibleName("Open site navigation");
    await opener.focus();
    await opener.press("Enter");
    await expect(opener).toHaveAttribute("aria-expanded", "true");
    const drawer = page.getByRole("dialog", { name: "Site navigation", exact: true });
    await expect(drawer).toBeVisible();
    await expect(drawer.getByRole("button", { name: "Close site navigation", exact: true })).toBeVisible();
    if (["/", "/validation/", "/research/", "/funding/"].includes(route)) {
      await expect(drawer.getByRole("link", { name: "Home", exact: true })).toBeVisible();
      await expect(drawer.getByRole("link", { name: "Documentation", exact: true })).toBeVisible();
    }
    await page.keyboard.press("Escape");
    await expect(opener).toBeFocused();
    await expect(opener).toHaveAttribute("aria-expanded", "false");
    await expect(opener).toHaveAccessibleName("Open site navigation");
  }
});

test("mobile Back controls return through the hierarchy and search returns focus", async ({ page }) => {
  await page.setViewportSize({ width: 390, height: 844 });
  await page.goto("/getting-started/first-simulation/");
  const menu = page.getByRole("button", { name: "Open site navigation", exact: true });
  await menu.focus();
  await menu.press("Enter");
  const drawer = page.getByRole("dialog", { name: "Site navigation", exact: true });
  for (const section of ["Getting Started", "Documentation"]) {
    const back = drawer.getByRole("button", { name: `Back from ${section}`, exact: true });
    await expect(back).toBeFocused();
    // Pointer activation also catches a root title painting over nested Back.
    await back.click();
  }
  await expect(drawer.getByRole("link", { name: "Research", exact: true })).toBeVisible();
  await drawer.getByRole("link", { name: "Research", exact: true }).click();
  await expect(page).toHaveURL(/\/research\/$/);
  await expect(page.locator("#__drawer")).not.toBeChecked();

  const search = page.locator('.md-header__button[data-sp-toggle="search"]');
  await search.focus();
  await search.press("Enter");
  const input = page.getByRole("textbox", { name: "Search", exact: true });
  await expect(input).toBeFocused();
  await input.pressSequentially("first simulation");
  await expect(page.locator(".md-search-result__link").first()).toHaveAttribute("href", /getting-started\/first-simulation/);
  await input.press("Escape");
  await expect(search).toBeFocused();
  await expect(search).toHaveAttribute("aria-expanded", "false");
});

test("sidebar filtering survives an in-page jump and resets on a new document", async ({ page }) => {
  await page.setViewportSize({ width: 1440, height: 900 });
  await page.goto("/getting-started/environment-setup/");
  const sidebar = page.locator(".md-sidebar--primary");
  const filter = sidebar.getByPlaceholder("Filter pages");
  await filter.fill("Regression Library");
  const result = sidebar.getByRole("link", { name: "Regression Library", exact: true });
  await expect(result).toBeVisible();
  await page.locator('.md-sidebar--secondary a[href$="#3-build-the-executables"]').click();
  await expect(page).toHaveURL(/#3-build-the-executables$/);
  await expect(filter).toHaveValue("Regression Library");
  await expect(result).toBeVisible();
  await result.click();
  await expect(page).toHaveURL(/\/jasmine-reference\/regression-library\/$/);
  await expect(sidebar.getByPlaceholder("Filter pages")).toHaveValue("");
  await expect(sidebar.getByRole("link", { name: "Environment Setup", exact: true })).toBeVisible();
});

test("getting-started pages separate the training run from research inputs", async ({ page }) => {
  for (const [label, first, ...next] of [
    ["Try SimPaths", "/getting-started/environment-setup/", "/getting-started/first-simulation/", "/user-guide/"],
    ["Use SimPaths for research", "/getting-started/data/", "/getting-started/data/initial-population-uk/",
      "/getting-started/data/tax-benefit-donors-uk/", "/user-guide/single-runs/"]
  ]) {
    await page.goto("/getting-started/");
    await expect(page.locator(".sp-section-routes a")).toHaveCount(2);
    await expect(page.locator(".sp-page-nav")).toHaveCount(0);
    await page.locator(".sp-section-routes a").filter({ hasText: label }).click();
    await expect(page).toHaveURL(first);
    for (const destination of next) {
      await page.locator('.sp-page-nav a[rel="next"]').click();
      await expect(page).toHaveURL(destination);
    }
  }
});

test("standalone pages omit the reading navigation", async ({ page }) => {
  for (const destination of ["/research/", "/funding/", "/validation/"]) {
    await page.goto(destination);
    await expect(page.locator(".sp-page-nav")).toHaveCount(0);
  }
});

test("dark theme preserves header, sidebar and filter contrast", async ({ page }) => {
  await page.setViewportSize({ width: 1440, height: 900 });
  await page.emulateMedia({ colorScheme: "dark" });
  await page.goto("/documentation/");
  await expect(page.locator("body")).toHaveAttribute("data-md-color-scheme", "slate");
  await page.evaluate(() => scrollTo(0, 0));
  await page.evaluate(async () => {
    await Promise.all(document.getAnimations().filter(a => Number.isFinite(a.effect.getComputedTiming().endTime)).map(a => a.finished.catch(() => {})));
  });
  const contrasts = await page.evaluate(() => {
    const rgb = colour => (colour.match(/[\d.]+/g) || []).map(Number);
    const blend = (top, bottom) => top.slice(0, 3).map((channel, index) =>
      channel * (top[3] ?? 1) + bottom[index] * (1 - (top[3] ?? 1)));
    const luminance = colour => colour.map(channel => {
      const value = channel / 255;
      return value <= 0.04045 ? value / 12.92 : ((value + 0.055) / 1.055) ** 2.4;
    }).reduce((sum, channel, index) => sum + channel * [0.2126, 0.7152, 0.0722][index], 0);
    const samples = [
      ['.md-header__title .md-header__topic:first-child .md-ellipsis', null, 4.5],
      ['.md-tabs__link', null, 4.5],
      ['.sp-sidebar-filter__input', '::placeholder', 4.5],
      ['.sp-sidebar-filter__icon', null, 3],
      ['.md-sidebar--primary .md-nav__icon', null, 3]
    ];
    return samples.flatMap(([selector, pseudo, minimum]) => [...document.querySelectorAll(selector)]
      .filter(element => element.getClientRects().length && getComputedStyle(element).visibility === "visible")
      .map(element => {
        const backgrounds = [];
        for (let parent = element; parent; parent = parent.parentElement) {
          backgrounds.push(rgb(getComputedStyle(parent).backgroundColor));
        }
        const background = backgrounds.reverse().reduce((under, over) => blend(over, under), [255, 255, 255]);
        const foreground = blend(rgb(getComputedStyle(element, pseudo).color), background);
        const light = luminance(foreground), dark = luminance(background);
        return { selector, minimum, ratio: (Math.max(light, dark) + 0.05) / (Math.min(light, dark) + 0.05) };
      }));
  });
  expect(contrasts.length).toBeGreaterThan(6);
  for (const sample of contrasts) expect(sample.ratio, sample.selector).toBeGreaterThanOrEqual(sample.minimum);
});

test("theme follows the computer after old preferences, reloads and navigation", async ({ page }) => {
  await page.emulateMedia({ colorScheme: "light" });
  await page.goto("/documentation/");
  await page.evaluate(() => localStorage.setItem('/.__palette', JSON.stringify({
    index: 2, color: {media: '(prefers-color-scheme: dark)', scheme: 'slate', primary: 'custom', accent: 'custom'}
  })));
  await page.reload();
  await expect(page.locator('body')).toHaveAttribute('data-md-color-scheme', 'default');
  await expect(page.locator('.sp-theme-control, [data-md-component="top"]')).toHaveCount(0);
  await page.emulateMedia({ colorScheme: "dark" });
  await expect(page.locator('body')).toHaveAttribute('data-md-color-scheme', 'slate');
  await page.locator('.md-content').getByRole('link', {name: /^Getting Started/}).click();
  await expect(page).toHaveURL(/\/getting-started\//);
  await expect(page.locator('body')).toHaveAttribute('data-md-color-scheme', 'slate');
  await expect(page.locator('[data-md-component="top"]')).toHaveCount(0);
  await page.emulateMedia({ colorScheme: "light" });
  await expect(page.locator('body')).toHaveAttribute('data-md-color-scheme', 'default');
});

test("homepage keeps its explanation together and model overview links directly to modules", async ({ page }) => {
  await page.goto("/");
  const intro = page.locator('.simpaths-home-intro-band__lede');
  await expect(intro).toContainText("modelling individual and household life courses");
  await expect(intro).toHaveCSS('font-weight', '450');
  await expect(intro).toHaveCSS('color', 'rgb(53, 59, 56)');
  await expect(page.locator('.simpaths-home-intro-band__body').first()).toContainText("UK, Greece, Hungary, Italy and Poland");
  const description = page.locator('.sp-feature-exhibit__body p');
  await expect(description).toHaveCount(4);
  for (const paragraph of await description.all()) {
    await expect(paragraph).toHaveCSS('font-weight', '400');
    await expect(paragraph).toHaveCSS('color', 'rgb(37, 54, 47)');
  }
  await page.goto('/overview/');
  await expect(page.locator('article h1')).toHaveText(/^Model overview(?:¶)?$/);
  await expect(page.locator('.model-overview__components a[href*="/modules/"]')).toHaveCount(12);
  await expect(page.locator('article')).not.toContainText('These pages document the UK model');
  await expect(page.locator('.model-overview__topics')).toHaveCount(0);
  await expect(page.locator('body')).toHaveClass(/sp-tab-model/);
  await expect(page.locator('.md-sidebar--primary a.md-nav__link--active')).toHaveText('Model');
  await expect(page.locator('.md-sidebar--primary a[href*="model-description"]')).toHaveCount(0);
  await expect(page.locator('a[href*="overview/simulated-modules/"]')).toHaveCount(0);
  await expect(page.locator('article').getByRole('link', { name: 'Ageing', exact: true })).toHaveJSProperty('href', new URL('/overview/modules/ageing/', page.url()).href);
  await page.locator('article').getByRole('link', { name: 'Ageing', exact: true }).click();
  await expect(page).toHaveURL(/\/overview\/modules\/ageing\/$/);
});

test("homepage introduces a first simulation and highlights selected research", async ({ page }) => {
  await page.setViewportSize({ width: 1512, height: 900 });
  await page.goto("/", { waitUntil: "domcontentloaded" });

  await expect(page.locator(".simpaths-home-explore")).toHaveCount(0);
  await expect(page.getByRole("heading", { name: "Use SimPaths" })).toBeVisible();
  await expect(page.locator(".simpaths-home-paths__header p")).toHaveCount(0);
  await expect(page.locator(".simpaths-home-paths__route")).toHaveCount(0);
  await expect(page.locator(".simpaths-first-run__steps a")).toHaveCount(3);
  expect(await page.locator(".simpaths-first-run__steps a").evaluateAll(links =>
    links.map(link => link.pathname + link.hash))).toEqual([
    "/getting-started/environment-setup/", "/getting-started/first-simulation/",
    "/getting-started/first-simulation/#3-run-the-simulation-only"
  ]);
  await expect(page.locator(".simpaths-first-run__number")).toHaveCount(3);
  await expect(page.locator(".simpaths-first-run__note")).toContainText("not substantive analysis");
  await expect(page.locator(".simpaths-home-paths a")).toHaveCount(4);
  await expect(page.locator(".simpaths-home-paths__browse")).toHaveAttribute("href", /documentation\/$/);
  await expect(page.locator(".simpaths-first-run__intro")).toContainText("training population");
  await expect(page.locator(".simpaths-home-intro-band__access")).toHaveCount(2);
  await expect(page.locator(".simpaths-home-citation-band")).toHaveCount(0);

  const presentation = await page.evaluate(() => {
    const paths = document.querySelector(".simpaths-home-paths");
    const firstRun = document.querySelector(".simpaths-first-run");
    const steps = document.querySelector(".simpaths-first-run__steps");
    const stepItems = [...steps.children];
    const band = document.querySelector(".simpaths-home-research-band");
    const header = document.querySelector(".simpaths-home-research-band .research-header");
    const list = document.querySelector(".simpaths-home-research-band .research-list");
    const entries = [...document.querySelectorAll(".simpaths-home-research-band .research-entry")];
    const titles = [...document.querySelectorAll(".simpaths-home-research-band .research-title")];
    const labels = [...document.querySelectorAll(".simpaths-home-research-band .research-label")];
    const journals = [...document.querySelectorAll(".simpaths-home-research-band .research-journal")];
    const authors = [...document.querySelectorAll(".simpaths-home-research-band .research-authors")];

    return {
      pathHeight: paths.getBoundingClientRect().height,
      pathBackground: getComputedStyle(paths).backgroundColor,
      pathHeadingColor: getComputedStyle(paths.querySelector("h2")).color,
      researchBackground: getComputedStyle(band).backgroundColor,
      researchHeadingColor: getComputedStyle(header.querySelector("h2")).color,
      pathColumns: getComputedStyle(steps).gridTemplateColumns.split(" ").length,
      pathFrameBackground: getComputedStyle(firstRun).backgroundColor,
      pathFrameShadow: getComputedStyle(firstRun).boxShadow,
      stepBackgrounds: stepItems.map((item) => getComputedStyle(item).backgroundColor),
      stepTops: stepItems.map((item) => item.getBoundingClientRect().top),
      pathDescriptionCount: steps.querySelectorAll(".simpaths-first-run__description").length,
      pathBeforeResearch: paths.getBoundingClientRect().bottom <= band.getBoundingClientRect().top,
      researchContentContained: [header, list, ...entries].every(element => {
        const outer = band.getBoundingClientRect();
        const inner = element.getBoundingClientRect();
        return inner.width > 0 && inner.height > 0 &&
          inner.top >= outer.top && inner.bottom <= outer.bottom &&
          inner.left >= outer.left && inner.right <= outer.right;
      }),
      columns: getComputedStyle(list).gridTemplateColumns.split(" ").length,
      entryCount: entries.length,
      entryPositions: entries.map((entry) => {
        const { left, top, bottom } = entry.getBoundingClientRect();
        return { left, top, bottom };
      }),
      entryBorders: entries.map((entry) => getComputedStyle(entry).borderTopWidth),
      entryBackgrounds: entries.map((entry) => getComputedStyle(entry).backgroundColor),
      entryShadows: entries.map((entry) => getComputedStyle(entry).boxShadow),
      entryCursors: entries.map((entry) => getComputedStyle(entry).cursor),
      entryHrefs: entries.map((entry) => entry.href),
      entryArrows: entries.map((entry) => getComputedStyle(entry, "::after").content),
      titleWeights: titles.map((title) => Number(getComputedStyle(title).fontWeight)),
      labelColors: labels.map((label) => getComputedStyle(label).color),
      journalColors: journals.map((journal) => getComputedStyle(journal).color),
      authorColors: authors.map((author) => getComputedStyle(author).color),
      summaryCount: document.querySelectorAll(".simpaths-home-research-band .research-summary").length,
      headerAboveList: header.getBoundingClientRect().bottom <= list.getBoundingClientRect().top,
      headerLeft: Math.round(header.getBoundingClientRect().left),
      firstEntryLeft: Math.round(entries[0].getBoundingClientRect().left)
    };
  });

  expect(presentation.pathHeight).toBeGreaterThan(300);
  expect(presentation.pathHeight).toBeLessThan(550);
  expect(presentation.pathBackground).toBe("rgb(204, 230, 255)");
  expect(presentation.pathHeadingColor).toBe("rgb(37, 54, 47)");
  expect(presentation.researchBackground).toBe("rgb(247, 248, 247)");
  expect(presentation.researchHeadingColor).toBe("rgb(37, 54, 47)");
  expect(presentation.pathColumns).toBe(1);
  expect(presentation.stepTops[0]).toBeLessThan(presentation.stepTops[1]);
  expect(presentation.stepTops[1]).toBeLessThan(presentation.stepTops[2]);
  expect(presentation.pathFrameBackground).toBe("rgba(0, 0, 0, 0)");
  expect(presentation.pathFrameShadow).toBe("none");
  expect(new Set(presentation.stepBackgrounds)).toEqual(new Set(["rgba(0, 0, 0, 0)"]));
  expect(presentation.pathDescriptionCount).toBe(3);
  expect(presentation.pathBeforeResearch).toBe(true);
  expect(presentation.researchContentContained).toBe(true);
  expect(presentation.columns).toBe(2);
  expect(presentation.entryCount).toBe(3);
  expect(presentation.entryPositions[0].left).toBeLessThan(presentation.entryPositions[1].left);
  expect(presentation.entryPositions[1].left).toBe(presentation.entryPositions[2].left);
  expect(presentation.entryPositions[0].top).toBe(presentation.entryPositions[1].top);
  expect(presentation.entryPositions[1].bottom).toBeLessThan(presentation.entryPositions[2].top);
  expect(presentation.entryBorders).toEqual(["0px", "0px", "0px"]);
  expect(new Set(presentation.entryBackgrounds)).toEqual(new Set(["rgba(0, 0, 0, 0)"]));
  expect(new Set(presentation.entryShadows)).toEqual(new Set(["none"]));
  expect(presentation.entryCursors).toEqual(["pointer", "pointer", "pointer"]);
  expect(presentation.entryHrefs.every((href) => href.startsWith("https://"))).toBe(true);
  expect(presentation.entryArrows).toEqual(["none", "none", "none"]);
  expect(presentation.titleWeights[0]).toBeGreaterThan(presentation.titleWeights[1]);
  expect(presentation.titleWeights[1]).toBe(presentation.titleWeights[2]);
  expect(new Set(presentation.labelColors)).toEqual(new Set(["rgb(48, 100, 78)"]));
  expect(new Set(presentation.journalColors)).toEqual(new Set(["rgb(98, 108, 102)"]));
  expect(new Set(presentation.authorColors)).toEqual(new Set(["rgb(23, 23, 23)"]));
  expect(presentation.summaryCount).toBe(1);
  expect(presentation.headerLeft).toBe(presentation.firstEntryLeft);
  expect(presentation.headerAboveList).toBe(true);

  const firstResearchEntry = page.locator(".simpaths-home-research-band .research-entry").first();
  await firstResearchEntry.hover();
  await page.waitForTimeout(250);
  const hoverState = await firstResearchEntry.evaluate((entry) => ({
    background: getComputedStyle(entry).backgroundColor,
    titleDecoration: getComputedStyle(entry.querySelector(".research-title")).textDecorationLine,
  }));
  expect(hoverState.background).toBe("rgba(0, 0, 0, 0)");
  expect(hoverState.titleDecoration).toBe("none");

  await page.setViewportSize({ width: 390, height: 844 });
  await page.reload({ waitUntil: "domcontentloaded" });

  const mobileFooter = await page.evaluate(() => {
    const inner = document.querySelector(".md-footer-meta__inner");
    const meta = document.querySelector(".md-footer-meta");
    const copyright = document.querySelector(".md-copyright");
    const footerCopy = document.querySelector(".md-copyright__highlight");

    return {
      pathColumns: getComputedStyle(document.querySelector(".simpaths-first-run__steps")).gridTemplateColumns.split(" ").length,
      researchColumns: getComputedStyle(document.querySelector(".simpaths-home-research-band .research-list")).gridTemplateColumns.split(" ").length,
      researchTops: [...document.querySelectorAll(".simpaths-home-research-band .research-entry")].map(entry => entry.getBoundingClientRect().top),
      overflow: document.documentElement.scrollWidth - window.innerWidth,
      direction: getComputedStyle(inner).flexDirection,
      height: meta.getBoundingClientRect().height,
      copyrightWidth: copyright.getBoundingClientRect().width,
      background: getComputedStyle(document.querySelector(".md-footer")).backgroundColor,
      textColor: getComputedStyle(footerCopy).color,
      brandColor: getComputedStyle(document.querySelector(".footer-brand")).color,
      bandToFooterGap: document.querySelector(".md-footer").getBoundingClientRect().top -
        document.querySelector(".simpaths-home-research-band").getBoundingClientRect().bottom,
      textTransform: getComputedStyle(footerCopy).textTransform,
      letterSpacing: getComputedStyle(footerCopy).letterSpacing
    };
  });

  expect(mobileFooter.pathColumns).toBe(1);
  expect(mobileFooter.researchColumns).toBe(1);
  expect(mobileFooter.researchTops[0]).toBeLessThan(mobileFooter.researchTops[1]);
  expect(mobileFooter.researchTops[1]).toBeLessThan(mobileFooter.researchTops[2]);
  expect(mobileFooter.overflow).toBeLessThanOrEqual(8);
  expect(mobileFooter.direction).toBe("column");
  expect(mobileFooter.height).toBeLessThan(260);
  expect(mobileFooter.copyrightWidth).toBeGreaterThan(0);
  expect(mobileFooter.copyrightWidth).toBeLessThanOrEqual(390);
  expect(mobileFooter.background).toBe("rgb(40, 85, 76)");
  expect(mobileFooter.textColor).toBe("rgb(233, 236, 229)");
  expect(mobileFooter.brandColor).toBe("rgb(255, 255, 255)");
  expect(Math.abs(mobileFooter.bandToFooterGap)).toBeLessThanOrEqual(1);
  expect(mobileFooter.textTransform).toBe("none");
  expect(mobileFooter.letterSpacing).toBe("normal");
});

test("homepage hero is complete and stable at first paint", async ({ page }) => {
  await page.addInitScript(() => {
    window.__simpathsLayoutShifts = [];
    new PerformanceObserver(list => {
      window.__simpathsLayoutShifts.push(...list.getEntries().filter(entry => !entry.hadRecentInput));
    }).observe({ type: "layout-shift", buffered: true });
  });
  const mathRequests = [];
  page.on("request", request => {
    if (/mathjax@.*\/es5\//.test(request.url())) mathRequests.push(request.url());
  });
  await page.route("**/assets/fonts/Inter.woff2", async route => {
    await new Promise(resolve => setTimeout(resolve, 700));
    await route.continue();
  });
  await page.setViewportSize({ width: 1512, height: 900 });
  await page.goto("/", { waitUntil: "domcontentloaded" });

  const hero = page.locator(".simpaths-home-hero");
  await expect(hero.getByRole("heading", { level: 1 })).toHaveText("SimPaths");
  await expect(hero.locator(".simpaths-home-hero__strap")).toHaveText("Life Course Microsimulation");
  await expect(hero.locator(".simpaths-home-hero__logo")).toBeVisible();
  await expect(hero).toHaveCSS("background-color", "rgb(209, 235, 222)");
  const intro = page.locator(".simpaths-home-intro-band");
  await expect(intro.locator(".simpaths-home-intro-band__lede")).toContainText("SimPaths is an open-source framework");
  await expect(intro.locator(".simpaths-home-routes")).toHaveCount(0);
  await page.evaluate(() => document.fonts.ready);
  // Small font-swap differences are acceptable; a second hero layout is not.
  const cumulativeShift = await page.evaluate(() => window.__simpathsLayoutShifts.reduce((sum, entry) => sum + entry.value, 0));
  expect(cumulativeShift).toBeLessThan(0.1);
  for (const width of [1512, 768, 390]) {
    await page.setViewportSize({ width, height: 900 });
    const layout = await hero.evaluate(element => {
      const band = element.getBoundingClientRect();
      const strap = element.querySelector(".simpaths-home-hero__strap").getBoundingClientRect();
      const intro = document.querySelector(".simpaths-home-intro-band__lede").getBoundingClientRect();
      const features = document.querySelector(".simpaths-home-feature-map").getBoundingClientRect();
      return {
        firstScreen: band.bottom <= innerHeight && strap.bottom <= band.bottom,
        fullWidth: Math.abs(band.width - innerWidth) <= 1 && Math.abs(band.left) <= 1,
        introWidth: intro.width, introX: intro.x, featuresX: features.x, featuresWidth: features.width,
        homeMeasure: parseFloat(getComputedStyle(document.documentElement).getPropertyValue("--sp-home-max")) * parseFloat(getComputedStyle(document.documentElement).fontSize),
        overflow: document.documentElement.scrollWidth - innerWidth
      };
    });
    expect(layout.firstScreen, `Homepage hero at ${width}px`).toBe(true);
    expect(layout.fullWidth).toBe(true);
    expect(layout.introWidth).toBeLessThanOrEqual(layout.homeMeasure + 1);
    expect(Math.abs(layout.introX - (width - layout.introWidth) / 2)).toBeLessThanOrEqual(1);
    expect(Math.abs(layout.introX - layout.featuresX)).toBeLessThanOrEqual(1);
    expect(Math.abs(layout.introWidth - layout.featuresWidth)).toBeLessThanOrEqual(1);
    expect(layout.overflow).toBeLessThanOrEqual(1);
  }
  expect(mathRequests).toEqual([]);
});

test("research keeps readable citations beside year and type, stacking on mobile", async ({ page }, testInfo) => {
  await page.goto("/research/", { waitUntil: "domcontentloaded" });
  const catalogue = page.locator(".research-page");
  await expect(catalogue.locator("h2")).toHaveText(["Publications"]);
  await expect(catalogue.locator(".research-primary .research-publication__meta")).toHaveText(/2025\s+Reference paper/);
  for (const [heading, count] of [["Reference paper", 1], ["Publications", 7]]) {
    await expect(page.getByRole("region", { name: heading, exact: true }).locator("article")).toHaveCount(count);
  }
  await expect(page.locator(".sp-page-nav")).toHaveCount(0);
  await expect(catalogue.locator("details")).toHaveCount(0);
  await expect(catalogue.locator(".research-publication__summary")).toHaveCount(0);
  await expect(catalogue.locator("article h3 a")).toHaveCount(8);
  await expect(catalogue.locator('a[href$=".pdf"]')).toHaveCount(2);
  await expect(catalogue.locator('a[href$=".pdf"]').first()).toContainText("(PDF)");
  await expect(catalogue.locator(".research-primary h3 a")).toHaveText("SimPaths: an open-source microsimulation model for life course analysis");
  await expect(catalogue.getByText("Revised February 2025")).toBeVisible();
  for (const author of await catalogue.locator(".research-publication__authors").all()) {
    await expect(author).toBeVisible();
  }
  await expect(catalogue.locator("time")).toHaveText(["2025", "2025", "2025", "2025", "2025", "2024", "2024", "2024"]);
  const rows = await catalogue.locator(".research-list article").evaluateAll(elements => elements.map(element => {
    const title = element.querySelector("h3").getBoundingClientRect();
    const authors = element.querySelector(".research-publication__authors").getBoundingClientRect();
    const source = element.querySelector(".research-publication__source").getBoundingClientRect();
    const meta = element.querySelector(".research-publication__meta").getBoundingClientRect();
    const link = element.querySelector("h3 a");
    return {
      titleFirst: title.bottom <= source.top,
      detailsTogether: source.bottom <= authors.top,
      aligned: Math.abs(title.left - source.left) < 1 && Math.abs(title.left - authors.left) < 1,
      metadataPosition: meta.bottom <= title.top && Math.abs(meta.left - title.left) < 1,
      top: element.getBoundingClientRect().top,
      bottom: element.getBoundingClientRect().bottom,
      left: element.getBoundingClientRect().left,
      decoration: getComputedStyle(link).textDecorationLine
    };
  }));
  for (const row of rows) {
    expect(row).toMatchObject({ titleFirst: true, detailsTogether: true, aligned: true, metadataPosition: true, decoration: "none" });
    expect(Math.abs(row.left - rows[0].left)).toBeLessThan(1);
  }
  for (let index = 1; index < rows.length; index++) {
    expect(rows[index].top).toBeGreaterThanOrEqual(rows[index - 1].bottom);
  }
  expect(await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth)).toBe(0);
  const modelLink = catalogue.locator(".research-primary h3 a");
  const referenceCard = catalogue.locator(".research-primary__paper");
  await referenceCard.hover();
  await expect(modelLink).toHaveCSS("text-decoration-line", "none");
  expect(await referenceCard.evaluate(card => {
    const bounds = card.getBoundingClientRect();
    return document.elementFromPoint(bounds.left + 10, bounds.top + 10)?.closest("a")?.href;
  })).toBe(await modelLink.getAttribute("href"));
  await modelLink.focus();
  expect(await modelLink.evaluate(link => getComputedStyle(link, "::before").outlineStyle)).toBe("solid");
  await modelLink.press("Tab");
  await expect(page.getByRole("button", { name: "Copy citation", exact: true })).toBeFocused();
  await page.keyboard.press("Tab");
  await expect(page.getByRole("button", { name: "BibTeX", exact: true })).toBeFocused();
  await page.keyboard.press("Tab");
  const nextPaper = catalogue.locator(".research-list .research-publication h3 a").first();
  await expect(nextPaper).toBeFocused();
  expect(await nextPaper.evaluate(element => getComputedStyle(element).outlineStyle)).toBe("solid");
  await page.screenshot({ path: testInfo.outputPath("research-publications.png"), fullPage: true, animations: "disabled" });
});

test("funding uses a compact linked ledger without changing grant details", async ({ page }, testInfo) => {
  await page.setViewportSize({ width: 1440, height: 1000 });
  await page.goto("/funding/");
  await page.evaluate(() => document.fonts.ready);
  await expect(page.locator(".md-search__output")).toBeHidden();
  const expected = [
  [
    {
      "title": "Evaluation of the health impacts of Universal Credit: a mixed methods study",
      "years": "2021-2026",
      "funder": "NIHR"
    },
    {
      "title": "Greater Essex Health Determinants Research Collaboration (HDRC)",
      "years": "2022-2027",
      "funder": "NIHR"
    },
    {
      "title": "Sustainable Welfare: Rethinking the roles of Family, Market and State (SUSTAINWELL)",
      "years": "2023-2027",
      "funder": "Horizon Europe"
    },
    {
      "title": "Policy Modelling for Health",
      "years": "2024-2028",
      "funder": "UKRI PHI"
    },
    {
      "title": "WELLSIM: A life course microsimulation perspective on multi-dimensional well-being for five European countries",
      "years": "2025-2028",
      "funder": "CHANSE/NORFACE"
    },
    {
      "title": "Evaluating the impact of major income support policies on health inequalities across the life course: a micro-macro linked modelling study (MicMac)",
      "years": "2025-2028",
      "funder": "NIHR"
    }
  ],
  [
    {
      "title": "Investigating Economic Insecurity: A Microsimulation Approach",
      "years": "2019-2021",
      "funder": "INAPP"
    },
    {
      "title": "Understanding the impacts of income and welfare policy responses to COVID-19 on inequalities in mental health: A microsimulation model",
      "years": "2021-2022",
      "funder": "Health Foundation"
    },
    {
      "title": "Caring Over the Lifecycle: the Roles of Families and Welfare States Today and Into the Future",
      "years": "2021-2024",
      "funder": "JPI"
    },
    {
      "title": "Health Equity of Economic Determinants (HEED): A Pan-European Microsimulation model for Health impacts of Income and Social Security Policies",
      "years": "2021-2025",
      "funder": "ERC"
    },
    {
      "title": "Overlapping crises: (Re)shaping the future of regional labour markets (OVERLAP)",
      "years": "2023-2025",
      "funder": "ESPON"
    }
  ]
];
  const grants = await page.locator(".funding-panel").evaluateAll(panels => panels.map(panel =>
    [...panel.querySelectorAll("li")].map(item => {
      return Object.fromEntries(["title", "years", "funder"].map(field =>
        [field, item.querySelector(".funding-" + field).textContent.trim()]));
    })
  ));
  expect(grants).toEqual(expected);
  const destinations = await page.locator(".funding-entry").evaluateAll(entries =>
    entries.map(entry => entry.href)
  );
  expect(destinations).toEqual([
    "https://www.iser.essex.ac.uk/research/projects/evaluation-of-the-health-impacts-of-universal-credit-a-mixed-methods-study",
    "https://www.hdrcgreateressex.org/health-determinants-research-collaboration-greater-essex",
    "https://www.iser.essex.ac.uk/research/projects/sustainable-welfare-rethinking-the-roles-of-family-market-and-state-sustainwell",
    "https://www.phiuk.org/policy-modelling-for-health",
    "https://www.iser.essex.ac.uk/research/projects/wellsim-a-life-course-microsimulation-perspective-on-multi-dimensional-well-being-for-five-european-countries",
    "https://fundingawards.nihr.ac.uk/award/NIHR168008",
    "https://www.iser.essex.ac.uk/research/projects/investigating-economic-insecurity-through-microsimulation",
    "https://www.iser.essex.ac.uk/research/projects/understanding-the-impacts-of-income-and-welfare-policy-responses-to-covid-19-on-inequalities-in-mental-health-a-microsimulation-model",
    "https://www.iser.essex.ac.uk/research/projects/caring-over-the-lifecycle-the-roles-of-families-and-welfare-states-today-and-into-the-future-wellcare",
    "https://www.iser.essex.ac.uk/research/projects/health-equity-of-economic-determinants-heed",
    "https://www.iser.essex.ac.uk/research/projects/overlapping-crises-reshaping-the-future-of-regional-labour-markets-overlap"
  ]);
  await expect(page.locator(".funding-panel--current h3")).toHaveCount(6);
  await expect(page.locator(".funding-panel--past h3")).toHaveCount(5);
  await expect(page.locator(".funding-summary")).toHaveCount(0);
  await expect(page.locator(".funding-lead")).toContainText(/income support.*care.*well-being/s);
  await expect(page.locator(".funding-focus")).toHaveCount(0);
  await expect(page.locator(".funding-actions, .funding-eyebrow")).toHaveCount(0);
  await expect(page.locator(".md-content__inner .sp-page-nav")).toHaveCount(0);
  await expect(page.locator("footer nav")).toHaveCount(0);
  await expect(page.locator(".funding-page")).not.toContainText("ModESHI");
  const layout = () => page.evaluate(() => {
    const styles = selector => getComputedStyle(document.querySelector(selector));
    const columns = selector => styles(selector).gridTemplateColumns.split(" ").length;
    const lead = document.querySelector(".funding-lead").getBoundingClientRect();
    return {
      leadAligned: [...document.querySelectorAll(".funding-list")].every(list => {
        const bounds = list.getBoundingClientRect();
        return Math.abs(lead.left - bounds.left) < 1 && Math.abs(lead.right - bounds.right) < 1;
      }),
      entryColumns: columns(".funding-entry"),
      panelBackground: styles(".funding-panel--current").backgroundColor,
      entryBackground: styles(".funding-entry").backgroundColor,
      entryColor: styles(".funding-entry").color,
      titleColor: styles(".funding-title").color,
      listTopRule: styles(".funding-list").borderTopWidth,
      rowBottomRule: styles(".funding-list li").borderBottomWidth,
      titleWrap: styles(".funding-title").textWrap,
      metadataFirst: [...document.querySelectorAll(".funding-entry")].every(entry =>
        entry.firstElementChild.classList.contains("funding-meta")),
      fullWidthRows: [...document.querySelectorAll(".funding-list")].every(list =>
        [...list.children].every(item =>
          Math.abs(item.getBoundingClientRect().width - list.getBoundingClientRect().width) < 1)),
      overflow: document.documentElement.scrollWidth - window.innerWidth
    };
  });
  const desktop = await layout();
  expect(desktop).toMatchObject({
    leadAligned: true, entryColumns: 3,
    panelBackground: "rgba(0, 0, 0, 0)", entryBackground: "rgba(0, 0, 0, 0)",
    entryColor: "rgb(53, 59, 56)", titleColor: "rgb(53, 59, 56)",
    listTopRule: "1px", rowBottomRule: "1px",
    titleWrap: "wrap", metadataFirst: true, fullWidthRows: true, overflow: 0
  });
  const firstGrant = page.locator(".funding-entry").first();
  await firstGrant.hover();
  await expect(firstGrant).not.toHaveCSS("background-color", "rgba(0, 0, 0, 0)");
  await firstGrant.focus();
  await expect(firstGrant).toHaveCSS("outline-style", "solid");
  await page.screenshot({ path: testInfo.outputPath("funding-desktop.png"), fullPage: true, animations: "disabled" });
  await page.setViewportSize({ width: 900, height: 900 });
  expect(await layout()).toMatchObject({leadAligned: true, entryColumns: 3, overflow: 0});
  for (const width of [390, 320]) {
    await page.setViewportSize({ width, height: 844 });
    const mobile = await layout();
    expect(mobile).toMatchObject({
      leadAligned: true, entryColumns: 2,
      metadataFirst: true, fullWidthRows: true, overflow: 0
    });
  }
  await page.screenshot({ path: testInfo.outputPath("funding-mobile.png"), fullPage: true, animations: "disabled" });
});

test("funding interactions use funder colours with readable, stable hover and keyboard states", async ({ page }, testInfo) => {
  await page.goto("/funding/");
  await page.evaluate(() => document.fonts.ready);
  await page.addStyleTag({ content: ".funding-entry, .funding-entry * { transition: none !important; }" });
  const entries = page.locator(".funding-entry");
  const ids = ["nihr", "nihr", "horizon-europe", "phi", "chanse-norface", "nihr", "inapp", "health-foundation", "jpi", "erc", "espon"];
  const brands = {
    nihr: "#0051c2", "horizon-europe": "#003399", phi: "#f0d764",
    "chanse-norface": "#42bccd", inapp: "#18376e", "health-foundation": "#de0031",
    jpi: "#3c76bb", erc: "#ff7d00", espon: "#63b9ea"
  };
  expect(await entries.evaluateAll(elements => elements.map(element => element.dataset.funder))).toEqual(ids);
  const state = row => row.evaluate(element => {
    const context = document.createElement("canvas").getContext("2d", { willReadFrequently: true });
    const rgba = css => {
      context.clearRect(0, 0, 1, 1);
      context.fillStyle = css;
      context.fillRect(0, 0, 1, 1);
      return [...context.getImageData(0, 0, 1, 1).data].map((value, index) => index === 3 ? value / 255 : value);
    };
    const composite = (back, front) => front.slice(0, 3).map((value, index) => value * front[3] + back[index] * (1 - front[3]));
    const background = node => {
      const ancestors = [];
      for (; node; node = node.parentElement) ancestors.unshift(node);
      return ancestors.reduce((back, ancestor) => composite(back, rgba(getComputedStyle(ancestor).backgroundColor)), [255, 255, 255]);
    };
    const luminance = rgb => rgb.map(value => value / 255).map(value => value <= 0.04045 ? value / 12.92 : ((value + 0.055) / 1.055) ** 2.4)
      .reduce((sum, value, index) => sum + value * [0.2126, 0.7152, 0.0722][index], 0);
    const contrast = node => {
      const back = background(node);
      const light = [luminance(back), luminance(composite(back, rgba(getComputedStyle(node).color)))].sort((a, b) => b - a);
      return (light[0] + 0.05) / (light[1] + 0.05);
    };
    const style = getComputedStyle(element);
    const bounds = element.getBoundingClientRect();
    return {
      brand: style.getPropertyValue("--funding-brand").trim(),
      color: rgba(style.color), background: rgba(style.backgroundColor),
      border: rgba(style.borderBottomColor),
      arrow: rgba(getComputedStyle(element.querySelector(".funding-entry__arrow")).color),
      width: bounds.width, height: bounds.height,
      contrast: [".funding-title", ".funding-funder", ".funding-years"].map(selector => contrast(element.querySelector(selector)))
    };
  });
  for (const scheme of ["default", "slate"]) {
    await page.locator("body").evaluate((body, value) => body.setAttribute("data-md-color-scheme", value), scheme);
    const nihrColours = [];
    const funderColours = new Map();
    for (let index = 0; index < ids.length; index++) {
      const row = entries.nth(index);
      await page.mouse.move(0, 0);
      await page.evaluate(() => document.activeElement.blur());
      const resting = await state(row);
      expect(resting.brand).toBe(brands[ids[index]]);
      expect(resting.color).toEqual(scheme === "default" ? [53, 59, 56, 1] : [227, 232, 229, 1]);
      expect(resting.background[3]).toBe(0);
      await row.hover();
      const hovered = await state(row);
      expect(hovered.background[3]).toBeGreaterThan(0);
      expect(hovered.color).not.toEqual(resting.color);
      expect(hovered.border).toEqual(hovered.color);
      expect(hovered.arrow).toEqual(hovered.color);
      expect(hovered.width).toBe(resting.width);
      expect(hovered.height).toBe(resting.height);
      for (const contrast of hovered.contrast) expect(contrast, `${ids[index]} in ${scheme}`).toBeGreaterThanOrEqual(4.5);
      funderColours.set(ids[index], hovered.color.join(","));
      if (ids[index] === "nihr") nihrColours.push(hovered.color.join(","));
      if (scheme === "default" && [0, 3, 7].includes(index)) {
        await row.screenshot({ path: testInfo.outputPath(`funding-${ids[index]}-hover.png`), animations: "disabled" });
      }
      await page.mouse.move(0, 0);
      await row.focus();
      await page.keyboard.press("Tab");
      await page.keyboard.press("Shift+Tab");
      await expect(row).toBeFocused();
      await expect(row).toHaveCSS("outline-style", "solid");
      expect(await state(row)).toEqual(hovered);
    }
    expect(new Set(nihrColours).size).toBe(1);
    expect(new Set(funderColours.values()).size).toBe(Object.keys(brands).length);
    expect(await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth)).toBe(0);
  }
});

test("equations render without webfont-dependent blank states", async ({ page }) => {
  const mathRequests = [];
  page.on("request", request => {
    if (/mathjax@.*\/es5\/tex-svg\.js/.test(request.url())) mathRequests.push(request.url());
  });
  await page.goto("/");
  expect(mathRequests).toEqual([]);
  await page.goto("/overview/modules/investment-income/#capital-income", {
    waitUntil: "domcontentloaded"
  });

  const expressions = page.locator(".module-detail .arithmatex");
  const displayEquation = expressions.nth(1).locator('mjx-container[jax="SVG"] svg');

  await expect(expressions).toHaveCount(6);
  await expect(displayEquation).toBeVisible();
  await expect(page.locator('mjx-container[jax="CHTML"]')).toHaveCount(0);
  await expect(page.locator("mjx-merror")).toHaveCount(0);
  expect(mathRequests).toHaveLength(1);
});

test("simulated modules is a single collapsible model branch", async ({ page }, testInfo) => {
  test.skip(testInfo.project.name !== "desktop", "The primary sidebar becomes a drawer on mobile.");

  await page.goto("/overview/", { waitUntil: "domcontentloaded" });

  const branch = page.locator(
    ".md-sidebar--primary .md-nav__item--section.sp-modules-branch"
  );
  const toggle = branch.locator(":scope > input.md-nav__toggle");
  const childNavigation = branch.locator(":scope > nav.md-nav");

  await expect(toggle).not.toBeChecked();
  await expect(childNavigation).toBeHidden();

  await branch.locator(":scope > label.md-nav__link").click();
  await expect(toggle).toBeChecked();
  await expect(childNavigation).toBeVisible();

  await page.goto("/overview/modules/family-composition/", { waitUntil: "domcontentloaded" });
  await expect(toggle).toBeChecked();
  await expect(branch.getByRole("link", { name: "Family Composition" })).toHaveClass(/md-nav__link--active/);
});

test("documentation filter stays integrated and functional", async ({ page }, testInfo) => {
  test.skip(testInfo.project.name !== "desktop", "The primary sidebar becomes a drawer on mobile.");

  await page.setViewportSize({ width: 1512, height: 900 });
  await page.goto("/documentation/", { waitUntil: "domcontentloaded" });

  const sidebar = page.locator(".md-sidebar--primary");
  const filter = sidebar.getByPlaceholder("Filter pages");

  await expect(sidebar.getByText("Browse documentation", { exact: true })).toHaveCount(0);
  await expect(filter).toBeVisible();

  const contentEdges = await page.evaluate(() => {
    const intro = document.querySelector(".docs-index__intro");
    const introRight = intro.getBoundingClientRect().right;
    const panelRights = [...document.querySelectorAll(".docs-index__section--guides, .docs-index__secondary")]
      .map((element) => element.getBoundingClientRect().right);

    return { introRight, panelRights };
  });

  expect(contentEdges.panelRights).toHaveLength(2);
  for (const panelRight of contentEdges.panelRights) {
    expect(Math.abs(panelRight - contentEdges.introRight)).toBeLessThanOrEqual(1);
  }

  await filter.fill("Regression Library");
  await expect(sidebar.getByRole("link", { name: "Regression Library" })).toBeVisible();
  await expect(sidebar.getByRole("link", { name: "Environment Setup" })).toBeHidden();

  await sidebar.getByRole("button", { name: "Clear sidebar filter" }).click();
  await expect(sidebar.getByRole("link", { name: "Environment Setup" })).toBeVisible();
});

test("documentation sidebar bars, rows and dividers share both edges", async ({ page }, testInfo) => {
  test.skip(testInfo.project.name !== "desktop", "The native mobile drawer keeps its own layout.");
  await page.goto("/getting-started/data/initial-population-uk/");
  const sidebar = page.locator(".md-sidebar--primary");
  const tools = sidebar.locator(".md-sidebar__inner > .sp-sidebar-tools");
  await expect(tools).toHaveCount(1);
  await expect(tools).toHaveCSS("position", "sticky");
  const edges = await sidebar.evaluate(element => {
    const filter = element.querySelector(".sp-sidebar-filter").getBoundingClientRect();
    const rows = element.querySelectorAll(
      '.md-nav--primary .md-nav__item > .md-nav__link, ' +
      '.md-nav[data-md-level="1"] > .md-nav__list > .md-nav__item--section'
    );
    return { left: filter.left, right: filter.right, rows: [...rows]
      .filter(row => row.getClientRects().length && row.getBoundingClientRect().height > 0)
      .map(row => {
        const bounds = row.getBoundingClientRect();
        return { title: row.textContent.trim().slice(0, 50), left: bounds.left, right: bounds.right };
      }) };
  });
  expect(edges.rows.length).toBeGreaterThan(15);
  for (const row of edges.rows) {
    expect(Math.abs(row.left - edges.left), `${row.title}: left edge`).toBeLessThanOrEqual(1);
    expect(Math.abs(row.right - edges.right), `${row.title}: right edge`).toBeLessThanOrEqual(1);
  }
  const child = sidebar.getByRole("link", { name: "Initial Population (UK)", exact: true });
  const parent = sidebar.getByRole("link", { name: "Input Data", exact: true });
  expect(await child.evaluate(link => parseFloat(getComputedStyle(link).paddingLeft)))
    .toBeGreaterThan(await parent.evaluate(link => parseFloat(getComputedStyle(link).paddingLeft)));
  const top = (await tools.boundingBox()).y;
  await sidebar.locator(".md-sidebar__scrollwrap").evaluate(element => { element.scrollTop += 100; });
  expect(Math.abs((await tools.boundingBox()).y - top)).toBeLessThanOrEqual(1);
  await sidebar.getByPlaceholder("Filter pages").fill("Regression Library");
  await expect(sidebar.getByRole("link", { name: "Regression Library", exact: true })).toBeVisible();
  await sidebar.getByRole("button", { name: "Clear sidebar filter" }).click();
  await sidebar.getByRole("link", { name: "Documentation", exact: true }).click();
  await expect(tools).toHaveCount(1);
});

test("documentation sidebar hover uses blue and keeps the current-page marker", async ({ page }, testInfo) => {
  test.skip(testInfo.project.name !== "desktop", "Hover feedback applies to the desktop sidebar.");
  await page.goto("/documentation/");
  await expect(page.locator('body')).toHaveClass(/sp-docs-navigation/);
  const sidebar = page.locator('.md-sidebar--primary');
  const link = sidebar.getByRole('link', { name: 'Environment Setup', exact: true });
  const before = await link.boundingBox();
  await link.hover();
  const sky = 'rgb(204, 230, 255)';
  const ink = 'rgb(11, 64, 117)';
  await expect(link).toHaveCSS('background-color', sky);
  await expect(link).toHaveCSS('color', ink);
  await expect(link).toHaveCSS('box-shadow', 'none');
  await expect(link).toHaveCSS('transform', 'none');
  await expect(link).toHaveCSS('font-weight', '430');
  expect(await link.boundingBox()).toEqual(before);

  for (const [scheme, colour, surface] of [
    ['default', ink, sky],
    ['slate', sky, 'rgb(36, 67, 95)']
  ]) {
    await page.locator('body').evaluate((body, value) => body.setAttribute('data-md-color-scheme', value), scheme);
    for (const [name, weight] of [['Getting Started', '580'], ['User Guide', '580'], ['Developer Guide', '580'], ['Input Data', '540']]) {
      const group = sidebar.getByRole('link', { name, exact: true });
      await group.scrollIntoViewIfNeeded();
      const groupBefore = await group.boundingBox();
      await group.hover();
      await expect(group).toHaveCSS('color', colour);
      await expect(group).toHaveCSS('font-weight', weight);
      await expect(group.locator('..')).toHaveCSS('background-color', surface);
      await expect(group.locator('..')).toHaveCSS('box-shadow', 'none');
      expect(await group.boundingBox()).toEqual(groupBefore);
      await page.mouse.move(0, 0);
      await page.keyboard.press('Tab');
      await group.focus();
      await expect(group).toHaveCSS('color', colour);
      await expect(group).toHaveCSS('outline-style', 'solid');
      await expect(group).toHaveCSS('outline-width', '2px');
      await expect(group).toHaveCSS('background-color', surface);
    }
    const toggle = sidebar.getByRole('button', { name: 'Toggle Input Data' });
    const row = toggle.locator('..');
    await toggle.focus();
    await expect(toggle).toHaveCSS('outline-style', 'solid');
    await expect(toggle).toHaveCSS('background-color', surface);
    await toggle.hover();
    await expect(toggle.locator('.md-nav__icon')).toHaveCSS('color', colour);
    await expect(row).toHaveCSS('background-color', surface);
    await toggle.click();
    const child = sidebar.getByRole('link', { name: 'Initial Population (UK)', exact: true });
    await child.hover();
    await expect(child).toHaveCSS('background-color', surface);
    await expect(child).toHaveCSS('color', colour);
    await expect(row).toHaveCSS('background-color', 'rgba(0, 0, 0, 0)');
    await toggle.click();
  }
  await page.locator('body').evaluate(body => body.setAttribute('data-md-color-scheme', 'default'));

  await link.click();
  await expect(link).toHaveClass(/md-nav__link--active/);
  await link.hover();
  const selected = 'rgb(187, 221, 255)';
  const marker = 'rgb(15, 84, 153) 2px 0px 0px 0px inset';
  await expect(link).toHaveCSS('background-color', selected);
  await page.mouse.move(0, 0);
  await expect(link).toHaveCSS('background-color', selected);
  await expect(link).toHaveCSS('box-shadow', marker);
  await expect(link).toHaveCSS('color', ink);
  await expect(link).toHaveCSS('font-weight', '600');
  await page.keyboard.press('Tab');
  await link.focus();
  await expect(link).toHaveCSS('outline-style', 'solid');
  await expect(link).toHaveCSS('outline-width', '2px');
  await expect(link).toHaveCSS('outline-offset', '-2px');

  const documentation = sidebar.getByRole('link', { name: 'Documentation', exact: true });
  await expect(documentation.locator('..')).toHaveCSS('background-color', 'rgba(0, 0, 0, 0)');
  await expect(documentation.locator('..')).toHaveCSS('border-top-width', '0px');
  await expect(documentation.locator('..')).toHaveCSS('box-shadow', 'none');
  await documentation.hover();
  await expect(documentation).toHaveCSS('color', ink);
  await expect(documentation).toHaveCSS('font-weight', '600');
  await expect(documentation.locator('..')).toHaveCSS('background-color', sky);
  const mark = await documentation.evaluate(link => {
    const style = getComputedStyle(link, '::before');
    return { background: style.backgroundImage, content: style.content };
  });
  expect(mark).toEqual({ background: 'none', content: 'none' });
  await documentation.click();
  await expect(page).toHaveURL(/\/documentation\/$/);
  await expect(documentation.locator('..')).toHaveCSS('background-color', selected);
  await expect(documentation.locator('..')).toHaveCSS('box-shadow', marker);
  await expect(documentation).toHaveCSS('color', ink);

  const userGuide = sidebar.getByRole('link', { name: 'User Guide', exact: true });
  await userGuide.click();
  await expect(page).toHaveURL(/\/user-guide\/$/);
  await expect(page.locator('.md-content h1')).toHaveText(/^User Guide(?:¶)?$/);
  await expect(userGuide.locator('..')).toHaveCSS('background-color', selected);
  await expect(userGuide).toHaveCSS('color', ink);

  await page.emulateMedia({ colorScheme: 'dark' });
  await page.goto('/getting-started/data/initial-population-uk/');
  const parent = sidebar.getByRole('link', { name: 'Input Data', exact: true });
  const current = sidebar.getByRole('link', { name: 'Initial Population (UK)', exact: true });
  const darkSelected = 'rgb(44, 82, 118)';
  await expect(current).toHaveCSS('background-color', darkSelected);
  await expect(current).toHaveCSS('color', sky);
  await expect(current).toHaveCSS('box-shadow', 'rgb(147, 188, 224) 2px 0px 0px 0px inset');
  await parent.hover();
  await expect(parent.locator('..')).toHaveCSS('background-color', 'rgb(36, 67, 95)');
  await parent.click();
  await expect(parent.locator('..')).toHaveCSS('background-color', darkSelected);
  await expect(parent).toHaveCSS('color', sky);
  await expect(current).toHaveCSS('background-color', 'rgba(0, 0, 0, 0)');
});

test("long documentation navigation remains clear of the footer", async ({ page }, testInfo) => {
  test.skip(testInfo.project.name !== "desktop", "The primary sidebar becomes a drawer on mobile.");

  await page.goto("/jasmine-reference/regression-library/", { waitUntil: "domcontentloaded" });
  await page.locator("footer").scrollIntoViewIfNeeded();

  await expect(page.getByRole("link", { name: "Matching Library" }).last()).toBeVisible();
  await expect(page.getByRole("link", { name: "Saving Outputs" }).last()).toBeVisible();

  const overlapPixels = await page.evaluate(() => {
    const footer = document.querySelector("footer");
    const sidebarRail = document.querySelector(".md-sidebar--primary .md-sidebar__scrollwrap");
    const footerTop = footer.getBoundingClientRect().top;
    const sidebarBottom = sidebarRail.getBoundingClientRect().bottom;
    return Math.max(0, Math.round(sidebarBottom - footerTop));
  });

  expect(overlapPixels).toBeLessThanOrEqual(1);
});

async function openWithInstantNavigation(page, path) {
  // Static previews retain the production sitemap origin. Material rewrites the
  // hostname but not the port, so match the test host to exercise real page swaps.
  await page.route("**/sitemap.xml", async route => {
    const response = await route.fetch();
    const origin = new URL(route.request().url()).origin;
    const body = (await response.text()).replace(/(<loc>)https?:\/\/[^/]+/g, `$1${origin}`);
    await route.fulfill({ response, body });
  });
  const sitemapLoaded = page.waitForResponse(/\/sitemap\.xml$/);
  await page.goto(path, { waitUntil: "domcontentloaded" });
  await sitemapLoaded;
}

test("documentation sidebar stays in place through instant page changes", async ({ page }, testInfo) => {
  test.skip(testInfo.project.name !== "desktop", "The mobile drawer closes on navigation.");
  await page.emulateMedia({ reducedMotion: "no-preference" });
  await page.setViewportSize({ width: 1440, height: 820 });
  await openWithInstantNavigation(page, "/getting-started/data/initial-population-uk/");
  await page.evaluate(() => document.fonts.ready);
  const rail = page.locator(".md-sidebar--primary");
  const scroll = rail.locator(".md-sidebar__scrollwrap");
  const inputData = rail.getByRole("button", { name: "Toggle Input Data" });
  await expect(inputData).toHaveAttribute("aria-expanded", "true");
  await scroll.evaluate(el => { el.scrollTop = 120; });
  await expect.poll(() => scroll.evaluate(el => el.scrollTop)).toBe(120);

  for (const name of ["Single Runs", "Multiple Runs", "Repository Guide"]) {
    const target = rail.getByRole("link", { name, exact: true });
    await target.hover();
    // Sampling during replacement catches a one-frame jump even if the final
    // position happens to be correct. A full reload would also lose the sample.
    await page.evaluate(() => {
      window.railPositions = [];
      const sample = () => {
        const el = document.querySelector(".md-sidebar--primary .md-sidebar__scrollwrap");
        window.railPositions.push(el?.scrollTop);
        window.railFrame = requestAnimationFrame(sample);
      };
      sample();
    });
    const before = await target.boundingBox();
    await target.click();
    await expect(target).toHaveClass(/md-nav__link--active/);
    const positions = await page.evaluate(async () => {
      for (let i = 0; i < 4; i++) await new Promise(requestAnimationFrame);
      cancelAnimationFrame(window.railFrame);
      return window.railPositions;
    });
    expect([...new Set(positions)]).toEqual([120]);
    expect((await target.boundingBox()).y).toBeCloseTo(before.y, 0);
    await expect(inputData).toHaveAttribute("aria-expanded", "true");
    await expect(rail.getByRole("link", { name: "Initial Population (UK)" })).toBeVisible();
  }
});

test("reference citation controls copy both formats and survive instant navigation", async ({ page, context }) => {
  await context.grantPermissions(["clipboard-read", "clipboard-write"]);
  await openWithInstantNavigation(page, "/research/");
  await page.evaluate(() => { window.citationNavigationMarker = true; });
  const copy = page.getByRole("button", { name: "Copy citation", exact: true });
  const toggle = page.getByRole("button", { name: "BibTeX", exact: true });
  await expect(page.locator("#reference-bibtex")).toBeHidden();
  await copy.click();
  await expect(page.getByRole("status")).toHaveText("Citation copied.");
  const citation = await page.evaluate(() => navigator.clipboard.readText());
  expect(citation).toContain("Bronka, P., van de Ven, J., Kopasker, D., Katikireddi, S. V. and Richiardi, M.");
  expect(citation).toContain("International Journal of Microsimulation, 18(1), 95–133.");
  expect(citation).toContain("https://doi.org/10.34196/ijm.00318");
  await toggle.press("Enter");
  await expect(toggle).toHaveAttribute("aria-expanded", "true");
  await expect(page.locator("#reference-bibtex")).toBeVisible();
  await page.getByRole("button", { name: "Copy BibTeX", exact: true }).click();
  await expect(page.getByRole("status")).toHaveText("BibTeX copied.");
  const bibtex = await page.evaluate(() => navigator.clipboard.readText());
  expect(bibtex).toMatch(/^@article\{Bronka2025SimPaths,/);
  expect(bibtex).toContain("van de Ven, Justin");
  expect(bibtex).toContain("Katikireddi, Srinivasa Vittal");
  expect(bibtex).toContain("pages = {95--133}");
  expect(bibtex).toContain("doi = {10.34196/ijm.00318}");
  expect(bibtex).not.toContain("Copy");
  expect(await page.evaluate(() => document.documentElement.scrollWidth - innerWidth)).toBe(0);
  await toggle.click();
  await expect(toggle).toHaveAttribute("aria-expanded", "false");
  await expect(page.locator("#reference-bibtex")).toBeHidden();
  // Header and in-content links use the site's instant navigation lifecycle.
  await page.locator('.md-header__title').click();
  await page.locator('.archive-link').click();
  expect(await page.evaluate(() => window.citationNavigationMarker)).toBe(true);
  await expect(copy).toBeVisible();
  await copy.click();
  await expect(page.getByRole("status")).toHaveText("Citation copied.");
});

test("a denied clipboard leaves a selectable reference instead of a false success", async ({ page }) => {
  await page.addInitScript(() => {
    Object.defineProperty(navigator, "clipboard", { value: {
      writeText: () => Promise.reject(new Error("Clipboard blocked for test"))
    }});
  });
  await page.goto("/research/", { waitUntil: "domcontentloaded" });
  await page.getByRole("button", { name: "Copy citation", exact: true }).click();
  const fallback = page.getByRole("textbox", { name: "Citation to copy" });
  await expect(fallback).toBeVisible();
  await expect(fallback).toBeFocused();
  await expect(page.getByRole("status")).toContainText("Automatic copying is unavailable");
  expect(await fallback.evaluate(el => el.selectionStart === 0 && el.selectionEnd === el.value.length)).toBe(true);
  await page.getByRole("button", { name: "BibTeX", exact: true }).click();
  await page.getByRole("button", { name: "Copy BibTeX", exact: true }).click();
  expect(await page.evaluate(() => window.getSelection().toString())).toContain("@article{Bronka2025SimPaths,");
});

test("breadcrumbs navigate parent sections and stay clear of the page heading", async ({ page }) => {
  await page.goto("/developer-guide/jasmine/model-and-schedule/", { waitUntil: "domcontentloaded" });
  const trail = page.getByRole("navigation", { name: "Breadcrumb", exact: true });
  await expect(trail.getByRole("link")).toHaveText(["Documentation", "Developer Guide", "JAS-mine Architecture"]);
  const layout = await page.evaluate(() => {
    const trail = document.querySelector('.sp-breadcrumbs').getBoundingClientRect();
    const title = document.querySelector('h1').getBoundingClientRect();
    const firstLink = document.querySelector('.sp-breadcrumbs a').getBoundingClientRect();
    return { gap: title.top - trail.bottom, alignment: Math.abs(title.left - firstLink.left), overflow: document.documentElement.scrollWidth - innerWidth };
  });
  expect(layout.gap).toBeGreaterThan(0);
  expect(layout.alignment).toBeLessThanOrEqual(1);
  expect(layout.overflow).toBe(0);
  await trail.getByRole("link", { name: "JAS-mine Architecture", exact: true }).click();
  await expect(page).toHaveURL(/\/developer-guide\/jasmine\/$/);
  await expect(trail.getByRole("link")).toHaveText(["Documentation", "Developer Guide"]);
  await trail.getByRole("link", { name: "Documentation", exact: true }).click();
  await expect(page).toHaveURL(/\/documentation\/$/);
  await expect(trail).toHaveCount(0);
  await page.goto("/overview/modules/education/", { waitUntil: "domcontentloaded" });
  await trail.getByRole("link", { name: "Simulated Modules", exact: true }).click();
  await expect(page).toHaveURL(/\/overview\/#simulated-modules$/);
  await expect(page.locator("#simulated-modules")).toBeInViewport();
});
