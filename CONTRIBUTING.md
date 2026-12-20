# Contributing to MoneyDing

Contributions are welcome! Especially:
- Adding notification parsing patterns for more banks & e-wallets (Malaysia, Singapore, global).
- Expanding the built-in merchant keyword dictionary.
- Improving localization (English, Bahasa Melayu, Chinese).

## Guidelines
1. **Zero Internet Policy**: Do not add `android.permission.INTERNET` or any analytics/telemetry SDKs.
2. **Add Unit Tests**: Whenever adding a new bank notification format or importer rule, add sample test cases in `app/src/test/`.
3. **Never Commit Personal Data**: Do not commit real bank statements, `.jks` keystores, or personal identifiers.

## Running Tests
```bash
./gradlew testDebugUnitTest
```
