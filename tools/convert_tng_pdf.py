#!/usr/bin/env python3
"""
Convert Touch 'n Go eWallet (TNG) PDF Transaction History into a clean CSV
ready for direct import into MoneyDing.

Usage:
    pip install pymupdf
    python tools/convert_tng_pdf.py --pdf tng.pdf --out tng_import.csv --owner "YOUR FULL NAME"
"""

import argparse
import csv
import re
from collections import Counter
from datetime import datetime
import fitz  # PyMuPDF


DATE_RE = re.compile(r"^\d{1,2}/\d{1,2}/\d{4}$")
AMT_RE = re.compile(r"RM\s*([0-9,]+\.\d{2,4})")

CATEGORY_RULES = [
    ("咖啡茶饮", ["zus", "starbucks", "chagee", "tealive", "mixue", "gong cha", "koi", "gigi", "kenangan", "coffee", "kopi", "cafe", "tea", "boba", "beutea", "bingxue", "aicha", "ai-cha"]),
    ("餐饮美食", ["mcdonald", "mcd", "kfc", "burger", "pizza", "domino", "subway", "nando", "texas", "marrybrown", "secret recipe", "oriental", "oldtown", "sushi", "sukiya", "ramen", "nasi", "mamak", "kopitiam", "restoran", "restaurant", "kedai makan", "foodpanda", "grabfood", "shopeefood", "bakery", "auntie anne", "roti", "steamboat", "bbq", "hawker", "food", "kitchen", "noodle", "mee", "laksa", "dim sum", "ayam", "satay", "chicking", "4fingers", "kyochon", "f&b", "bistro", "canteen"]),
    ("日用百货", ["99 speedmart", "speedmart", "kk super", "kk mart", "7-eleven", "7 eleven", "familymart", "family mart", "mynews", "cu mart", "emart", "lotus", "tesco", "jaya grocer", "village grocer", "aeon", "giant", "gch retail", "mydin", "econsave", "nsk", "tf value", "hero market", "cold storage", "mr.diy", "mr diy", "daiso", "eco-shop", "eco shop", "ninso", "watsons", "guardian", "mart", "pasar", "supermarket", "grocer", "fresh"]),
    ("交通出行", ["grab", "airasia", "maxim", "indrive", "petronas", "shell", "bhp", "caltex", "petron", "setel", "toll", "rfid", "plus", "ldp", "parking", "park", "rapidkl", "ktm", "erl", "klia", "lrt", "mrt", "bus", "lalamove", "pos laju", "j&t", "ninja", "car wash", "workshop", "tyre", "petrol", "fuel", "paydirect"]),
    ("账单水电", ["tnb", "tenaga", "air selangor", "syabas", "indah water", "unifi", "telekom", "maxis", "hotlink", "celcom", "digi", "u mobile", "umobile", "yes 5g", "time dotcom", "astro", "coway", "cuckoo", "insurance", "prudential", "aia", "great eastern", "allianz", "etiqa", "takaful", "jompay", "postpaid", "prepaid"]),
    ("购物消费", ["shopee", "lazada", "tiktok", "taobao", "temu", "shein", "amazon", "uniqlo", "h&m", "zara", "padini", "cotton on", "nike", "adidas", "decathlon", "ikea", "harvey norman", "senheng", "apple", "samsung", "popular", "kinokuniya", "sephora", "muji", "kaison", "mall", "store"]),
    ("娱乐休闲", ["gsc", "golden screen", "tgv", "cinema", "movie", "spotify", "netflix", "youtube", "disney", "steam", "playstation", "nintendo", "xbox", "riot", "codashop", "razer", "google play", "karaoke", "bowling", "genting", "sunway lagoon", "gym", "fitness", "badminton", "pickleball"]),
    ("医疗健康", ["clinic", "klinik", "hospital", "medical", "dental", "dentist", "pharmacy", "farmasi", "caring", "big pharmacy", "alpro", "aa pharmacy", "health lane", "optical", "focus point", "owndays"]),
    ("居家房租", ["rent", "rental", "sewa", "condo", "jmb", "maintenance", "dobi", "laundry"]),
]


def classify_merchant(desc: str, tx_type: str) -> str:
    low = (desc + " " + tx_type).lower()
    for cat, kws in CATEGORY_RULES:
        if any(kw in low for kw in kws):
            return cat
    return "其他支出"


