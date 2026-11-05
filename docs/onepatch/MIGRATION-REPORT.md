# Compatibility status

Baseline financial database schema: 9. No schema or financial data migration has been applied in this checkpoint. Signing configuration and model files unchanged. Existing migration code must remain intact.

Chat history can use the existing encrypted journal as a compatibility adapter while keeping chat retention independent of financial records. Any future SQL additions require additive migrations and row/invariant tests before release. No destructive fallback or regenerated signing key is permitted.
