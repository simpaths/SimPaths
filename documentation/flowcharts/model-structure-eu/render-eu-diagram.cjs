// Render the SimPaths EU model-structure diagram from the UK diagram's geometry.
//
// Usage, from this directory:
//   node render-eu-diagram.cjs ../model-structure-life/geometry-main-20261023.json ../../wiki/assets/images/model-structure-eu.svg
//
// The EU diagram keeps the UK layout and arrow directions (see ../model-structure-life/), so the
// two diagrams can be compared directly. Modules the European models do not simulate are left
// out, and the connectors that led through them join their neighbours instead.
'use strict';
const fs = require('node:fs');

const [geometryFile, out] = process.argv.slice(2);
if (!geometryFile || !out || !out.endsWith('.svg') || !geometryFile.endsWith('.json')) {
  console.error('Usage: node render-eu-diagram.cjs <uk-geometry.json> <output.svg>');
  process.exit(2);
}
const shapes = new Map(JSON.parse(fs.readFileSync(geometryFile, 'utf8')).map(g => [g.index, g]));
const esc = s => s.replaceAll('&', '&amp;').replaceAll('<', '&lt;');
const ink = '#263238', tint = '#e5f2ff', text = '#18252b', font = 'Arial, Helvetica, sans-serif';

// Shape position and half-size from the UK geometry, with EU overrides.
function geom(index, override = {}) {
  const g = shapes.get(index);
  return { x: g['0x1510'], y: g['0x1511'], w: g['0x1512'], h: g['0x1513'], ...override };
}

// Module circles kept from the UK diagram. The household-composition circle is enlarged to hold
// home ownership, which the UK model simulates inside its wealth module.
const modules = [
  geom(3),                   // Demographic
  geom(2),                   // Education
  geom(20),                  // Health
  geom(0, { w: 27, h: 27 }), // Household composition
  geom(24),                  // Retirement
  geom(54),                  // Macro
  geom(1),                   // Income and consumption
];
const labourModule = geom(21);

// Process boxes: [shape, label lines, kind].
const boxes = [
  [geom(44), ['Start'], 'diamond'],
  [geom(5), ['Ageing']],
  [geom(40), ['Death']],
  [geom(41), ['Internal mobility']],
  [geom(42, { w: 19.5 }), ['External migration']],
  [geom(27), ['Student status']],
  [geom(11), ['Educational', 'achievement']],
  [geom(29, { y: 4.42, w: 19.5 }), ['Self-rated health']],
  [geom(30, { y: 14.42 }), ['Disability']],
  [geom(33, { y: -4.68, h: 5 }), ['Leaving parental', 'home']],
  [geom(6, { y: 5.52, h: 4.2 }), ['Partnership']],
  [geom(7, { y: 14.92, h: 4.2 }), ['Fertility']],
  [geom(7, { y: 24.32, h: 4.2 }), ['Home ownership']],
  [geom(25), ['Retirement']],
  [geom(26), ['Public pensions']],
  [geom(56, { y: 134.92 }), ['Long term', 'growth']],
  [geom(13), ['Hours supplied']],
  [geom(22), ['Wages']],
  [geom(14), ['Taxes & Benefits']],
  [geom(15), ['Potential income'], 'round'],
  [geom(70, { y: 65 }), ['Disposable income']],
  [geom(37, { y: 77 }), ['Consumption']],
];

// Module headings and the t+1 label, at their UK positions.
const headings = [
  [geom(10), ['Demographic', 'module']],
  [geom(12), ['Education', 'module']],
  [geom(28), ['Health', 'module']],
  [geom(9), ['Household', 'composition', 'module']],
  [geom(31), ['Retirement']],
  [geom(55), ['Macro', 'module']],
  [geom(19), ['Labour supply', 'module']],
  [geom(38), ['Income and', 'consumption', 'module']],
];
const tPlus1 = geom(8);

