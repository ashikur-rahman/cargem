import { readFileSync } from "node:fs";

const doc = readFileSync("docs/product/VAT_AND_MARGIN_MODEL.md", "utf8");
const r = (x) => Math.round(x * 100) / 100;
const num = (s) => Number(s.replace(/[£,]/g, ""));

let pass = 0;
let fail = 0;
const check = (label, actual, expected) => {
  const ok = Math.abs(actual - expected) < 0.005;
  console.log(`  ${ok ? "PASS" : "FAIL"}  ${label.padEnd(34)} ${actual.toFixed(2).padStart(10)}  expected ${expected.toFixed(2)}`);
  ok ? pass++ : fail++;
};

/* Extract the tables from the document so we test the documented figures, not my memory. */
const marginBlock = doc.split("### 5.1 Margin VAT Scheme")[1].split("### 5.2")[0];
const standardBlock = doc.split("### 5.2 Standard VAT Scheme")[1].split("### 5.3")[0];

const grab = (block, label) => {
  const line = block.split("\n").find((l) => l.includes(label));
  if (!line) return null;
  const m = line.match(/£([\d,.]+)/g);
  return m ? num(m[m.length - 1]) : null;
};

console.log("A. MARGIN SCHEME — from the document's own table\n");
const mBuy = grab(marginBlock, "Vehicle purchase price");
const mInputVat = grab(marginBlock, "Input VAT on purchase");
const mSell = grab(marginBlock, "Selling price");
const mGross = grab(marginBlock, "Gross margin");
const mVat = grab(marginBlock, "VAT payable");
const mNet = grab(marginBlock, "Net profit");

console.log(`  document states: buy ${mBuy}, input VAT ${mInputVat}, sell ${mSell}`);
console.log(`                   gross ${mGross}, VAT ${mVat}, net ${mNet}\n`);

check("gross margin = sell - buy", r(mSell - mBuy), mGross);
check("VAT payable = gross / 6", r(mGross / 6), mVat);
check("VAT payable = gross * 20/120", r(mGross * 20 / 120), mVat);
check("net profit = gross - VAT", r(mGross - mVat), mNet);

console.log("\nB. STANDARD SCHEME — from the document's own table\n");
const sBuyEx = grab(standardBlock, "Purchase price excluding VAT");
const sInputVat = grab(standardBlock, "Input VAT");
const sTotal = grab(standardBlock, "Total purchase cost");
const sSellInc = grab(standardBlock, "Selling price including VAT");
const sSellEx = grab(standardBlock, "Selling price excluding VAT");
const sOutputVat = grab(standardBlock, "Output VAT");
const sReclaim = grab(standardBlock, "Input VAT reclaimable");
const sVat = grab(standardBlock, "VAT payable to HMRC");
const sNet = grab(standardBlock, "Net profit");

console.log(`  document states: buy ex ${sBuyEx}, input ${sInputVat}, total ${sTotal}`);
console.log(`                   sell inc ${sSellInc}, ex ${sSellEx}, output ${sOutputVat}`);
console.log(`                   reclaim ${sReclaim}, VAT payable ${sVat}, net ${sNet}\n`);

check("input VAT = buy_ex * 0.20", r(sBuyEx * 0.2), sInputVat);
check("total purchase = buy_ex + input", r(sBuyEx + sInputVat), sTotal);
check("sell ex = sell inc / 1.20", r(sSellInc / 1.2), sSellEx);
check("output VAT = sell inc * 20/120", r(sSellInc * 20 / 120), sOutputVat);
check("VAT payable = output - reclaim", r(sOutputVat - sReclaim), sVat);
check("net = sell inc - total - VAT", r(sSellInc - sTotal - sVat), sNet);
check("net = sell_ex - buy_ex (P&L check)", r(sSellEx - sBuyEx), sNet);

console.log("\nC. CROSS-SCHEME RECONCILIATION\n");
check("VAT payable matches across schemes", mVat, sVat);
check("net profit matches across schemes", mNet, sNet);
check("margin input VAT is zero", mInputVat, 0);

console.log(`\n${pass} passed, ${fail} failed`);
process.exit(fail === 0 ? 0 : 1);
