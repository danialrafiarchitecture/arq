# Calendar integration in this build

Ledger is authoritative for bill state. Add to calendar launches Android's standard event insertion screen with a generic all-day Payment reminder and no financial amount. The user chooses the calendar and saves the event. This method does not request broad Calendar Provider read/write permissions. Offline save behavior depends on the installed calendar application.

Settings can also generate an RFC 5545-style `.ics` file locally. It contains each active bill's next unpaid occurrence with a stable UID, UTC generation timestamp and all-day date. No network is needed to generate it. The receiving calendar may sync according to its own settings.

This is a user-reviewed export, not automatic one-way synchronization. Editing or paying a Ledger bill does not update the calendar copy. Repeated manual inserts can create duplicates. Calendar selection, stored event IDs, permission-controlled provider writes, update/deduplication and amount-sharing preferences are future work. Generic titles are the privacy default.
