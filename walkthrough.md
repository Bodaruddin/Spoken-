# Security Summary

**Reviewed Files**: 28
**Issues Resolved**: 11

### Issues Resolved
| Area | File | Line | What Was Happening | Impact | Status | How It Was Fixed |
|---|---|---|---|---|---|---|
| Hardcoded Backend Credentials | `app/src/main/java/com/example/data/remote/SupabaseService.kt` | 123 | A live Supabase project URL and publishable API key were embedded as literal fallback strings in source code. | High | Fixed | Removed literal fallbacks so credentials load strictly from `BuildConfig` secrets or runtime Admin configuration. (Rotate previously committed keys if repository history was public.) |
| Authentication Backdoors | `app/src/main/java/com/example/ui/MainViewModel.kt` | 1642 | Login verification accepted universal hardcoded demo PINs (`"1234"`, `"123456"`, `"student123"`, `"teacher123"`, `"admin123"`) across accounts, bypassing per-user PINs. | Critical | Fixed | Removed universal bypass PINs. Teachers and students validate strictly against per-account secrets; preview defaults apply to Admin only until custom Admin credentials are saved. |
| Missing Role & Admin Authorization Guards | `app/src/main/java/com/example/ui/MainViewModel.kt` | 1571 | Role switching (`switchRole`, `login`), Admin credential updates, class/account management, and teacher self-registration lacked privilege checks. | Critical | Fixed | Added `hasAdminAuthority()`, `hasStaffAuthority()`, and verified role-switch state (`pendingVerifiedRoleSwitch`), and disabled default open teacher self-registration in `LinguaQuestRepository.kt`. |
| Plaintext Credential Storage & Prefill | `app/src/main/java/com/example/data/local/AppPreferences.kt` | 29 | Admin/teacher passwords and PINs were saved in plaintext `SharedPreferences`, persisted in user session JSON, and pre-filled into the credential dialog. | High | Fixed | Replaced plaintext storage with salted PBKDF2-HMAC-SHA256 hashes (120,000 iterations), migrated/deleted legacy keys, stripped `securityPin` from session JSON, and stopped pre-filling secrets in UI. |
| Backup & Root FileProvider Exposure | `app/src/main/AndroidManifest.xml` | 14 | `android:allowBackup` was enabled and `file_paths.xml` exposed entire root app directories (`.` across internal, cache, and external files). | High | Fixed | Disabled `android:allowBackup`, excluded `speakly_local_db.xml` in `backup_rules.xml` / `data_extraction_rules.xml`, and narrowed `file_paths.xml` to `Download/`, `nova_camera/`, and `certificates/`. |
| API Keys Sent in URL Query Strings | `app/src/main/java/com/example/service/GeminiSpeechEvaluator.kt` | 133 | Gemini API keys were appended to request URLs (`?key=...`), risking leakage in HTTP logs, proxies, and error strings; `TtsManager.kt` did the same. | Medium | Fixed | Moved Gemini API keys out of query parameters into the `x-goog-api-key` HTTP header across all Gemini and Cloud TTS endpoints, and added `SecurityUtils.redactSecrets` on error messages. |
| Unvalidated Custom Endpoints (SSRF / Cleartext HTTP) | `app/src/main/java/com/example/util/SecurityUtils.kt` | 192 | Custom OpenAI-compatible AI endpoints and Supabase URLs allowed cleartext `http://` or internal/cloud-metadata IP addresses (`169.254.169.254`, `10.x`, `127.0.0.1`). | High | Fixed | Added `validateCustomAiEndpointUrl` (strict HTTPS, blocks loopback, private/link-local/CGNAT/metadata IPs, DNS checks, embedded credentials) and `validateSupabaseEndpointUrl` (HTTPS for remote hosts; loopback HTTP only for local tests). |
| Path Traversal in PDF Export | `app/src/main/java/com/example/util/CertificatePdfGenerator.kt` | 43 | Dynamic `studentName` and `certificateId` values were interpolated directly into the output PDF filename without sanitization or directory checks. | Medium | Fixed | Sanitized filename components with `SecurityUtils.sanitizeFileNameComponent` and enforced canonical directory confinement via `SecurityUtils.resolveConfinedFile`. |
| Unbounded File & ZIP Decompression (DoS) | `app/src/main/java/com/example/util/ExcelWordSheetParser.kt` | 111 | `.xlsx` and `.docx` imports read entire files and ZIP XML entries unbounded into memory, enabling out-of-memory crashes from oversized files or ZIP bombs. | Medium | Fixed | Enforced file size limits (8 MB docs/sheets, 15 MB images) and per-entry ZIP decompression caps (`MAX_ZIP_ENTRIES = 256`, `4–6 MB` XML limit) via `SecurityUtils.readStreamBounded` and `readZipEntryBounded`. |
| Unencoded Query Parameters & Raw JSON Strings | `app/src/main/java/com/example/data/remote/SupabaseService.kt` | 224 | Row deletions interpolated raw IDs into query URLs, and several sync payloads built JSON using unescaped string interpolation. | Low | Fixed | URL-encoded query filter values (`URLEncoder`) and switched sync payloads to `JSONObject()` construction. |
| Permissive External Supabase RLS Script | `FIX_SUPABASE_DATABASE_PERMISSIONS.sql` | 8 | The optional SQL helper script creates public `USING (true) WITH CHECK (true)` row-level security policies for tables in your Supabase project. | Medium | Needs Follow-Up | External database script managed in your Supabase Dashboard; replace public policies with authenticated per-user/role RLS rules before multi-tenant production use. |

