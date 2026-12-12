# Talha Khata 0.6.0 - business accounts guide

Version 0.6.0 adds a **Khata** tab (bottom bar) with suppliers, purchase bills, supplier payments,
daily sales, customer credit, stock, a cash book, reports and PDF / Excel / CSV downloads.
Everything works offline. Nothing needs an account, internet or a paid service.
The earlier screens are still there: Home, Reports, Settings, and (from the Khata tab, under
"Open") Quick sales, Market bills and Expenses.

## How the parts connect

| You do this | Supplier account | Customer account | Stock | Cash book |
|---|---|---|---|---|
| Purchase bill (credit) | owe more | - | suits added | - |
| Purchase bill paid in cash | owe more, then less by the paid part | - | suits added | cash out |
| Supplier payment | owe less | - | - | cash out (only if "Cash") |
| Cash sale | - | not changed | suits removed | cash in |
| Credit sale | - | owes more (less by the part paid now) | suits removed | cash in only for a cash part paid now |
| Customer payment | - | owes less | - | cash in (only if "Cash") |
| Expense (Expenses screen) | - | - | - | cash out when paid in cash |

Bank and "Other" payments never touch the cash book.

Balances are never stored. They are worked out again from all records, in date order, every time a
screen opens. If two records have the same date, the order in which they were saved is used.
That is why editing or deleting an old record always gives the right balance afterwards.

## Using it

**Add a supplier.** Khata > Suppliers > add. Opening balance = what you already owed before using the app.

**Purchase bill.** Khata > "Add purchase bill". Choose the supplier and the bill date (old dates are fine).
Each item row has only: item name, quantity (number of suits), rate (price of one suit). The row total
and the bill total are worked out for you. Use "+ Add another item" for more rows.
Payment: "On credit", "Part paid" (type the amount) or "Paid in full", and how it was paid.
You can attach a photo of the bill. Open a bill from the list to edit, delete, save it as PDF/Excel/CSV, share or print.

**Supplier payment.** Khata > "Supplier payment". Choose the supplier, date, amount, method (Cash/Bank/Other).
Edit or delete it from Khata > Supplier payments or from the supplier's ledger.

**Daily sales.** Khata > "Add sale". Cash sale: items and rates; a customer name is optional.
Credit sale: choose or add a customer; you may enter what was received now.
If you sell more suits than the app knows you have, it warns you before saving.
Sales history has Today / Yesterday / This week / This month / Custom filters and totals for cash, credit and suits sold.
Open any sale to save a receipt as PDF.

**Customer payment.** Khata > "Customer payment".

**Expenses.** Khata > Expenses (the existing Expenses screen). Categories are edited in Settings > Categories.

**Stock.** Khata > Stock shows each item's quantity, average cost and value. "Adjust stock" adds or removes
suits with a reason; every change is listed and can be deleted. Removing more than you have is refused.

**Cash book.** Khata > Cash book. Closing cash = opening cash + cash in - cash out.

## Stock cost and profit (the rule used)

Cost method: **weighted average cost**. When you buy 10 suits at 100 and 10 more at 200, the average cost is 150.
Selling 5 suits takes 5 x 150 = 750 out of the stock value.
Profit = sales - cost of the suits actually sold - stock written off by adjustments - expenses.
It is **not** "sales minus purchases".
If you sold suits that the app has no purchase for (items typed differently, or the bill was never entered), those
suits have no known cost. Profit is then marked **estimate** everywhere (dashboard, report, PDF).
Item names are matched ignoring capital letters and extra spaces, so "Lawn Suit" and "lawn  suit" are the same item.

## Downloads

Every list, ledger and report has a "Download" box: choose PDF, Excel or CSV, press "Save ... file", and choose
the folder in the Android file picker. The message "Saved" is shown only after the file was written.
Then use **Open**, **Share** or (PDF) **Print**.
Khata > Reports and downloads lets you choose the report, the dates and, where needed, the supplier or customer.
"Everything in one file" writes one Excel workbook with the sheets Purchases, Purchase Items, Supplier Ledger,
Supplier Payments, Sales, Sale Items, Customers, Customer Payments, Expenses, Inventory and Cash Book.
File names look like `Supplier_Ledger_Ali_Traders_December_2026.pdf`.

## Backup and restore

Settings > Backup works as before and now also saves suppliers, bills, sales, customers, payments and stock
changes (backup format 4). Older backups can still be restored; they simply have no Khata records.
The backup is checked before it replaces your data.

## What is not done, and what was not tested

* **The code was written without being compiled or run** (no Android build tools were available while writing it).
  The first real compile is the GitHub Action. If it fails, send the log and it will be fixed.
* The new purchase-bill form takes a bill **photo** but does not read it with OCR. The existing camera scan still
  fills the older "Market bills (simple)" screen. Connecting the scanner to the new purchase form is not done.
* The older Quick sales and Market bills screens are separate records. They are not part of the new supplier
  ledgers, stock or Khata dashboard. Use one system for one kind of record to avoid entering things twice.
* Home (old dashboard) and the Khata dashboard show different data for the same reason.
* Deleting a purchase bill warns if suits were already sold; editing a bill does not check this, but the Stock
  screen shows items below zero in red.
* PDF export is not covered by an automatic test (it uses Android's PDF class). CSV, Excel, ledgers, stock,
  cash book, profit and backup checks have unit tests.
* No automatic database-migration test was run for the 3 -> 4 upgrade. The migration only adds tables.
* Excel files have plain formatting (bold headings, real numbers, no colours or column auto-sizing).
* Urdu text in PDFs depends on the fonts on the phone.
