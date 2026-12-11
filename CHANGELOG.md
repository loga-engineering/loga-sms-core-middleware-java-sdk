# Changelog

## [2.0.0] - Unreleased

### Fixed

- Spring Boot now binds the documented `oauth2.*` and `restclient.*` keys (they were ignored before)

### Added

- Automatic retries (default 2) with exponential backoff and jitter: connection refused or unreachable is always retried; HTTP 502/503/504, timeouts and resets only for requests safe to replay (GET, token, send with an Idempotency-Key, keyed batch). `Retry-After` is honoured up to 10 s; `restclient.max-retries` / `restclient.retry-backoff-ms` and `Builder.maxRetries()` (0 disables)
- Configurable timeouts from `restclient.connect-timeout-ms` / `restclient.read-timeout-ms` (properties, system properties or environment variables)
- `Account.getAllowedPriorities()` and `Account.allowsPriority()`
- API V2: `sendMessage`, `sendBatch`, `getMessage`, `searchMessages`, `getAccount`
- `LogaSmsApiException` with the RFC 9457 problem fields and `Retry-After`
- `LogaSmsWebhooks`: signed webhook verification (`verifyWebhookSignature`) and event parsing
- OAuth 2.0 `/oauth/v2/token` support with `client_secret_basic`
- Unit tests (JUnit 5)

### Changed

- **BREAKING** Default token URL is now `/oauth/v2/token`; a URL ending with `/oauth/v1/token` keeps the legacy form parameters
- V1 status lookups URL-encode `externalRefNo` and `idempotencyKey`
- A single shared path handles authentication and the one-time retry on `401`

## [1.0.0] - 2026-06-30

### Added

- Initial release
- OAuth2 client credentials authentication with automatic token refresh
- SMS sending with Instant, Transaction, Campaign, Queued priorities
- Delivery status checking
- Idempotency-Key header support
- Environment variable and programmatic configuration
- Thread-safe client design