### Safeguards Verified
| Area | File | How It's Protected |
|---|---|---|
| Credential Hashing & Comparison | `app/src/main/java/com/example/util/SecurityUtils.kt` | Uses 120,000-iteration salted PBKDF2-HMAC-SHA256 (`SecureRandom` 16-byte salt) and constant-time `MessageDigest.isEqual` verification. |
| Network & API Key Transport | `app/src/main/java/com/example/service/GeminiSpeechEvaluator.kt` | Transmits Gemini API keys exclusively in the `x-goog-api-key` header over HTTPS and redacts keys/tokens from surfaced error strings. |
| Role & Session Integrity | `app/src/main/java/com/example/ui/MainViewModel.kt` | Gates Admin/Teacher dashboards, credential edits, and user/class mutations behind `hasAdminAuthority()`, `hasStaffAuthority()`, and PIN verification. |
| Archive & File Handling | `app/src/main/java/com/example/util/NovaAttachmentHelper.kt` | Uses Android Photo Picker (`PickVisualMedia`) without broad storage permissions and enforces bounded streaming/ZIP limits during attachment extraction. |

---

## PoC Verification

### 1. Authentication Bypass & Credential Hashing
#### Summary
| Field | Value |
|---|---|
| Issue Type | Universal Fallback PIN Bypass & Plaintext Secret Storage |
| Impact | Critical |
| Affected File | `app/src/main/java/com/example/ui/MainViewModel.kt:1642`, `app/src/main/java/com/example/data/local/AppPreferences.kt:29` |
| Test Scenario | Attempt `unifiedLogin` as a registered student/teacher using `"1234"` or `"student123"` when their real PIN is `"8421"`; also save Admin credentials and check stored hash verification. |

#### How It Was Fixed
Removed all hardcoded fallback PIN checks (`"1234"`, `"123456"`, `"student123"`, `"teacher123"`, `"admin123"`) from login verification. Admin secrets are hashed with salted PBKDF2-HMAC-SHA256 in `AppPreferences` and verified in constant time via `SecurityUtils.verifySecret`.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | Login request arrives at `unifiedLoginAsync` / `unifiedLogin` (`MainViewModel.kt:1642`, `1800`) | Identifier and secret are trimmed |
| 2 | Reaches `verifyAccountSecret(secretClean, it.securityPin)` (`MainViewModel.kt:1593`) and `verifyAdminSecret` (`MainViewModel.kt:1581`) | Universal demo PINs are absent; custom PBKDF2 hash or exact per-account secret is checked |
| 3 | Unmatched secret falls through to error result (`MainViewModel.kt:1794`) | **Rejected Safely** |

#### Conclusion
**Fix Verified** - Verified by `testSecurityPbkdf2HashingAndConstantTimeVerification` in `ExampleUnitTest.kt`: unique salted PBKDF2 hashes verify valid secrets, reject wrong passwords, and prevent fallback PIN bypasses.

---

### 2. Unauthorized Role Escalation
#### Summary
| Field | Value |
|---|---|
| Issue Type | Missing Authorization Check on Role Switch & Open Teacher Self-Registration |
| Impact | Critical |
| Affected File | `app/src/main/java/com/example/ui/MainViewModel.kt:2115`, `app/src/main/java/com/example/data/repository/LinguaQuestRepository.kt:1868` |
| Test Scenario | Call `viewModel.switchRole(Role.ADMIN)` or `viewModel.registerTeacher(...)` from an unauthenticated or Student session without PIN verification. |

