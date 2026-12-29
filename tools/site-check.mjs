// Checks site/ before it is published: local links and images exist, JSON files parse,
// and the FAQ in the structured data matches the questions on the page.
// Usage: node tools/site-check.mjs
import { readFileSync, existsSync, readdirSync } from "node:fs";
import { join, dirname } from "node:path";
import { fileURLToPath } from "node:url";

const site = join(dirname(fileURLToPath(import.meta.url)), "..", "site");
const problems = [];
const pages = readdirSync(site).filter((f) => f.endsWith(".html"));

for (const page of pages) {
  const html = readFileSync(join(site, page), "utf8");
  const refs = [...html.matchAll(/\s(?:src|href|srcset)="([^"]+)"/g)].map((m) => m[1]);
  for (let ref of refs) {
    if (/^(https?:|mailto:|#|data:)/.test(ref)) continue;
    ref = ref.split("#")[0].split("?")[0];
    if (!ref) continue;
    const path = ref.startsWith("/hop/") ? ref.slice(5) : ref.startsWith("/") ? null : ref;
    if (path === null) { problems.push(`${page}: link outside the site: ${ref}`); continue; }
    const file = join(site, path === "" ? "index.html" : path.endsWith("/") ? path + "index.html" : path);
    if (!existsSync(file)) problems.push(`${page}: missing file ${ref}`);
  }
  for (const m of html.matchAll(/<script type="application\/ld\+json">([\s\S]*?)<\/script>/g)) {
    let data;
    try { data = JSON.parse(m[1]); } catch (e) { problems.push(`${page}: structured data doesn't parse: ${e.message}`); continue; }
    const faq = [].concat(data).find((d) => d["@type"] === "FAQPage");
    if (!faq) continue;
    const onPage = [...html.matchAll(/<details><summary>([\s\S]*?)<svg/g)].map((x) => x[1].trim().replace(/&amp;/g, "&"));
    const inData = faq.mainEntity.map((q) => q.name);
    if (JSON.stringify(onPage) !== JSON.stringify(inData)) problems.push(`${page}: structured-data FAQ differs from the questions on the page`);
  }
}
for (const f of ["manifest.webmanifest"]) {
  try { JSON.parse(readFileSync(join(site, f), "utf8")); } catch (e) { problems.push(`${f}: ${e.message}`); }
}
problems.forEach((p) => console.log("FAIL " + p));
console.log(problems.length ? `${problems.length} problem(s)` : `site/ OK (${pages.length} pages)`);
process.exit(problems.length ? 1 : 0);
