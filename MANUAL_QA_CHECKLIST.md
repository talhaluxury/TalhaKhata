# Talha Khata — Phone QA Checklist

Run these checks on a real Android phone after installing the APK. Use small test amounts first; do not enter live business accounts until the checks pass.

## Suppliers and purchase bills
- [ ] Add supplier A and supplier B with different opening balances.
- [ ] Add a bill to supplier A with at least three suit items.
- [ ] Confirm quantity × rate is correct for every row and the bill total is the sum of rows.
- [ ] Add a bill to supplier B and confirm A's balance does not change.
- [ ] Add a partial payment to supplier A with today's date.
- [ ] Add an older-dated payment and confirm the ledger is sorted by date and running balance is recalculated.
- [ ] Edit and delete a prior bill/payment and confirm all later balances recalculate.

## Sales and customers
- [ ] Record a cash sale with multiple suit items.
- [ ] Record a credit sale for a customer with zero received at sale.
- [ ] Record a partial amount received at the time of a credit sale.
- [ ] Add a later customer payment with its own date.
- [ ] Confirm cash sales do not create customer debt and credit sales do.

## Expenses and cash book
- [ ] Add a cash expense and a bank expense.
- [ ] Confirm both appear in expense history and reports.
- [ ] Confirm only the cash expense reduces cash-on-hand.
- [ ] Confirm a credit sale is not counted as cash received before payment.
- [ ] Confirm supplier payments are counted as cash-out only when the method is Cash.

## Stock and profit
- [ ] Purchase suits and confirm stock increases.
- [ ] Sell suits and confirm stock decreases.
- [ ] Sell more than known stock and confirm the app warns and identifies uncosted units.
- [ ] Confirm profit is based on sold-stock cost, not total purchases.
- [ ] Confirm incomplete cost data is clearly disclosed.

## Exports and backup
- [ ] Export a supplier ledger as PDF, XLSX, and CSV.
- [ ] Export daily/monthly sales and expenses for a custom date range.
- [ ] Open/share exported files from the phone.
- [ ] Create a full backup with bill photos.
- [ ] Add a test transaction, restore the backup, and confirm the test transaction is removed while backed-up data remains.

## Final reliability
- [ ] Force-stop and reopen the app; verify records remain.
- [ ] Check the GitHub Actions run: unit tests and `assembleDebug` must both pass.
- [ ] Keep a separate backup before installing any update. Do not uninstall the existing app when preserving its local data.
