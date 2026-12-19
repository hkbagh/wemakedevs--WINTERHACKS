---
name: express-production-hardening
description: Best practices for securing and optimizing production Express.js backend services, including rate limiting, input validation with Zod, secure cookie handling, CORS origin whitelisting, and resilient error middleware.
license: MIT
metadata:
  author: safarshare
  version: "1.0.0"
---

# Express Production Hardening & Security Standards

Guidelines for building and securing enterprise-grade Express.js applications.

## 1. Request Validation with Zod

All request bodies, query parameters, and URL route parameters must be validated using Zod schemas from `@safarshare/shared` before reaching business controllers.

- Use `validateBody(schema)` for POST, PUT, PATCH payloads.
- Use `validateQuery(schema)` for GET query parameters with strict type coercion.
- Strip unknown fields (`.strict()` or default parse stripping) to prevent prototype pollution or unauthorized property injection.

## 2. Rate Limiting & Abuse Prevention

- **Auth & OTP Endpoints**:
  - Key on composite dimensions: `${ipKeyGenerator(req.ip)}:${phoneOrEmail}` to prevent distributed attacks against a single user or single-IP credential cycling.
  - Set tight windows (e.g., 5-20 attempts per 15 minutes) with informative remaining-time headers.
- **Boarding PIN Verification**:
  - Max 5 failed attempts per booking to prevent brute-forcing 4-digit PINs (0000-9999).
- **Public Reference Endpoints**:
  - Mount OpenAPI docs (`/api-docs`, `/api-docs.json`) outside the global API rate limiter so developer tools and monitoring do not consume end-user request quotas.

## 3. Cookie & Session Security

- **Environment-Adaptive Prefixes**:
  - In production (`NODE_ENV === 'production'`), prefix secure authentication cookies with `__Secure-` (e.g., `__Secure-ss-admin-refresh`).
  - In local development, omit `__Secure-` and `Secure: true` if testing over non-TLS plain HTTP to avoid silent browser rejection.
- **Essential Cookie Attributes**:
  - `httpOnly: true`: Prevents client-side scripts and XSS from reading tokens.
  - `sameSite: 'strict'` (or `'lax'` when redirects are required): Mitigates cross-site request forgery (CSRF).
  - `path: '/'`: Bounds cookie dispatch appropriately.

## 4. Error Handling & Information Leakage Prevention

- Generic user-facing messages for authentication failures:
  - Return identical `401 Invalid credentials` responses for unknown users, incorrect passwords, invalid OTPs/TOTPs, or locked accounts.
  - Prevent timing attacks on password verification by executing dummy scrypt hash comparisons for non-existent users.
- Production Error Response Format:
  - Never return stack traces, database schema names, SQL error messages, or internal file paths in production HTTP responses.
  - Use structured JSON: `{ success: false, status: 400, message: "Human readable validation message" }`.
- Centralized Error Middleware:
  - Always implement an arity-4 Express middleware `(err, req, res, next)` at the end of the middleware chain.

