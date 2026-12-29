// A line-for-line port of app/src/main/java/com/forwarder/smswa/Rules.kt, so the website's
// "try it" demo behaves exactly like the app. Both are checked against the same cases in
// app/src/test/resources/rules-cases.tsv (RulesCasesTest.kt and tools/rules-parity.mjs).

/** Words that show a number in the text is a one-time code. */
const CODE_WORDS = new RegExp(
  "(\\bcode\\b|\\bcodes\\b|\\botp\\b|\\bpin\\b|passcode|password|verif|one[- ]?time|\\b2fa\\b|" +
    "\\btoken\\b|\\btan\\b|کوڈ|رمز|الرمز|كود|codigo|código|\\bcodice\\b|\\bkod\\b)",
  "gi"
);

/** 4 to 8 digits, possibly split in two by a space or dash ("123 456", "123-456"). */
const CODE = /(?<![\d])(?<![\d][.,:/])(\d{3,4}[- ]\d{3,4}|\d{4,8})(?![\d])(?![.,:/][\d])/g;

/** Amounts and dates look like codes; skip numbers right after these. */
const NOT_CODE_BEFORE = /(rs\.?|pkr|usd|eur|inr|aed|sar|\$|€|£|¥|₹|amount|bal(ance)?|a\/c|acct|account|ending|no\.?|#)\s*$/i;

const looksLikeYear = (s) => s.length === 4 && +s >= 1990 && +s <= 2099;

/** The one-time code in text, or null. The candidate nearest a code word wins. */
export function findCode(text) {
  const words = [...text.matchAll(CODE_WORDS)].map((m) => m.index);
  if (!words.length) return null;
  const candidates = [...text.matchAll(CODE)].filter((m) => {
    const before = text.substring(Math.max(0, m.index - 12), m.index);
    return !NOT_CODE_BEFORE.test(before) && !looksLikeYear(m[0]);
  });
  let best = null, bestDist = Infinity;
  for (const m of candidates) {
    const d = Math.min(...words.map((w) => Math.abs(m.index - w)));
    if (d < bestDist) { best = m; bestDist = d; }
  }
  return best ? best[0].replace(/[ -]/g, "") : null;
}

/** Lower case, letters and digits only, for comparing sender names. */
const normalSender = (s) => s.toLowerCase().replace(/[^\p{L}\p{N}]/gu, "");
const allDigits = (s) => /^\p{Nd}+$/u.test(s);

/** True if from matches any of senders (case-insensitive, ignoring spaces and +). */
export function senderMatches(from, senders) {
  const f = normalSender(from);
  if (!f) return false;
  return senders.map(normalSender).filter(Boolean).some((s) => {
    // Numbers: match on the trailing digits so "03001234567" matches "+923001234567".
    if (allDigits(s) && allDigits(f) && s.length >= 7 && f.length >= 7) return f.slice(-9) === s.slice(-9);
    return f.includes(s);
  });
}

/** Whether a text passes the filter. mode is "ALL", "CODES", "ONLY" or "EXCEPT". */
export function allows(mode, senders, keywords, from, body, isApp = false) {
  const modeOk = {
    ALL: () => true,
    CODES: () => findCode(body) !== null,
    ONLY: () => isApp || senderMatches(from, senders),
    EXCEPT: () => isApp || !senderMatches(from, senders),
  }[mode]();
  if (!modeOk) return false;
  const words = keywords.map((k) => k.trim()).filter(Boolean);
  const lower = body.toLowerCase();
  return !words.length || words.some((k) => lower.includes(k.toLowerCase()));
}

/** The message as it goes to WhatsApp: optional code line, header, then the text. */
export function compose(header, body, code) {
  let out = code != null ? "🔑 " + code + "\n" : "";
  out += header;
  if (body) out += "\n" + body;
  return out;
}
