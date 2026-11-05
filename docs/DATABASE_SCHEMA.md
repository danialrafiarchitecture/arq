# Database schema v1

Room exports the machine-readable schema in `app/schemas/com.ledgerai.personal.LedgerDatabase/1.json`.

* `accounts`: stable UUID, user name, type, opening Long IDR balance, net-worth inclusion.
* `entries`: stable UUID, type, positive Long amount, source account ID, optional destination ID, ISO date, merchant/person, category, note, optional split specification, creation method, linked bill ID, soft-deletion flag, creation timestamp. Indexes: date, account, category.
* `budgets`: UUID, category, assigned amount, month, rollover flag.
* `goals`: UUID, name, target, manually tracked saved amount, ISO due date.
* `bills`: UUID, name, amount, account, category, next due date, recurrence, state, original recurrence anchor day.
* `rules`: UUID, case-insensitive contains condition, category. First-created match wins.
* `categories`: category name primary key.
* `allocations`: UUID, source/destination category, amount and date.

Balances are derived, never separately mutable. Entries link accounts and bills by stable ID. References are validated by application code rather than SQL foreign keys in v1. Splits use a documented compact `category|amount;category|amount` representation in the entry; normalized line-item tables are a future migration. All restore data is validated before a single database transaction replaces the financial tables. Soft-deleted records are excluded from exports and balances.

## Upgrades

Do not use `fallbackToDestructiveMigration`. Increment the Room version, provide a tested explicit migration and preserve existing IDs. A missing migration must fail without erasing the old database. Keep application ID and signing key stable to install an update over the existing app. Back up before upgrading.