def extract_wallet_rows(pdf_path: str):
    doc = fitz.open(pdf_path)
    records = []

    p0_words = doc[0].get_text("words")
    header_x = None
    for w in p0_words:
        if w[4] == "Date" and any(abs(o[0] - w[0]) < 4 and o[4] == "Status" for o in p0_words):
            header_x = w[0]
            break
    if header_x is None:
        raise RuntimeError("Could not locate TNG table header row in PDF")

    header_words = [w for w in p0_words if abs(w[0] - header_x) < 6]
    col_tops = []
    for label in ["Date", "Status", "Transaction", "Reference", "Description", "Details", "Amount", "Wallet"]:
        for w in header_words:
            if w[4] == label:
                col_tops.append((label, w[3]))
                break
    col_tops.sort(key=lambda item: -item[1])

    bounds = []
    for i, (name, y_left) in enumerate(col_tops):
        y_high = 9999.0 if i == 0 else y_left + 3.0
        y_low = 0.0 if i == len(col_tops) - 1 else col_tops[i + 1][1] + 3.0
        bounds.append((name, y_low, y_high))

    def col_for_y(y_mid: float) -> str:
        for name, y0, y1 in bounds:
            if y0 <= y_mid < y1:
                return name
        return bounds[-1][0]

    stopped_at_goplus = False
    for page_idx, page in enumerate(doc):
        if stopped_at_goplus:
            break
        words = page.get_text("words")
        footer_xs = [w[0] for w in words if w[4] == "*This"]
        max_x = (min(footer_xs) - 4.0) if footer_xs else 538.0

        goplus_header_xs = [
            w[0] for w in words
            if w[4] == "Date" and any(abs(o[0] - w[0]) < 5 and o[4] == "GO+" for o in words)
        ]
        if page_idx > 0 and goplus_header_xs:
            max_x = min(max_x, min(goplus_header_xs) - 6.0)
            stopped_at_goplus = True

        min_x = (header_x + 12.0) if page_idx == 0 else 10.0
        body_words = [w for w in words if min_x <= w[0] < max_x]
        body_words.sort(key=lambda w: (round(w[0], 1), -w[3]))

        date_anchors = [
            w for w in body_words
            if col_for_y((w[1] + w[3]) / 2.0) == "Date" and DATE_RE.match(w[4])
        ]
        date_anchors.sort(key=lambda w: w[0])

        for idx, anchor in enumerate(date_anchors):
            x_start = anchor[0] - 3.0
            x_end = (date_anchors[idx + 1][0] - 3.0) if idx + 1 < len(date_anchors) else max_x
            row_words = [w for w in body_words if x_start <= w[0] < x_end]
            cols = {name: [] for name, _, _ in bounds}
            for w in row_words:
                cols[col_for_y((w[1] + w[3]) / 2.0)].append((w[0], -w[3], w[4]))

            rec = {}
            for k, items in cols.items():
                items.sort(key=lambda t: (round(t[0], 1), t[1]))
                rec[k] = " ".join(t[2] for t in items).strip()
            records.append(rec)

    return records


def main():
    parser = argparse.ArgumentParser(description="Convert TNG eWallet PDF statement to MoneyDing CSV")
    parser.add_argument("--pdf", required=True, help="Path to TNG PDF statement")
    parser.add_argument("--out", required=True, help="Output CSV file path")
    parser.add_argument("--owner", default="", help="Optional account holder name to classify self-transfers")
    args = parser.parse_args()

    raw_records = extract_wallet_rows(args.pdf)
    owner_lower = args.owner.strip().lower()
    clean_rows = []
    skipped_goplus = 0

    for r in raw_records:
        if not r["Status"].strip().lower().startswith("success"):
            continue
        m = AMT_RE.search(r["Amount"])
        if not m:
            continue
        amt = float(m.group(1).replace(",", ""))
        if amt <= 0:
            continue

        date_token = r["Date"].strip().split()[0]
        dt = datetime.strptime(date_token, "%d/%m/%Y")
        date_str = dt.strftime("%Y-%m-%d 12:00")

        tx_type_raw = re.sub(r"\s+", " ", r["Transaction"]).strip()
        tx_low = tx_type_raw.lower()
        desc = re.sub(r"\s+", " ", r["Description"]).strip()
        desc_low = desc.lower()

        if ("reload" in tx_low and ("go+" in desc_low or "quick reload" in desc_low)) or (
            "cash out" in tx_low and "go+" in desc_low
        ):
            skipped_goplus += 1
            continue

        if (
            "reload" in tx_low
            or "topup" in tx_low
            or "top up" in tx_low
            or "cash in" in tx_low
            or "go+" in desc_low
            or (owner_lower and owner_lower in desc_low)
        ):
            out_type, category = "转账/充值", "转账充值"
        elif any(k in tx_low for k in ("receive", "recei", "refund", "cashback", "reward")):
            out_type, category = "收入", "收入入账"
        else:
            out_type, category = "支出", classify_merchant(desc, tx_type_raw)

        clean_rows.append([date_str, out_type, f"{amt:.2f}", category, desc or tx_type_raw, "TNG", tx_type_raw])

    with open(args.out, "w", encoding="utf-8-sig", newline="") as f:
        writer = csv.writer(f)
        writer.writerow(["日期时间", "类型", "金额(MYR)", "分类", "商户/对象", "来源", "备注"])
        writer.writerows(clean_rows)

    print(f"Done: {len(clean_rows)} rows written to {args.out} (skipped {skipped_goplus} GO+ internal transfers)")


if __name__ == "__main__":
    main()