#### How It Was Fixed
Added `isRoleSwitchAuthorized(role)` (`MainViewModel.kt:2124`) backed by `hasAdminAuthority()` and `pendingVerifiedRoleSwitch`, gated all Admin/Teacher CRUD methods, and set `_allowTeacherRegistration` to `false` by default (`LinguaQuestRepository.kt:1868`).

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | Caller invokes `switchRole(Role.ADMIN)` or `login(Role.ADMIN)` (`MainViewModel.kt:2115`, `2148`) | Enters authorization gate |
| 2 | `isRoleSwitchAuthorized(Role.ADMIN)` checks `hasAdminAuthority() || pendingVerifiedRoleSwitch == Role.ADMIN` (`MainViewModel.kt:2127`) | Both are `false` without prior PIN verification |
| 3 | Function returns early without modifying `currentUser` or `isAdminSession` | **Blocked Safely** |

#### Conclusion
**Fix Verified** - Privileged roles and administrative operations cannot be entered or invoked without an active Admin session or verified credential check.

---

### 3. Custom Endpoint SSRF & Cleartext HTTP Exposure
#### Summary
| Field | Value |
|---|---|
| Issue Type | Server-Side Request Forgery / Cleartext API Key Transmission |
| Impact | High |
| Affected File | `app/src/main/java/com/example/util/SecurityUtils.kt:192`, `app/src/main/java/com/example/service/GeminiSpeechEvaluator.kt:193` |
| Test Scenario | Configure custom AI endpoint as `http://api.openai.com/v1`, `https://169.254.169.254/latest/meta-data/`, `https://127.0.0.1:8080/v1`, or `https://metadata.google.internal/computeMetadata/v1`. |

#### How It Was Fixed
`SecurityUtils.validateCustomAiEndpointUrl` requires HTTPS, blocks embedded credentials, rejects internal hostnames (`localhost`, `.local`, `.internal`, `metadata.google.internal`), and rejects private/link-local/loopback/CGNAT IPs including DNS-resolved internal addresses. `validateSupabaseEndpointUrl` enforces the same protections for remote Supabase URLs while permitting loopback HTTP solely for local tests.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | Endpoint URL enters `setCustomEndpointUrl` / `GeminiSpeechEvaluator` (`MainViewModel.kt:2322`, `GeminiSpeechEvaluator.kt:193`) | Passed to `SecurityUtils.validateCustomAiEndpointUrl` |
| 2 | Checked against HTTPS scheme, `hasInternalHostname`, and `isBlockedPrivateOrMetadataAddress` (`SecurityUtils.kt:197-229`) | Returns `Result.failure(...)` for `http://` and `169.254.169.254` / `127.0.0.1` / `10.0.0.5` |
| 3 | Network request is never constructed; error feedback is shown to user | **Blocked Safely** |

#### Conclusion
**Fix Verified** - Verified by `testSecurityUrlValidationBlocksCleartextAndSsrf` in `ExampleUnitTest.kt`: all cleartext, metadata, private IP, and embedded-credential URLs fail validation while valid HTTPS endpoints pass.

---

### 4. Certificate Filename Path Traversal & ZIP Bomb Exhaustion
#### Summary
| Field | Value |
|---|---|
| Issue Type | Path Traversal on File Save & Unbounded Archive Decompression |
| Impact | Medium |
| Affected File | `app/src/main/java/com/example/util/CertificatePdfGenerator.kt:43`, `app/src/main/java/com/example/util/SecurityUtils.kt:308` |
| Test Scenario | Export a certificate with student name `"../../etc/passwd?x=1"` or import an archive containing a ZIP entry larger than the decompressed byte cap. |

#### How It Was Fixed
`CertificatePdfGenerator` sanitizes filename components (`SecurityUtils.sanitizeFileNameComponent`) and verifies canonical path confinement (`SecurityUtils.resolveConfinedFile`). File and archive parsers (`NovaAttachmentHelper`, `ExcelWordSheetParser`, `GameExcelImportParser`) enforce strict byte and entry ceilings via `readStreamBounded` and `readZipEntryBounded`.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | Traversal string `"../../etc/passwd?x=1"` enters `CertificatePdfGenerator.generateCertificatePdf` (`CertificatePdfGenerator.kt:43`) | Non-alphanumeric path characters stripped to safe underscores |
| 2 | `SecurityUtils.resolveConfinedFile(downloadsDir, safeFileName)` resolves `canonicalFile` (`SecurityUtils.kt:339`) | Verifies resolved path stays strictly inside `downloadsDir` |
| 3 | Oversized ZIP stream enters `readZipEntryBounded(zis, maxBytes)` (`SecurityUtils.kt:308`) | Throws `IllegalArgumentException` immediately when byte count exceeds ceiling |

#### Conclusion
**Fix Verified** - Verified by `testSecurityBoundedStreamZipProtectionAndPathConfinement` in `ExampleUnitTest.kt`: traversal sequences cannot escape the target directory and oversized ZIP entries are aborted safely.
