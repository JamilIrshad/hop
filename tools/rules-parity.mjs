// Checks site/assets/rules.js against the cases Rules.kt is tested with.
// Usage: node tools/rules-parity.mjs
import { readFileSync } from "node:fs";
import { fileURLToPath } from "node:url";
import { findCode, senderMatches, allows, compose } from "../site/assets/rules.js";

const file = fileURLToPath(new URL("../app/src/test/resources/rules-cases.tsv", import.meta.url));
const list = (s) => (s === "" ? [] : s.split("|"));
const lines = readFileSync(file, "utf8").split(/\r?\n/).filter((l) => l.trim() && !l.startsWith("#"));
let failed = 0;
for (const line of lines) {
  const f = line.split("\t");
  const [got, want] = {
    code: () => [findCode(f[1]) ?? "-", f[2]],
    match: () => [String(senderMatches(f[1], list(f[2]))), f[3]],
    allows: () => [String(allows(f[1], list(f[2]), list(f[3]), f[4], f[5], f[6] === "true")), f[7]],
    compose: () => [compose(f[1], f[2], f[3] === "-" ? null : f[3]), f[4].replaceAll("\\n", "\n")],
  }[f[0]]();
  if (got !== want) { failed++; console.log("FAIL " + line + "\n    got: " + JSON.stringify(got)); }
}
console.log(`${lines.length - failed}/${lines.length} cases match Rules.kt`);
process.exit(failed ? 1 : 0);