// Connectors in the UK directions. Where a UK-only module has been removed, its incoming and
// outgoing connectors are joined into one.
const connectors = [
  'M204.43 -89.36V-74.08',          // Start -> Demographic
  'M229.36 -49.15H279.5V-15.88',    // Demographic -> Education
  'M254.2 9.42H228.25',             // Education -> Health
  'M178.87 9.42H155.49',            // Health -> Household composition
  'M128.49 36.42V72.5H180.04',      // Household composition -> Retirement (UK: via social care)
  'M229.42 72.5H282.42V110.23',     // Retirement -> Macro (UK: via wealth)
  'M257.73 134.92H224.09',          // Macro -> Labour supply
  'M104.11 134.92H39V97',           // Labour supply -> Income and consumption (UK: via private transfers)
  'M39 45V-49.15H179.5',            // Income and consumption -> Demographic, t+1 (UK: via well-being)
];
// Links between the labour-supply processes, drawn over the module boundary.
const labourLinks = ['M193.63 129.58V140.8', 'M175.63 145.99H158', 'M137.14 142.04V129.58'];

// Text with explicit baselines: dominant-baseline is not inherited by tspan in every renderer.
function label(x, y, lines, size, weight = 400, line = 4.7) {
  const first = y - (lines.length - 1) * line / 2 + 0.35 * size;
  const spans = lines.map((s, j) => `<tspan x="${x}" y="${+(first + j * line).toFixed(2)}">${esc(s)}</tspan>`).join('');
  return `<text text-anchor="middle" font-family="${font}" font-size="${size}" font-weight="${weight}" fill="${text}">${spans}</text>`;
}

const p = [];
p.push('<svg xmlns="http://www.w3.org/2000/svg" width="1400" height="1078" viewBox="-28 -115 365 281" class="eu-model-structure" role="img" aria-labelledby="eu-structure-title" aria-describedby="eu-structure-desc" data-search-exclude="">');
p.push('<title id="eu-structure-title">SimPaths EU model structure</title>');
p.push('<desc id="eu-structure-desc">Conceptual annual module cycle of the European models for Poland, Spain and Italy, laid out as in the UK diagram. '
  + 'From the start, the cycle runs through the demographic, education, health, household composition and retirement modules, then the macro module, labour supply and income and consumption, and back to the demographic module in the next year. '
  + 'Home ownership is part of household composition. Taxes and benefits are imputed from EUROMOD results. '
  + 'Circles group processes; arrows do not specify the exact execution schedule.</desc>');
p.push(`<defs><marker id="eu-structure-arrow" markerWidth="5" markerHeight="5" refX="4.5" refY="2.5" orient="auto" markerUnits="userSpaceOnUse"><path d="M0 0L5 2.5L0 5Z" fill="${ink}"/></marker></defs>`);
p.push('<rect x="-28" y="-115" width="365" height="281" fill="white"/>');
const arrows = ds => `<g stroke="${ink}" stroke-width=".28" fill="none" marker-end="url(#eu-structure-arrow)">${ds.map(d => `<path d="${d}"/>`).join('')}</g>`;
p.push(arrows(connectors));

const style = fill => `fill="${fill}" stroke="${ink}" stroke-width=".4"`;
p.push(`<rect x="${labourModule.x - labourModule.w}" y="${labourModule.y - labourModule.h}" width="${2 * labourModule.w}" height="${2 * labourModule.h}" rx="${labourModule.h}" ${style(tint)}/>`);
for (const m of modules) p.push(`<ellipse cx="${m.x}" cy="${m.y}" rx="${m.w}" ry="${m.h}" ${style(tint)}/>`);
for (const [b, , kind] of boxes) {
  if (kind === 'diamond') p.push(`<path d="M${b.x} ${b.y - b.h}L${b.x + b.w} ${b.y}L${b.x} ${b.y + b.h}L${b.x - b.w} ${b.y}Z" ${style('white')}/>`);
  else p.push(`<rect x="${b.x - b.w}" y="${b.y - b.h}" width="${2 * b.w}" height="${2 * b.h}" rx="${kind === 'round' ? Math.min(b.w, b.h) : 0}" ${style('white')}/>`);
}
p.push(arrows(labourLinks));

for (const [b, lines] of boxes) p.push(label(b.x, b.y, lines, 4.4));
for (const [h, lines] of headings) p.push(label(h.x, h.y, lines, 4.5, 700));
p.push(label(tPlus1.x, tPlus1.y, ['t+1'], 4.4));
p.push(`<g font-family="${font}" fill="${text}"><text x="-18" y="-102" font-size="5.4" font-weight="700">SimPaths EU</text><text x="-18" y="-95" font-size="4">Model structure · Poland, Spain and Italy · December 2026</text></g>`);
p.push('</svg>');
fs.writeFileSync(out, p.join('\n') + '\n');
console.log(`Wrote ${out}`);
