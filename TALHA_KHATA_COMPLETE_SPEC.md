# Talha Khata — Complete Business Requirements

This document records the business rules requested by the owner. It is the acceptance specification for future code changes. Do not remove existing working functionality while implementing it.

## 1. Business context

Talha Khata is an offline-first Android accounting app for a wholesale suit business. The owner purchases ready-made suits from market suppliers (not fabric by meter), often on credit, brings them to the shop/mall, sells them daily, pays suppliers over time, and records daily business expenses.

The app must work without a paid API, paid AI service, subscription, or mandatory online account. The database on the phone is the source of truth.

## 2. Purchase bills

Each purchase bill belongs to exactly one supplier and has a selectable transaction date. Historical dates must be allowed. A bill can contain any number of line items. Each line item has only:

- Item/suit name
- Quantity (whole number of suits)
- Rate per suit
- Automatically calculated line total (quantity × rate)

The bill total is the sum of all line totals. Brand, article number, and design number are not required. The user can add, edit, and remove rows. A bill may be fully on credit, paid immediately, or partially paid. The bill photo may be attached, but scanning must always lead to a review screen; OCR values must never be saved without user confirmation.

## 3. Supplier accounts and running ledger

Every supplier has a separate account. A purchase bill increases that supplier's payable balance. A payment to that supplier reduces it. A payment can be partial. Each bill and each payment has its own date, and old dates are allowed.

The ledger is recalculated from the opening balance and all transactions sorted by transaction date, then saved order for same-day transactions. Editing or deleting an old bill/payment must recalculate every later balance. Supplier balances must never be mixed.

Example:

| Date | Details | Purchase | Payment | Balance |
|---|---|---:|---:|---:|
| 01 Dec | New bill | 300,000 | 0 | 300,000 |
| 07 Dec | Payment | 0 | 30,000 | 270,000 |
| 14 Dec | Payment | 0 | 30,000 | 240,000 |
| 15 Dec | New bill | 50,000 | 0 | 290,000 |

## 4. Daily sales and customer credit

The owner records suits sold in the shop/mall every day. Each sale has a selectable date and one or more line items. Each item has item name, quantity sold, sale rate per suit, and automatic line total. The sale total is calculated automatically.

A sale is either cash or credit. Cash sales are treated as fully received. Credit sales are linked to a customer account; any amount received at the time of sale is recorded separately. Later customer payments reduce the customer's outstanding balance. Cash sales must not create customer debt. Customer accounts and customer ledgers are separate from supplier accounts.

Sales must never be mixed into supplier purchase ledgers.

## 5. Daily expenses

The owner can enter every daily business expense with date, category, amount, description, and payment method (cash/bank/other). Examples include shop rent, transport, food, tea/water, electricity, salary/labour, packaging, loading/unloading, and other. Categories can be extended. Expense records can be filtered by date/category and exported.

## 6. Stock and cost of goods

Purchase item quantities increase stock; sale item quantities decrease stock. Stock is tracked by normalized item name. Manual stock adjustments require a date and reason and remain in history. The app should warn before allowing a sale that exceeds known stock; unknown/uncosted units must be disclosed rather than hidden.

Use a consistent costing method (weighted average cost is the selected method in the current domain implementation). Profit must not be calculated as total sales minus total purchases. It must use the cost of the actual sold suits and expenses. If some sold units have no known cost, clearly label profit as estimated/incomplete.

## 7. Cash book

The cash book includes only actual cash movements. Cash sales and cash customer receipts are cash-in; cash supplier payments and cash expenses are cash-out. Bank/other payments are excluded from cash-on-hand. A credit sale is not cash received until a payment is made. Avoid double counting payments already represented by their source transaction.

Closing cash = opening cash + cash-in − cash-out.

## 8. Dashboard and reports

Dashboard should show date-filtered sales, cash sales, credit sales, expenses, cash received/paid, supplier outstanding, customer outstanding, suits in stock, suits sold, monthly totals, and profit only when cost data supports it.

Reports should include daily/monthly sales, purchases, supplier ledger, supplier payments, customer ledger, customer payments, expenses, stock, cash book, and profit/loss. Date filters must include today, yesterday, this week, this month, all time where appropriate, and custom start/end dates.

## 9. Download, share, and print

The user must be able to export actual saved records (not sample data) as:

- PDF for readable bills, receipts, ledgers, and reports
- Excel `.xlsx` for tables and multiple worksheets where applicable
- CSV for spreadsheet compatibility

Allow a date range and appropriate supplier/customer filters before export. Use Android's document picker/storage access framework. After successful writing, offer open/share; PDF may also be printed. Never show success before the file has actually been written. Use clear filenames with report type and date range.

## 10. Backup and data safety

Full backup must include database records and attached bill/receipt photos. Backup is a ZIP. Validate a restore before replacing current data, ask for confirmation, and preserve a recovery copy where possible. Never use destructive Room migrations. Keep database writes transactional and store money as integer paisa/precision-safe values, never Float/Double.

## 11. UI direction

Use the supplied design reference as visual guidance: premium but simple green-and-white business UI, clear dashboard cards, readable totals, large touch targets, concise labels, and straightforward navigation. The design reference is not permission to hardcode sample values; all figures must come from the database. Keep all controls functional and support light/dark theme.

## 12. Acceptance checks

- Create two suppliers and confirm their ledgers remain separate.
- Add a multi-item purchase bill and verify each line and bill total.
- Add an old-dated bill and old-dated payment; verify chronological running balance.
- Edit/delete an earlier transaction and verify all later balances recalculate.
- Record cash and credit sales; confirm only credit sales affect customer balance.
- Receive a partial customer payment and verify customer balance and cash book.
- Add daily expenses using cash and bank; verify only cash expenses reduce cash-on-hand.
- Verify purchase/sale quantities update stock and weighted average cost.
- Verify profit uses sold-stock cost and flags uncosted quantities.
- Export each report to PDF, XLSX, and CSV and open the files in compatible apps.
- Back up, add a record, restore, and verify the original records and bill photos.
- Force-close and reopen the app; records must remain saved.
- Run unit tests and build the debug APK in GitHub Actions before relying on the release.
