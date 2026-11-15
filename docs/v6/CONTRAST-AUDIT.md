# Bright-card text audit — 15 November 2026

The latest user correction applies across the application: monetary values, titles, labels and small descriptions on yellow or other bright cards must use dark ink in both Light and OLED. This overrides the earlier muted-color tokens where readability conflicts with the handover.

## Source audit and correction

| Context | Treatment |
| --- | --- |
| Plan yellow budget hero | Dark content scope covers all three text rows, including the monetary component. |
| Wallet net worth, bank, savings and insight cards | Explicit dark ink for every bright card; credit cards retain light ink on their dark background. Back-layer labels also follow background brightness. |
| Accounts Savings cards | Dark name, account type and monetary value. V6MoneyText now inherits its actual surface content color rather than the global OLED onSurface color. |
| Budget summary and detail | Straw summary uses shared dark primary/secondary ink; detail-line labels and captions follow that summary context. |
| Featured budget envelope | Category, remaining value, small label and used/available amounts use dark colors. |
| Onboarding sample card | Explicit dark content color on yellow, including sample amount and caption. |
| Legacy retained hero | Yellow gradient content has dark ink; the comparison percentage no longer uses bright mint in OLED. The compatibility entry remains functional. |
| Primary yellow action buttons, composer send and unlock | Existing explicit dark content colors retained; no financial action or permission changed. |
| Date/calendar selection and segmented tabs | Existing selected foreground/background inversion audited. White text belongs to a dark selected surface, not a yellow card. |
| Light neutral/white surfaces | Primary text remains dark; secondary text changes from #777970 to #51554B for readability. |

Shared bright-card colors: primary **#191A18**, secondary **#424439**. V6MoneyText uses LocalContentColor; it no longer forces OLED white inside colored surfaces. Dark charcoal cards deliberately keep their light foreground.

## Verification boundary

The source audit covered bright card/gradient call sites, hard-coded foregrounds, summary helpers, button colors and selected controls throughout the native UI, including retained compatibility code. A focused UI test inspects resolved TextLayoutResult colors inside marked bright surfaces for Wallet, Plan, Accounts, Budgets, Onboarding, legacy hero and shared summary, in both themes. A separate test verifies the exact summary amount ink and its related caption/detail layout.

See QA-REPORT.md for final test results. This audit does not claim that all 244 V6 design frames have passed pixel or physical-device comparison.
