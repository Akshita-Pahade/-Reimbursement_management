// Client-side receipt OCR (tesseract.js is loaded lazily so it never slows the main bundle).
const MONTHS = ['jan', 'feb', 'mar', 'apr', 'may', 'jun', 'jul', 'aug', 'sep', 'oct', 'nov', 'dec'];

export async function scanReceipt(file, onProgress) {
  const { createWorker } = await import('tesseract.js');
  const worker = await createWorker('eng', 1, {
    logger: (m) => m.status === 'recognizing text' && onProgress?.(Math.round(m.progress * 100)),
  });
  try {
    const { data } = await worker.recognize(file);
    return parseReceiptText(data.text || '');
  } finally {
    await worker.terminate();
  }
}

export function parseReceiptText(text) {
  const lines = text.split('\n').map((l) => l.trim()).filter(Boolean);
  const out = {};

  // Vendor: first line that looks like a name.
  out.vendor = lines.find((l) => /[A-Za-z]{3,}/.test(l) && !/receipt|invoice|tax|bill no|gst/i.test(l))?.slice(0, 60);

  // Currency from symbols/codes.
  if (/₹|\bRs\.?\b|\bINR\b/i.test(text)) out.currency = 'INR';
  else if (/€|\bEUR\b/.test(text)) out.currency = 'EUR';
  else if (/£|\bGBP\b/.test(text)) out.currency = 'GBP';
  else if (/\bUSD\b|\$/.test(text)) out.currency = 'USD';

  // Amount: prefer a "total" line, else the largest decimal-looking number.
  const num = (s) => parseFloat(s.replace(/,/g, ''));
  const amountRe = /(\d{1,3}(?:,\d{3})*(?:\.\d{1,2})|\d+\.\d{1,2}|\d{2,})/g;
  const totalLine = [...lines].reverse().find((l) => /(grand\s*total|total\s*due|amount\s*due|total|net\s*amount|amount)/i.test(l) && !/sub\s*total|tax|gst/i.test(l) && amountRe.test(l));
  amountRe.lastIndex = 0;
  if (totalLine) {
    const nums = [...totalLine.matchAll(amountRe)].map((m) => num(m[1]));
    if (nums.length) out.amount = Math.max(...nums);
  }
  if (!out.amount) {
    const all = [...text.matchAll(/(\d{1,3}(?:,\d{3})*\.\d{2}|\d+\.\d{2})/g)].map((m) => num(m[1]));
    if (all.length) out.amount = Math.max(...all);
  }

  // Date: dd/mm/yyyy, yyyy-mm-dd or "12 Oct 2025".
  let m = text.match(/(\d{4})[-/.](\d{1,2})[-/.](\d{1,2})/);
  if (m) out.date = `${m[1]}-${m[2].padStart(2, '0')}-${m[3].padStart(2, '0')}`;
  if (!out.date && (m = text.match(/(\d{1,2})[-/.](\d{1,2})[-/.](\d{4})/))) out.date = `${m[3]}-${m[2].padStart(2, '0')}-${m[1].padStart(2, '0')}`;
  if (!out.date && (m = text.match(/(\d{1,2})\s+([A-Za-z]{3})[a-z]*,?\s+(\d{4})/))) {
    const mi = MONTHS.indexOf(m[2].toLowerCase());
    if (mi >= 0) out.date = `${m[3]}-${String(mi + 1).padStart(2, '0')}-${m[1].padStart(2, '0')}`;
  }
  if (out.date && (isNaN(Date.parse(out.date)) || new Date(out.date) > new Date(Date.now() + 864e5))) delete out.date;
  return out;
}
