# Local rule engine

User-created rules match merchant/description text case-insensitively by substring. The first matching rule wins. Explicit rules outrank built-in keyword categories. Manual category selection in review always wins over suggestions. Rules currently run during natural-language parsing, OCR suggestion and CSV preview, not retroactively over existing records.

Built-in examples include coffee/lunch → Food & Dining, Grab/fuel → Transportation, supermarket → Groceries and Netflix → Subscriptions. Ambiguous text remains Other. No rule or classifier determines amounts or balances. Multiple conditions, priorities, merchant correction learning and rule suggestions are not yet implemented.
