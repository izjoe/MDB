# Ledger | Sales and refund management

Ledger is a Java desktop application for a single store. Sales staff create orders, Finance records payments, managers review refund requests, and a read-only reviewer reconciles the results. Oracle PL/SQL enforces the transaction rules across sessions.

This IS210 course project uses Java Swing, FlatLaf, JDBC and Oracle Database Free. The interface is in Vietnamese. All amounts are in Vietnamese dong (VND). Ledger records in-store payments and refunds without moving money through a bank.

## Quick start

Install JDK 17 or later, Git and curl. The commands below use Bash on macOS. The first run downloads the required Java libraries.

```bash
git clone https://github.com/izjoe/MDB.git
cd MDB
./run.sh --demo
```

The in-memory demo uses one sample order. Switch roles in the upper-right corner to create the order, collect payment, request a refund, approve it and record the payout. Select **Làm lại** to reset. This mode skips authentication and does not connect to Oracle.

## Run with Oracle

Start Docker Desktop and make sure OpenSSL is available and port `15219` is free. Run these commands from the repository root.

```bash
./setup.sh
./check.sh
./run.sh
```

The setup script starts the `is210-shop-db` container, initializes the schema and generates a separate password for each account. The application connects to `jdbc:oracle:thin:@//127.0.0.1:15219/FREEPDB1`.

For the first login, select `SHOP_SALES` and read its password from `.local/SHOP_SALES` in a private terminal. Sign out to switch roles. Each password file has the same name as its account. Keep `.local/` private and use synthetic customer data.

| Account | Responsibilities |
| --- | --- |
| `SHOP_SALES` | Maintain customer records, prepare and confirm orders, request refunds |
| `SHOP_FINANCE` | Record full payments and pay approved refunds |
| `SHOP_MANAGER` | Maintain the product catalog and approve or reject refund requests |
| `SHOP_REVIEW` | Inspect orders, refunds, event history, financial reports and database privileges |

Stop the database with `docker stop is210-shop-db`. Run `./setup.sh` again to restart it. The data lives in the container, so removing the container also removes its database.

## Walk through a sale and a partial refund

Use the two original products on a fresh installation. Select **Tải lại** (Reload) to see changes made in another session.

1. **Sales** — Create a customer under **Khách hàng**. Open **Đơn hàng**, select **Tạo đơn**, and add one keyboard (101) at 600,000 VND and two mice (102) at 200,000 VND each. Save the draft and select **Xác nhận** to lock in the prices.
2. **Finance** — Select the confirmed order, choose **Thu đủ tiền**, and enter a unique payment reference. The receipt should total 1,000,000 VND.
3. **Sales** — Select the paid order, choose **Yêu cầu hoàn**, and enter `300000` and a reason.
4. **Manager** — Open **Hoàn tiền** and approve the request. The approval immediately reserves 300,000 VND.
5. **Finance** — Select the approved request and choose **Xác nhận chi** to record the payout.
6. **Reviewer** — Open **Báo cáo & IT Audit** and search the history by order or refund ID. Verify the request, approval and payout events.

| Order state | Net cash retained | Available for further approvals |
| --- | ---: | ---: |
| Payment collected | 1,000,000 | 1,000,000 |
| Refund approved | 1,000,000 | 700,000 |
| Refund paid | 700,000 | 700,000 |

An approved refund reserves funds until payout. Paying it reduces cash retained and releases the reservation at the same time. Pending and rejected requests do not consume the allowance.

## Transaction controls

- **Order integrity.** A revision check prevents stale draft edits. Invalid lines roll back with the order. Confirmed prices survive later catalog changes.
- **Payment integrity.** Each order can have one receipt. A payment reference cannot be reused across orders.
- **Refund authorization.** A requester cannot approve their own request. Finance can pay an approved refund only once.
- **Concurrent approvals.** Each approval locks the shared payment row before rechecking the allowance. In test T05, two sessions attempt to approve 700,000 and 500,000 VND against a 1,000,000 VND receipt. Once the first approval commits, Oracle rejects the second with `ORA-20008`.
- **Audit history.** A trigger records refund state changes and the acting database user in the same transaction. Rolling back the change also rolls back its event.

## Tests and audit tools

For a clean run of the twelve acceptance cases (T01–T12), start Docker Desktop, leave port `15229` free and run `./acceptance.sh`. It creates a disposable Oracle container and a temporary working directory under `target/`. The main demo database stays separate.

| Command | Purpose |
| --- | --- |
| `JAVA_TOOL_OPTIONS=-Djava.awt.headless=true ./run.sh --test` | Check the in-memory workflow without Oracle or a display |
| `./check.sh` | Verify JDBC access and Swing login with the four demo accounts |
| `./flow-test.sh` | Exercise the JDBC and Swing sales workflows. A successful run adds two test orders. |
| `./audit-test.sh` | Check concurrency, rollback and reporting. A successful run adds a test order and a payout. |
| `./audit.sh` | Refresh the privilege snapshot and reconcile totals against the base tables |
| `./preview.sh` | Export screenshots to `portfolio/` after the Oracle application has been initialized |

Run the flow and audit tests only on a dedicated demo database with the original products and no competing activity. Screenshots may contain customer data.

The reporting dashboard accepts dates in `YYYY-MM-DD` format. The date filter applies to totals, daily and monthly summaries, and event history. Operational exceptions and simulated cases are evaluated separately across their full datasets.

## Source guide

| Path | Contents |
| --- | --- |
| [Java application](src/main/java/shop/) | Swing screens, role-specific navigation and JDBC operations |
| [Catalog and accounts](sql/01_catalog.sql) | Database users and sample products |
| [Sales](sql/02_sales.sql) | Customers, orders, line items and revision checks |
| [Payments and refunds](sql/03_money.sql) | PL/SQL procedures, row locking and event trigger |
| [Audit reports](sql/04_audit.sql) and [access review](sql/05_access.sql) | Reconciliation, simulated exceptions and privilege snapshots |
| [Java tests](src/test/java/shop/) and [SQL acceptance checks](sql/acceptance.sql) | Automated interface and database scenarios |
