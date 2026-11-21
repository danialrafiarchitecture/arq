# Foreground memory retrieval

The profile reader looks up known confirmed slots through the compound slot/status/time index. Content is validated again before arithmetic, category matching or style selection. An unmatched account or category cannot change the ledger. Lookup does not require a model.

Search accepts up to 800 characters and 20 unique normalized tokens. Bound SQL parameters select confirmed, unexpired matches. Ranking orders them by matching term count, confidence, recency and stable identity. Generic profile questions can fall back to recent memories. Specific unmatched queries return no evidence. Default recall returns six rows, capped at eight. Saved text is capped at 240 characters. Management pages contain 20 entries and one look-ahead row.

The optional semantic candidate interface returns IDs, which must still pass native validation, expiration and consent checks. The shipped configuration has no embedding runtime. Model context uses typed style fields and up to three restricted historical budget labels. It does not concatenate arbitrary episode text into model instructions. The numeric context window follows the existing model configuration and uses character-based budget estimates.

Benchmarks and the distinction between first lookup after reopen and repeated lookup are in [test results](RC3_MEMORY_TEST_RESULTS.md).
